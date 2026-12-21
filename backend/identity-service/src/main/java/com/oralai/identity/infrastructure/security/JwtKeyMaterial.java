package com.oralai.identity.infrastructure.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class JwtKeyMaterial {
    private final String activeKeyId;
    private final JWKSource<SecurityContext> jwkSource;
    private final JWKSet jwkSet;

    private JwtKeyMaterial(String activeKeyId, List<JWK> keys) {
        this.activeKeyId = activeKeyId;
        this.jwkSet = new JWKSet(keys);
        this.jwkSource = new ImmutableJWKSet<>(jwkSet);
    }

    public static JwtKeyMaterial load(JwtProperties properties) {
        try {
            if (isBlank(properties.keyId())
                    || isBlank(properties.privateKeyPath())
                    || isBlank(properties.publicKeyPath())) {
                throw new IllegalStateException("JWT signing key configuration is incomplete");
            }

            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            RSAPrivateKey privateKey = (RSAPrivateKey) keyFactory.generatePrivate(
                    new PKCS8EncodedKeySpec(readPem(properties.privateKeyPath())));
            RSAPublicKey publicKey = (RSAPublicKey) keyFactory.generatePublic(
                    new X509EncodedKeySpec(readPem(properties.publicKeyPath())));
            verifyKeyPair(privateKey, publicKey);
            if (publicKey.getModulus().bitLength() < 2048) {
                throw new IllegalStateException("RSA signing keys must be at least 2048 bits");
            }

            RSAKey activeKey = new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .keyID(properties.keyId())
                    .build();

            List<JWK> keys = new ArrayList<>();
            keys.add(activeKey);
            if (!isBlank(properties.previousPublicJwksPath())) {
                JWKSet previousKeys = JWKSet.parse(Files.readString(
                        Path.of(properties.previousPublicJwksPath()), StandardCharsets.UTF_8));
                for (JWK key : previousKeys.getKeys()) {
                    if (!(key instanceof RSAKey rsaKey)
                            || rsaKey.isPrivate()
                            || rsaKey.getKeyID() == null
                            || rsaKey.getKeyID().equals(properties.keyId())) {
                        throw new IllegalStateException("Previous JWKS must contain unique public RSA keys only");
                    }
                    keys.add(rsaKey.toPublicJWK());
                }
            }

            Set<String> keyIds = new HashSet<>();
            for (JWK key : keys) {
                if (!keyIds.add(key.getKeyID())) {
                    throw new IllegalStateException("JWT key identifiers must be unique");
                }
            }
            return new JwtKeyMaterial(properties.keyId(), keys);
        } catch (IOException | GeneralSecurityException | java.text.ParseException exception) {
            throw new IllegalStateException("Could not load JWT signing key material", exception);
        }
    }

    public String activeKeyId() {
        return activeKeyId;
    }

    public JWKSource<SecurityContext> jwkSource() {
        return jwkSource;
    }

    public JWKSet publicJwkSet() {
        return jwkSet.toPublicJWKSet();
    }

    private static byte[] readPem(String path) throws IOException {
        String pem = Files.readString(Path.of(path), StandardCharsets.US_ASCII);
        String base64 = pem.replaceAll("-----BEGIN [^-]+-----|-----END [^-]+-----|\\s", "");
        return Base64.getDecoder().decode(base64);
    }

    private static void verifyKeyPair(RSAPrivateKey privateKey, RSAPublicKey publicKey)
            throws GeneralSecurityException {
        byte[] challenge = "ORALAI JWT key-pair validation".getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(challenge);
        byte[] signature = signer.sign();

        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        if (!verifier.verify(signature)) {
            throw new GeneralSecurityException("JWT signing and verification keys do not match");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
