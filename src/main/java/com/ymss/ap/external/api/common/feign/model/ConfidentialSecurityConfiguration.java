package com.ymss.ap.external.api.common.feign.model;

import com.ymss.ap.external.api.azure.configuration.AzureScope;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ConfidentialSecurityConfiguration extends AzureScope {
  private String certificate;
  private String thumbprint;
}
