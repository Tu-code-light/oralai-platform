package com.oralai.identity.infrastructure.security;

import java.util.Collection;
import java.util.Set;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

public final class JwtValidation {
    private static final Set<String> REQUIRED_CLAIMS = Set.of("sub", "iss", "aud", "iat", "exp", "jti");

    private JwtValidation() {
    }

    public static OAuth2TokenValidator<Jwt> validators(String issuer, String audience) {
        return new OAuth2TokenValidator<>() {
            @Override
            public OAuth2TokenValidatorResult validate(Jwt jwt) {
                if (!jwt.getClaims().keySet().containsAll(REQUIRED_CLAIMS)) {
                    return failure("JWT is missing a required claim");
                }
                OAuth2TokenValidatorResult standard =
                        JwtValidators.createDefaultWithIssuer(issuer).validate(jwt);
                if (standard.hasErrors()) {
                    return standard;
                }
                Object claimAudiences = jwt.getClaims().get("aud");
                if (!(claimAudiences instanceof Collection<?> values)
                        || values.stream().noneMatch(audience::equals)) {
                    return failure("JWT audience is not accepted");
                }
                return OAuth2TokenValidatorResult.success();
            }
        };
    }

    private static OAuth2TokenValidatorResult failure(String description) {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", description, null));
    }
}
