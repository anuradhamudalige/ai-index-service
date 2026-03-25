package com.ymss.ap.application.files.util;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;

@Slf4j
@UtilityClass
public class FileUtility {

  private static final String GITHUB_ORG = "";
  private static final String GITHUB_BRANCH = "";
  private static final String GITHUB_BASE_URL = "https://github.com";

  /**
   * Transforms an absolute local file path to a GitHub URL.
   * <p>
   * The transformation extracts the repository name and file path from the local absolute path
   * and constructs a GitHub URL using the organization 'organization-id' and branch 'branch'.
   * <p>
   * Pattern: {@code <root_path>/<repository_name>/<file_path_in_repo>}
   * transforms to: {@code https://github.com/<organization-id>/<repository_name>/blob/branch/<file_path_in_repo>}
   * <p>
   * Example:
   * <pre>
   * Input:  localpath/file.sql
   * Output: https://github.com/path/file.sql
   * </pre>
   *
   * @param absolutePath the absolute local file path
   * @param rootPath     the root path to be removed from the absolute path
   * @return the GitHub URL if transformation is successful, otherwise the original absolute path
   */
  public String transformToGitHubUrl(String absolutePath, String rootPath) {
    if (absolutePath == null || absolutePath.trim().isEmpty()) {
      log.warn("File path is null or empty, cannot transform to GitHub URL");
      return absolutePath;
    }

    if (rootPath == null || rootPath.trim().isEmpty()) {
      log.warn("Root path is null or empty, cannot transform to GitHub URL");
      return absolutePath;
    }

    try {
      // Normalize paths to handle '..' and ensure consistent separators
      Path normalizedAbsolutePath = Paths.get(absolutePath).normalize();
      Path normalizedRootPath = Paths.get(rootPath).normalize();

      String absolutePathStr = normalizedAbsolutePath.toString();
      String rootPathStr = normalizedRootPath.toString();

      // Check if the absolute path starts with the root path
      if (!absolutePathStr.startsWith(rootPathStr)) {
        log.warn("File path '{}' does not start with root path '{}'. Returning original path.",
          absolutePath, rootPath);
        return absolutePath;
      }

      // Remove root path prefix
      String relativePath = absolutePathStr.substring(rootPathStr.length());

      // Remove leading separator if present
      if (relativePath.startsWith(File.separator)) {
        relativePath = relativePath.substring(1);
      }

      // Split into repository and file path
      int firstSeparatorIndex = relativePath.indexOf(File.separator);
      if (firstSeparatorIndex == -1) {
        log.warn("File path '{}' does not contain repository and file path segments. Returning original path.",
          absolutePath);
        return absolutePath;
      }

      String repositoryName = relativePath.substring(0, firstSeparatorIndex);
      String filePathInRepo = relativePath.substring(firstSeparatorIndex + 1);

      // Convert file separators to forward slashes for URL
      filePathInRepo = filePathInRepo.replace(File.separator, "/");

      // Construct GitHub URL
      String githubUrl = String.format("%s/%s/%s/blob/%s/%s",
        GITHUB_BASE_URL, GITHUB_ORG, repositoryName, GITHUB_BRANCH, filePathInRepo);

      log.debug("Transformed file path '{}' to GitHub URL '{}'", absolutePath, githubUrl);
      return githubUrl;

    } catch (Exception e) {
      log.warn("Error transforming file path '{}' to GitHub URL: {}. Returning original path.",
        absolutePath, e.getMessage());
      return absolutePath;
    }
  }

  public String getExtension(String fileName) {
    int idx = fileName.lastIndexOf('.');
    return (idx > 0 && idx < fileName.length() - 1) ? fileName.substring(idx + 1).toLowerCase() : "";
  }

  public String computeChecksum(Path path) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] bytes = Files.readAllBytes(path);
      byte[] hash = digest.digest(bytes);
      StringBuilder sb = new StringBuilder();
      for (byte b : hash) sb.append(String.format("%02x", b));
      return sb.toString();
    } catch (Exception e) {
      log.error("Error computing checksum for {}: {}", path, e.getMessage());
      return "";
    }
  }

  public String readFile(Path filePath, Long fileSize) throws Exception {
    if (fileSize > 5242880) { // 5MB
      StringBuilder sb = new StringBuilder();
      try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
        String line;
        while ((line = reader.readLine()) != null) {
          sb.append(line).append("\n");
        }
      }
      return sb.toString();
    } else {
      return Files.readString(filePath, StandardCharsets.UTF_8);
    }
  }

  /**
   * Reads a file and returns its content as a string with unnecessary whitespace cleaned.
   * - Trims leading and trailing whitespace from each line
   * - Removes empty lines
   * - Replaces multiple consecutive whitespace characters (spaces, tabs, newlines, etc.) with a single space
   *
   * @param filePath the path to the file to read
   * @param fileSize the size of the file in bytes (parameter for consistency with readFile method)
   * @return the file content with cleaned whitespace
   * @throws Exception if an error occurs while reading the file
   */
  public String readFileCleanWhitespace(Path filePath, Long fileSize) throws Exception {
    StringBuilder sb = new StringBuilder();
    try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
      String line;
      while ((line = reader.readLine()) != null) {
        // Replace all whitespace (spaces, tabs, etc.) with single space, then trim
        String cleaned = line.replaceAll("\\s+", " ").trim();
        if (!cleaned.isEmpty()) {
          sb.append(cleaned).append(" ");
        }
      }
    }
    return sb.toString().trim();
  }
}
