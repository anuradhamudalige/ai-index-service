package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.FileMetaData;

import java.util.Optional;

public interface FileMetaDataService {
  Optional<FileMetaData> findById(Long id);
}
