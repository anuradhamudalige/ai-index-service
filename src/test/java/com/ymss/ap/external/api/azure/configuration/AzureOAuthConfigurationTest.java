package com.ymss.ap.external.api.azure.configuration;

import com.ymss.ap.external.api.common.feign.model.ConfidentialSecurityConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

@DisplayName("AzureOAuthConfiguration - Unit Tests")
class AzureOAuthConfigurationTest {

  @Test
  @DisplayName("inherits base oauth fields and stores scopes")
  void fields_areStored() {
    AzureOAuthConfiguration config = new AzureOAuthConfiguration();
    AzureScope openAi = new AzureScope();
    openAi.setScope("https://cognitiveservices.azure.com/.default");

    ConfidentialSecurityConfiguration sharepoint = new ConfidentialSecurityConfiguration();
    sharepoint.setCertificate("cert.pem");
    sharepoint.setThumbprint("thumb");

    config.setUrl("https://oauth.local");
    config.setClientId("cid");
    config.setClientSecret("secret");
    config.setOpenAi(openAi);
    config.setSharepoint(sharepoint);

    assertEquals("https://oauth.local", config.getUrl());
    assertEquals("cid", config.getClientId());
    assertSame(openAi, config.getOpenAi());
    assertEquals("cert.pem", config.getSharepoint().getCertificate());
  }
}

