package com.ymss.ap.application.files.model;

import java.util.Arrays;
import java.util.List;

public enum ProcessingStatus {
  INIT, COMPLETED, DELETED, QUEUED, ERROR, INDEXED;

  /**
   * Returns true if the status is considered "not completed".
   * Only DELETED, COMPLETED, QUEUED, and ERROR are considered as not completed statuses.
   */
  public boolean isNotCompleted() {
    return this == DELETED || this == COMPLETED || this == QUEUED || this == ERROR;
  }

  /**
   * Returns the list of not completed statuses as strings: "DELETED", "COMPLETED", "QUEUED", "ERROR".
   *
   * @return List of not completed status names.
   */
  public static List<String> getNotCompletedStatusStrings() {
    return Arrays.asList(DELETED.name(), COMPLETED.name(), QUEUED.name(), ERROR.name());
  }
}
