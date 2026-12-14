package com.vitta.vittaBackend.security.support;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuração dos tokens ({@code api.security.token.*}): segredo do JWT e prazos do access e do refresh token.
 * O access token fica longo (30 dias) até o app renovar sozinho na Fase 5; aí cai para minutos.
 */
@ConfigurationProperties(prefix = "api.security.token")
public record TokenProperties(String secret, Duration accessTtl, Duration refreshTtl) {
}
