# Security

Identity Service is the planned issuer of RSA-signed JWTs. Other services must
validate signatures, issuer, audience, and expiration independently, then apply
role, permission, and resource-ownership checks. Never trust client-supplied
roles, store plaintext passwords, or expose signing private keys.

No authentication or authorization behavior is implemented by this
initialization.
