package com.ymss.ap.external.api.common.feign.provider;

import com.ymss.ap.external.api.common.feign.model.OAuthConfiguration;
import com.ymss.ap.external.api.common.feign.model.OAuthResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.retry.RetryCallback;
import org.springframework.retry.RetryContext;
import org.springframework.retry.backoff.FixedBackOffPolicy;
import org.springframework.retry.policy.SimpleRetryPolicy;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.HashMap;
import java.util.Optional;

/**
 * Base OAuth token provider with caching support.
 * Provides token caching with expiry checking and automatic refresh.
 * Subclasses should implement the buildRequestBody method for provider-specific OAuth parameters.
 *
 * @param <T> OAuth configuration type extending OAuthConfiguration
 */
@RequiredArgsConstructor
@Slf4j
public abstract class CachedOAuthTokenProvider<T extends OAuthConfiguration> {

  protected final T configuration;
  protected final RestTemplate restTemplate;

  private static final int RETRY_ATTEMPTS = 3;
  private static final long BACK_OFF_PERIOD = 2000L;
  private static final int TOKEN_SAFETY_MARGIN_SECONDS = 300; // 5 minutes
  private static final int DEFAULT_TOKEN_EXPIRY_SECONDS = 3300; // 55 minutes

  private String cachedToken;
  private Instant tokenExpiry;

  /**
   * Gets a valid access token, retrieving from cache or refreshing if necessary.
   *
   * @return valid OAuth access token
   */
  public synchronized String getAccessToken() {
    // Check if we have a valid cached token
    if (isTokenValid()) {
      log.debug("Using cached {} OAuth token", getProviderName());
      return cachedToken;
    }

    log.info("Requesting new {} OAuth token", getProviderName());

    // Request new token with retry logic
    OAuthResponse response = requestTokenWithRetry();

    if (response != null && response.getAccessToken() != null) {
      cachedToken = response.getAccessToken();
      tokenExpiry = calculateTokenExpiry(response.getExpiresIn());

      log.info("Successfully obtained {} OAuth token, expires at: {}", getProviderName(), tokenExpiry);
      return cachedToken;
    } else {
      throw new RuntimeException("Failed to obtain OAuth token for " + getProviderName());
    }
  }

  /**
   * Checks if the cached token is still valid.
   *
   * @return true if token exists and has not expired
   */
  protected boolean isTokenValid() {
    return cachedToken != null
      && tokenExpiry != null
      && Instant.now().isBefore(tokenExpiry);
  }

  /**
   * Calculates token expiry time with safety margin.
   *
   * @param expiresIn seconds until token expires (from OAuth response)
   * @return Instant when token should be considered expired
   */
  protected Instant calculateTokenExpiry(Integer expiresIn) {
    if (expiresIn != null && expiresIn > TOKEN_SAFETY_MARGIN_SECONDS) {
      return Instant.now().plusSeconds(expiresIn - TOKEN_SAFETY_MARGIN_SECONDS);
    } else {
      // Default to 55 minutes if expires_in is not provided or too small
      return Instant.now().plusSeconds(DEFAULT_TOKEN_EXPIRY_SECONDS);
    }
  }

  /**
   * Requests OAuth token with retry logic.
   *
   * @return OAuthResponse containing access token
   */
  protected OAuthResponse requestTokenWithRetry() {
    RetryTemplate retryTemplate = buildRetryTemplate();

    return retryTemplate.execute(new RetryCallback<OAuthResponse, RuntimeException>() {
      @Override
      public OAuthResponse doWithRetry(RetryContext context) {
        log.debug("{} token generation attempt: {}", getProviderName(), context.getRetryCount());

        MultiValueMap<String, String> headers = CollectionUtils.toMultiValueMap(new HashMap<>());
        headers.add(HttpHeaders.CONTENT_TYPE, getContentType());
        headers.add(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

        MultiValueMap<String, String> requestBody = buildRequestBody();
        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(requestBody, headers);

        OAuthResponse response = restTemplate.postForObject(
          configuration.getUrl(),
          request,
          OAuthResponse.class
        );

        return response;
      }
    });
  }

  /**
   * Builds the retry template with fixed backoff and retry policy.
   *
   * @return configured RetryTemplate
   */
  protected RetryTemplate buildRetryTemplate() {
    RetryTemplate retryTemplate = new RetryTemplate();

    FixedBackOffPolicy fixedBackOffPolicy = new FixedBackOffPolicy();
    fixedBackOffPolicy.setBackOffPeriod(BACK_OFF_PERIOD);
    retryTemplate.setBackOffPolicy(fixedBackOffPolicy);

    SimpleRetryPolicy retryPolicy = new SimpleRetryPolicy();
    retryPolicy.setMaxAttempts(RETRY_ATTEMPTS);
    retryTemplate.setRetryPolicy(retryPolicy);

    return retryTemplate;
  }

  /**
   * Builds the OAuth request body with provider-specific parameters.
   * Subclasses must implement this to provide grant type, scope, and other parameters.
   *
   * @return MultiValueMap containing OAuth request parameters
   */
  protected abstract MultiValueMap<String, String> buildRequestBody();

  /**
   * Returns the provider name for logging purposes.
   *
   * @return provider name (e.g., "Databricks", "Salesforce")
   */
  protected abstract String getProviderName();

  /**
   * Returns the content type for the OAuth request.
   * Default is application/x-www-form-urlencoded.
   *
   * @return content type string
   */
  protected String getContentType() {
    return MediaType.APPLICATION_FORM_URLENCODED_VALUE;
  }

  /**
   * Gets the cached token without refreshing (for testing/debugging).
   *
   * @return Optional containing cached token if available
   */
  public Optional<String> getCachedToken() {
    return Optional.ofNullable(cachedToken);
  }

  /**
   * Gets the token expiry time (for testing/debugging).
   *
   * @return Optional containing token expiry instant if available
   */
  public Optional<Instant> getTokenExpiry() {
    return Optional.ofNullable(tokenExpiry);
  }
}

