package com.oralai.identity.presentation;

import com.oralai.identity.infrastructure.security.JwtKeyMaterial;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JwksController {
    private final JwtKeyMaterial keyMaterial;

    public JwksController(JwtKeyMaterial keyMaterial) {
        this.keyMaterial = keyMaterial;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return keyMaterial.publicJwkSet().toJSONObject();
    }
}
