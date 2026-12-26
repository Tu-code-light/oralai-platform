package com.oralai.identity.infrastructure.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({JwtProperties.class, ServiceClientsProperties.class, AuthAttemptProperties.class})
public class IdentityJwtConfiguration {
    @Bean
    JwtKeyMaterial jwtKeyMaterial(JwtProperties properties) {
        return JwtKeyMaterial.load(properties);
    }

    @Bean
    JwtEncoder jwtEncoder(JwtKeyMaterial keyMaterial) {
        return new NimbusJwtEncoder(keyMaterial.jwkSource());
    }

    @Bean
    JwtDecoder jwtDecoder(JwtKeyMaterial keyMaterial, JwtProperties properties) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
                JWSAlgorithm.RS256, keyMaterial.jwkSource()));
        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        decoder.setJwtValidator(JwtValidation.validators(properties.issuer(), properties.userAudience()));
        return decoder;
    }
}
