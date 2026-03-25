package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileMetaDataManager implements FileMetaDataService {
  private final FileMetaDataRepository fileMetaDataRepository;

  @Override
  public Optional<FileMetaData> findById(Long id) {
    return fileMetaDataRepository.findById(id);
  }
}
