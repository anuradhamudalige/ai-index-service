package com.ymss.ap.external.api.azure.configuration;

import com.ymss.ap.external.api.common.feign.model.ConfidentialSecurityConfiguration;
import com.ymss.ap.external.api.common.feign.model.OAuthConfiguration;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Configuration;

@RefreshScope
@Configuration
@ConfigurationProperties(prefix = "security.azure")
@Getter
@Setter
@NoArgsConstructor
public class AzureOAuthConfiguration extends OAuthConfiguration {
  private AzureScope openAi;
  private AzureScope databricks;
  private ConfidentialSecurityConfiguration sharepoint;
}
