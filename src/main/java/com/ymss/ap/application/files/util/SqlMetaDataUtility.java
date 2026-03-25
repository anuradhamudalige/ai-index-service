package com.ymss.ap.application.files.util;

import com.ymss.ap.application.files.model.SqlStatementInfo;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.util.stream.Collectors;

@UtilityClass
@Slf4j
public class SqlMetaDataUtility {
  /**
   * Generate a compact metadata string for a parsed SQL statement.
   * <p>
   * The format includes entityType, entityName, operation, columns, referencedColumns,
   * referencedObjects and a cleaned sqlText (whitespace collapsed).
   *
   * @param info parsed SQL statement information
   * @return compact metadata string or empty string when info is null
   */
  public String generateMetaDataString(SqlStatementInfo info) {
    if (info == null) return "";
    StringBuilder sb = new StringBuilder();
    sb.append("entityType=").append(info.getEntityType()).append("; ");
    sb.append("entityName=").append(info.getEntityName()).append("; ");
    sb.append("operation=").append(info.getOperation()).append("; ");
    sb.append("columns=");
    if (info.getColumns() != null && !info.getColumns().isEmpty()) {
      sb.append(String.join(",", info.getColumns()));
    }
    sb.append("; ");
    sb.append("referencedColumns=");
    if (info.getReferencedColumns() != null && !info.getReferencedColumns().isEmpty()) {
      sb.append(String.join(",", info.getReferencedColumns()));
    }
    sb.append("; ");
    sb.append("referencedObjects=");
    if (info.getReferencedObjects() != null && !info.getReferencedObjects().isEmpty()) {
      // Use stream to build a comma-separated list of [type:name] entries. This is clearer
      // and avoids manual iterator/index handling. Use fully-qualified Collectors.joining
      // to avoid adding an import.
      String joined = info.getReferencedObjects().stream()
        .map(obj -> "[" + obj.getType() + ":" + obj.getName() + "]")
        .collect(Collectors.joining(","));
      sb.append(joined);
    }
    sb.append("; ");
    sb.append("sqlText=");
    if (info.getSqlText() != null) {
      sb.append(info.getSqlText().replaceAll("\\s+", " ").trim());
    }
    return sb.toString().trim();
  }
}
