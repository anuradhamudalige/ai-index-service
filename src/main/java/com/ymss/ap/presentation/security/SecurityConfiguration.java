package com.ymss.ap.presentation.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfiguration {

  public static final String CONTENT_SECURITY_POLICY = "script-src 'self'";

  /**
   * Allow all requests regardless of profile.
   *
   * @throws Exception Exception
   */

  @Bean
  protected SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    return http.headers(headers ->
        headers.contentSecurityPolicy(
          cps -> cps.policyDirectives(CONTENT_SECURITY_POLICY)))
      .csrf(csrf -> csrf.ignoringRequestMatchers("/**"))
      .authorizeHttpRequests(auth -> auth
        .requestMatchers("/**").permitAll())
      .httpBasic(Customizer.withDefaults())
      .formLogin(Customizer.withDefaults())
      .cors(Customizer.withDefaults())
      .build();
  }
}