package com.ymss.ap.external.api.common.feign.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OAuthResponse {
  @JsonProperty("id")
  private String id;
  @JsonProperty("access_token")
  private String accessToken;
  @JsonProperty("instance_url")
  private String instanceUrl;
  @JsonProperty("token_type")
  private String tokenType;
  @JsonProperty("issued_at")
  private String issuedAt;
  @JsonProperty("signature")
  private String signature;
  @JsonProperty("expires_in")
  private Integer expiresIn;
}
