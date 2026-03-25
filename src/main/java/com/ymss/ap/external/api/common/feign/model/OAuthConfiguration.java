package com.ymss.ap.external.api.common.feign.model;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OAuthConfiguration {
  private String url;
  private String clientId;
  private String clientSecret;
  private String grantType;
  private String tenantId;
}
