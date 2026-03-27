package com.ymss.ap.external.api.common.feign.interceptor;

import com.ymss.ap.external.api.common.feign.model.OAuthConfiguration;
import com.ymss.ap.external.api.common.feign.provider.CachedOAuthTokenProvider;
import feign.RequestTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@DisplayName("FeignInterceptor - Unit Tests")
class FeignInterceptorTest {

  @Test
  @DisplayName("apply adds Authorization header with Bearer token")
  void apply_addsAuthorizationHeader() {
    @SuppressWarnings("unchecked")
    CachedOAuthTokenProvider<OAuthConfiguration> provider = Mockito.mock(CachedOAuthTokenProvider.class);
    when(provider.getAccessToken()).thenReturn("abc123");

    FeignInterceptor interceptor = new FeignInterceptor(provider);
    RequestTemplate template = new RequestTemplate();

    interceptor.apply(template);

    assertEquals("Bearer abc123", template.headers().get("Authorization").iterator().next());
  }
}

