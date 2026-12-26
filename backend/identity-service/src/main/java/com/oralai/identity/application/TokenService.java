package com.oralai.identity.application;

import com.oralai.identity.domain.model.UserAccount;
import com.oralai.identity.infrastructure.security.JwtKeyMaterial;
import com.oralai.identity.infrastructure.security.JwtProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class TokenService {
    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final JwtKeyMaterial keyMaterial;
    private final Clock clock;

    public TokenService(
            JwtEncoder jwtEncoder, JwtProperties properties, JwtKeyMaterial keyMaterial, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.keyMaterial = keyMaterial;
        this.clock = clock;
    }

    public IssuedAccessToken issueUserToken(UserAccount user) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(user.id().toString())
                .audience(List.of(properties.userAudience()))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("token_type", "user")
                .claim("roles", user.roleCodes())
                .claim("permissions", user.permissions())
                .build();
        return new IssuedAccessToken(encode(claims), properties.accessTokenTtl().toSeconds());
    }

    public IssuedAccessToken issueServiceToken(
            String clientId, String audience, Collection<String> permissions) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject("service:" + clientId)
                .audience(List.of(audience))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("token_type", "service")
                .claim("client_id", clientId)
                .claim("permissions", Set.copyOf(permissions))
                .build();
        return new IssuedAccessToken(encode(claims), properties.accessTokenTtl().toSeconds());
    }

    private String encode(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(keyMaterial.activeKeyId())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
