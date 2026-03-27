package com.ymss.ap.external.api.common.configuration;

import com.azure.identity.ClientCertificateCredentialBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;

@DisplayName("BeanConfiguration - Unit Tests")
class BeanConfigurationTest {

  @Test
  @DisplayName("restTemplate bean returns a new instance")
  void restTemplate_returnsNewInstance() {
    BeanConfiguration configuration = new BeanConfiguration();
    RestTemplate input = new RestTemplate();

    RestTemplate result = configuration.restTemplate(input);

    assertNotNull(result);
    assertNotSame(input, result);
  }

  @Test
  @DisplayName("clientCertificateCredentialBuilder bean is created")
  void clientCertificateCredentialBuilder_isCreated() {
    BeanConfiguration configuration = new BeanConfiguration();

    ClientCertificateCredentialBuilder result = configuration.clientCertificateCredentialBuilder();

    assertNotNull(result);
  }
}

