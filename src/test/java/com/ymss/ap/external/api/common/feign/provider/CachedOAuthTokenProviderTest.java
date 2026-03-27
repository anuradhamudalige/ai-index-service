package com.ymss.ap.external.api.common.feign.provider;

import com.ymss.ap.external.api.common.feign.model.OAuthConfiguration;
import com.ymss.ap.external.api.common.feign.model.OAuthResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("CachedOAuthTokenProvider - Unit Tests")
class CachedOAuthTokenProviderTest {

  @Test
  @DisplayName("getAccessToken caches token until expiry")
  void getAccessToken_usesCacheWhenValid() {
    OAuthConfiguration cfg = new OAuthConfiguration();
    cfg.setUrl("https://token.local");
    RestTemplate restTemplate = mock(RestTemplate.class);

    OAuthResponse tokenResponse = OAuthResponse.builder().accessToken("token-1").expiresIn(3600).build();
    when(restTemplate.postForObject(eq("https://token.local"), any(), eq(OAuthResponse.class)))
      .thenReturn(tokenResponse);

    TestOAuthTokenProvider provider = new TestOAuthTokenProvider(cfg, restTemplate);

    String first = provider.getAccessToken();
    String second = provider.getAccessToken();

    assertEquals("token-1", first);
    assertEquals("token-1", second);
    verify(restTemplate, times(1)).postForObject(eq("https://token.local"), any(), eq(OAuthResponse.class));
  }

  @Test
  @DisplayName("getAccessToken throws when oauth response is invalid")
  void getAccessToken_whenInvalidResponse_throws() {
    OAuthConfiguration cfg = new OAuthConfiguration();
    cfg.setUrl("https://token.local");
    RestTemplate restTemplate = mock(RestTemplate.class);

    when(restTemplate.postForObject(eq("https://token.local"), any(), eq(OAuthResponse.class)))
      .thenReturn(OAuthResponse.builder().accessToken(null).build());

    TestOAuthTokenProvider provider = new TestOAuthTokenProvider(cfg, restTemplate);

    RuntimeException ex = assertThrows(RuntimeException.class, provider::getAccessToken);
    assertTrue(ex.getMessage().contains("Failed to obtain OAuth token"));
  }

  @Test
  @DisplayName("calculateTokenExpiry applies safety margin for normal expiry")
  void calculateTokenExpiry_withProvidedExpiry_appliesSafetyMargin() {
    TestOAuthTokenProvider provider = new TestOAuthTokenProvider(new OAuthConfiguration(), mock(RestTemplate.class));

    Instant before = Instant.now().plusSeconds(3295);
    Instant expiry = provider.callCalculateTokenExpiry(3600);
    Instant after = Instant.now().plusSeconds(3305);

    assertTrue(expiry.isAfter(before));
    assertTrue(expiry.isBefore(after));
  }

  @Test
  @DisplayName("calculateTokenExpiry uses default when expiry missing or too small")
  void calculateTokenExpiry_whenMissingOrSmall_usesDefault() {
    TestOAuthTokenProvider provider = new TestOAuthTokenProvider(new OAuthConfiguration(), mock(RestTemplate.class));

    Instant minExpected = Instant.now().plusSeconds(3290);
    Instant expirySmall = provider.callCalculateTokenExpiry(100);
    Instant expiryNull = provider.callCalculateTokenExpiry(null);
    Instant maxExpected = Instant.now().plusSeconds(3310);

    assertTrue(expirySmall.isAfter(minExpected));
    assertTrue(expirySmall.isBefore(maxExpected));
    assertTrue(expiryNull.isAfter(minExpected));
    assertTrue(expiryNull.isBefore(maxExpected));
  }

  private static class TestOAuthTokenProvider extends CachedOAuthTokenProvider<OAuthConfiguration> {

    TestOAuthTokenProvider(OAuthConfiguration configuration, RestTemplate restTemplate) {
      super(configuration, restTemplate);
    }

    @Override
    protected MultiValueMap<String, String> buildRequestBody() {
      MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
      body.add("grant_type", "client_credentials");
      return body;
    }

    @Override
    protected String getProviderName() {
      return "Test";
    }

    @Override
    protected RetryTemplate buildRetryTemplate() {
      RetryTemplate retryTemplate = new RetryTemplate();
      retryTemplate.setThrowLastExceptionOnExhausted(true);
      return retryTemplate;
    }

    Instant callCalculateTokenExpiry(Integer expiresIn) {
      return calculateTokenExpiry(expiresIn);
    }
  }
}

