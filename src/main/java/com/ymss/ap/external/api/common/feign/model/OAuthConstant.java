package com.ymss.ap.external.api.common.feign.model;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class OAuthConstant {
  public static final String CLIENT_ID = "client_id";
  public static final String CLIENT_SECRET = "client_secret";
  public static final String GRANT_TYPE = "grant_type";
  public static final String SCOPE = "scope";
  public static final String AUTHORIZATION = "Authorization";
  public static final String BEARER = "Bearer";
}
