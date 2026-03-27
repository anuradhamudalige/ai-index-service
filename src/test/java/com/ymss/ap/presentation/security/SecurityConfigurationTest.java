package com.ymss.ap.presentation.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SecurityConfiguration - Unit Tests")
class SecurityConfigurationTest {

  @InjectMocks
  private SecurityConfiguration securityConfiguration;

  @Mock
  private HttpSecurity httpSecurity;

  @Mock
  private DefaultSecurityFilterChain securityFilterChain;

  @Test
  @DisplayName("filterChain configures security and returns built chain")
  void filterChain_configuresHttpSecurityAndBuildsChain() throws Exception {
    when(httpSecurity.headers(any(Customizer.class))).thenReturn(httpSecurity);
    when(httpSecurity.csrf(any(Customizer.class))).thenReturn(httpSecurity);
    when(httpSecurity.authorizeHttpRequests(any(Customizer.class))).thenReturn(httpSecurity);
    when(httpSecurity.httpBasic(any(Customizer.class))).thenReturn(httpSecurity);
    when(httpSecurity.formLogin(any(Customizer.class))).thenReturn(httpSecurity);
    when(httpSecurity.cors(any(Customizer.class))).thenReturn(httpSecurity);
    when(httpSecurity.build()).thenReturn(securityFilterChain);

    SecurityFilterChain result = securityConfiguration.filterChain(httpSecurity);

    assertSame(securityFilterChain, result);
    verify(httpSecurity).headers(any(Customizer.class));
    verify(httpSecurity).csrf(any(Customizer.class));
    verify(httpSecurity).authorizeHttpRequests(any(Customizer.class));
    verify(httpSecurity).httpBasic(any(Customizer.class));
    verify(httpSecurity).formLogin(any(Customizer.class));
    verify(httpSecurity).cors(any(Customizer.class));
    verify(httpSecurity).build();
  }

  @Test
  @DisplayName("content security policy constant matches expected directives")
  void contentSecurityPolicyConstant_matchesExpectedValue() {
    assertEquals("script-src 'self'", SecurityConfiguration.CONTENT_SECURITY_POLICY);
  }
}
