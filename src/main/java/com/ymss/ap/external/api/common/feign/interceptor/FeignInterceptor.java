package com.ymss.ap.external.api.common.feign.interceptor;

import com.newrelic.api.agent.Trace;
import com.ymss.ap.external.api.common.feign.model.OAuthConstant;
import com.ymss.ap.external.api.common.feign.provider.CachedOAuthTokenProvider;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Feign interceptor that adds OAuth Bearer token to requests.
 * Uses a token provider for token retrieval with caching support.
 */
@RequiredArgsConstructor
@Slf4j
public class FeignInterceptor implements RequestInterceptor {

  private final CachedOAuthTokenProvider<?> tokenProvider;

  @Override
  @Trace
  public void apply(RequestTemplate requestTemplate) {
    // Get access token from provider (will use cache if valid)
    String accessToken = tokenProvider.getAccessToken();

    // Add Authorization header
    requestTemplate.header(
      OAuthConstant.AUTHORIZATION,
      String.format("%s %s", OAuthConstant.BEARER, accessToken)
    );
  }
}
