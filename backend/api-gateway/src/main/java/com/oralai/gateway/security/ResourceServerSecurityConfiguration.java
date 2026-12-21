package com.oralai.gateway.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration(proxyBeanMethods = false)
public class ResourceServerSecurityConfiguration {
    @Bean
    JwtDecoder gatewayJwtDecoder(
            @Value("${oralai.security.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${oralai.security.jwt.issuer}") String issuer,
            @Value("${oralai.security.jwt.accepted-audiences}") Set<String> audiences) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(validators(issuer, audiences));
        return decoder;
    }

    @Bean
    SecurityFilterChain gatewaySecurityFilterChain(
            HttpSecurity http,
            Converter<Jwt, AbstractAuthenticationToken> converter,
            CorsConfigurationSource corsConfigurationSource) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/v3/api-docs/**", "/swagger-ui/**")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/logout",
                                "/api/v1/auth/service-token")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(401);
                            response.setHeader("WWW-Authenticate", "Bearer");
                            response.setContentType("application/json");
                            response.getWriter().write(
                                    "{\"success\":false,\"message\":\"Unauthorized\",\"code\":\"UNAUTHORIZED\","
                                            + "\"errors\":[],\"timestamp\":\"" + Instant.now() + "\"}");
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(403);
                            response.setContentType("application/json");
                            response.getWriter().write(
                                    "{\"success\":false,\"message\":\"Forbidden\",\"code\":\"FORBIDDEN\","
                                            + "\"errors\":[],\"timestamp\":\"" + Instant.now() + "\"}");
                        }))
                .build();
    }

    @Bean
    Converter<Jwt, AbstractAuthenticationToken> gatewayJwtAuthenticationConverter() {
        return jwt -> {
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            addAuthorities(authorities, jwt.getClaim("permissions"), "");
            addAuthorities(authorities, jwt.getClaim("roles"), "ROLE_");
            return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
        };
    }

    private static OAuth2TokenValidator<Jwt> validators(String issuer, Set<String> audiences) {
        OAuth2TokenValidator<Jwt> claims = jwt -> {
            if (!jwt.getClaims().keySet().containsAll(Set.of("sub", "iss", "aud", "iat", "exp", "jti"))) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "JWT is missing a required claim", null));
            }
            Object audienceClaim = jwt.getClaims().get("aud");
            if (!(audienceClaim instanceof Collection<?> values)
                    || values.stream().noneMatch(value -> audiences.contains(String.valueOf(value)))) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "JWT audience is not accepted", null));
            }
            return OAuth2TokenValidatorResult.success();
        };
        return jwt -> {
            OAuth2TokenValidatorResult requiredClaims = claims.validate(jwt);
            return requiredClaims.hasErrors()
                    ? requiredClaims
                    : JwtValidators.createDefaultWithIssuer(issuer).validate(jwt);
        };
    }

    private static void addAuthorities(
            List<SimpleGrantedAuthority> authorities, Object claim, String prefix) {
        if (claim instanceof Collection<?> values) {
            values.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .map(value -> new SimpleGrantedAuthority(prefix + value))
                    .forEach(authorities::add);
        }
    }
}
