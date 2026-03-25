package com.ymss.ap.external.api.common.configuration;

import com.azure.identity.ClientCertificateCredentialBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class BeanConfiguration {
  @Bean
  public RestTemplate restTemplate(RestTemplate restTemplate) {
    return new RestTemplate();
  }

  @Bean
  public ClientCertificateCredentialBuilder clientCertificateCredentialBuilder() {
    return new ClientCertificateCredentialBuilder();
  }
}
