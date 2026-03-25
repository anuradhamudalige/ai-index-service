package com.ymss.ap.application.files.model;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileMetaData {
  private Long id;
  private String fileName;
  private String extension;
  private String filePath;
  private String status;
  private long size;
  private Instant lastModified;
  private String checksum;
  private Integer retryCount;
  private String errorMessage;
}

