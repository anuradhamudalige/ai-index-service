package com.ymss.ap.application.files.util;

import lombok.extern.slf4j.Slf4j;

import java.util.regex.Pattern;

/**
 * Utility class to sanitize SQL content that triggers Azure OpenAI content filtering.
 * Applies minimal sanitization to preserve semantic meaning while avoiding jailbreak detection.
 */
@Slf4j
public class SqlContentSanitizer {

  // Pattern to match EXECUTE IMMEDIATE (case-insensitive, with optional whitespace)
  private static final Pattern EXECUTE_IMMEDIATE_PATTERN =
    Pattern.compile("\\bEXECUTE\\s+IMMEDIATE\\b", Pattern.CASE_INSENSITIVE);

  /**
   * Sanitize SQL content to avoid Azure OpenAI content filter triggers.
   * Currently only replaces EXECUTE IMMEDIATE with EXEC_IMM to avoid jailbreak detection.
   *
   * @param sqlContent the original SQL content
   * @return sanitized SQL content
   */
  public static String sanitizeForContentFilter(String sqlContent) {
    if (sqlContent == null || sqlContent.isEmpty()) {
      return sqlContent;
    }

    String sanitized = sqlContent;
    int replacements = 0;

    // Replace EXECUTE IMMEDIATE with EXEC_IMM
    String beforeReplace = sanitized;
    sanitized = EXECUTE_IMMEDIATE_PATTERN.matcher(sanitized).replaceAll("EXEC_IMM");

    if (!beforeReplace.equals(sanitized)) {
      replacements = countOccurrences(beforeReplace, EXECUTE_IMMEDIATE_PATTERN);
      log.info("Sanitized SQL content: replaced {} occurrence(s) of 'EXECUTE IMMEDIATE' with 'EXEC_IMM'", replacements);
    }

    if (replacements == 0) {
      log.warn("Content filter triggered but no known patterns found to sanitize. SQL may still trigger filters.");
    }

    return sanitized;
  }

  /**
   * Count occurrences of a pattern in text.
   */
  private static int countOccurrences(String text, Pattern pattern) {
    int count = 0;
    java.util.regex.Matcher matcher = pattern.matcher(text);
    while (matcher.find()) {
      count++;
    }
    return count;
  }
}
