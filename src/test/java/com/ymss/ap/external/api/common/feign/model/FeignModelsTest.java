package com.ymss.ap.external.api.common.feign.model;

import com.ymss.ap.external.api.azure.configuration.AzureScope;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Feign Model Classes - Unit Tests")
class FeignModelsTest {

  @Test
  @DisplayName("oauth configuration and response objects store values")
  void oauthObjects_storeValues() {
    OAuthConfiguration config = new OAuthConfiguration();
    config.setUrl("https://oauth.local");
    config.setClientId("id");
    config.setClientSecret("secret");
    config.setGrantType("client_credentials");
    config.setTenantId("tenant");

    OAuthResponse response = OAuthResponse.builder()
      .accessToken("token")
      .tokenType("Bearer")
      .expiresIn(3600)
      .build();

    assertEquals("https://oauth.local", config.getUrl());
    assertEquals("id", config.getClientId());
    assertEquals("token", response.getAccessToken());
    assertEquals("Bearer", response.getTokenType());
    assertEquals(3600, response.getExpiresIn());
  }

  @Test
  @DisplayName("azure scope inheritance for confidential security configuration")
  void confidentialSecurityConfiguration_extendsScope() {
    ConfidentialSecurityConfiguration cfg = new ConfidentialSecurityConfiguration();
    cfg.setCertificate("cert");
    cfg.setThumbprint("thumb");
    cfg.setScope("scope-value");

    assertEquals("cert", cfg.getCertificate());
    assertEquals("thumb", cfg.getThumbprint());
    assertEquals("scope-value", cfg.getScope());

    AzureScope scope = new AzureScope();
    scope.setScope("openai-scope");
    assertEquals("openai-scope", scope.getScope());
  }

  @Test
  @DisplayName("oauth constants expose expected names")
  void oauthConstants_valuesMatch() {
    assertEquals("client_id", OAuthConstant.CLIENT_ID);
    assertEquals("Authorization", OAuthConstant.AUTHORIZATION);
    assertEquals("Bearer", OAuthConstant.BEARER);
  }
}

