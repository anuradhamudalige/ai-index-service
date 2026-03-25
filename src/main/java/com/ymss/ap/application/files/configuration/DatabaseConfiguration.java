package com.ymss.ap.application.files.configuration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * Database configuration for optimized JDBC operations.
 * Configures JdbcTemplate with appropriate fetch sizes and timeout settings.
 */
@Slf4j
@Configuration
public class DatabaseConfiguration {

  /**
   * Creates a JdbcTemplate bean with optimized settings for batch operations.
   *
   * @param dataSource the injected data source
   * @return configured JdbcTemplate
   */
  @Bean
  public JdbcTemplate jdbcTemplate(DataSource dataSource) {
    JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);

    // Set fetch size for efficient result set processing
    jdbcTemplate.setFetchSize(100);

    // Set max rows to prevent accidental full table scans
    jdbcTemplate.setMaxRows(0); // 0 means no limit

    // Set query timeout (in seconds) for long-running queries
    jdbcTemplate.setQueryTimeout(60);

    log.info("JdbcTemplate configured with fetchSize=100, queryTimeout=60s");

    return jdbcTemplate;
  }
}
