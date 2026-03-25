package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.configuration.FileSnapshotProperties;
import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.util.FileUtility;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileSnapshotManager {
  private final FileSnapshotProperties properties;
  private final FileMetaDataRepository repository;

  @Bean
  public ApplicationRunner fileSnapshotRunner() {
    return args -> {
      if (!properties.isEnabled()) {
        log.info("File snapshot scanning is disabled.");
        return;
      }
      log.info("File snapshot scanning started.");
      List<String> locations = properties.getLocations();
      List<String> extensions = properties.getExtensions();

      // Fetch all existing metadata from DB
      List<FileMetaData> dbFiles = getAllFilesFromDb();
      Map<String, FileMetaData> dbFileMap = new HashMap<>();
      for (FileMetaData meta : dbFiles) {
        dbFileMap.put(meta.getFilePath(), meta);
      }

      // Scan disk
      int threadCount = Math.min(locations.size(), 4);
      try (ExecutorService executor = Executors.newFixedThreadPool(threadCount)) {
        List<Future<List<FileMetaData>>> futures = locations.stream()
          .map(location -> executor.submit(() -> scanDirectory(location, extensions)))
          .toList();

        Map<String, FileMetaData> scannedFileMap = new HashMap<>();
        int totalFiles = 0;
        for (Future<List<FileMetaData>> future : futures) {
          List<FileMetaData> files = future.get();
          for (FileMetaData file : files) {
            scannedFileMap.put(file.getFilePath(), file);
          }
          totalFiles += files.size();
          log.info("Scanned {} files in one location.", files.size());
        }

        // Prepare batch operations
        List<FileMetaData> toAdd = new java.util.ArrayList<>();
        List<FileMetaData> toUpdate = new java.util.ArrayList<>();

        // Process scanned files
        for (FileMetaData scanned : scannedFileMap.values()) {
          FileMetaData dbMeta = dbFileMap.get(scanned.getFilePath());
          if (dbMeta == null) {
            // New file, keep status as 'init'
            toAdd.add(scanned);
            log.info("New file detected: {}", scanned.getFilePath());
          } else {
            if (!dbMeta.getChecksum().equals(scanned.getChecksum())) {
              dbMeta.setStatus("updated");
              dbMeta.setChecksum(scanned.getChecksum());
              dbMeta.setLastModified(scanned.getLastModified());
              dbMeta.setSize(scanned.getSize());
              // Reset retry fields for updated files to allow fresh processing
              dbMeta.setRetryCount(0);
              dbMeta.setErrorMessage(null);
              toUpdate.add(dbMeta);
              log.info("File updated: {}", scanned.getFilePath());
            } else {
              log.debug("File unchanged: {}", scanned.getFilePath());
            }
          }
        }

        // Mark files as deleted if missing from scan
        for (FileMetaData dbMeta : dbFileMap.values()) {
          if (!scannedFileMap.containsKey(dbMeta.getFilePath()) && !"deleted".equals(dbMeta.getStatus())) {
            dbMeta.setStatus("deleted");
            toUpdate.add(dbMeta);
            log.info("File deleted: {}", dbMeta.getFilePath());
          }
        }

        // Batch save
        if (!toAdd.isEmpty()) {
          repository.saveAll(toAdd);
          log.info("Added {} new files.", toAdd.size());
        }
        if (!toUpdate.isEmpty()) {
          repository.saveAll(toUpdate);
          log.info("Updated {} files.", toUpdate.size());
        }
        log.info("File snapshot scanning completed. Total files scanned: {}. Added: {}. Updated: {}.", totalFiles, toAdd.size(), toUpdate.size());
      }
    };
  }

  private List<FileMetaData> getAllFilesFromDb() {
    return repository.findAll();
  }

  private List<FileMetaData> scanDirectory(String location, List<String> extensions) {
    try (var stream = Files.walk(Paths.get(location))) {
      return stream
        .filter(Files::isRegularFile)
        .filter(path -> {
          String ext = FileUtility.getExtension(path.getFileName().toString());
          return extensions.contains(ext);
        })
        .map(this::toFileMetaData)
        .filter(java.util.Objects::nonNull)
        .toList();
    } catch (IOException e) {
      log.error("Error scanning directory {}: {}", location, e.getMessage());
      return List.of();
    }
  }

  private FileMetaData toFileMetaData(Path path) {
    try {
      String fileName = path.getFileName().toString();
      String extension = FileUtility.getExtension(fileName);
      String filePath = path.toAbsolutePath().toString();
      long size = Files.size(path);
      String status = "init";
      Instant lastModified = Files.getLastModifiedTime(path).toInstant();
      String checksum = FileUtility.computeChecksum(path);
      return FileMetaData.builder()
        .fileName(fileName)
        .extension(extension)
        .filePath(filePath)
        .status(status)
        .size(size)
        .lastModified(lastModified)
        .checksum(checksum)
        .retryCount(0)
        .build();
    } catch (Exception e) {
      log.error("Error reading file metadata for {}: {}", path, e.getMessage());
      return null;
    }
  }
}
