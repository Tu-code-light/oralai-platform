# JWT Architecture

Identity Service signs tokens with RSA-256 (`RS256`). It alone reads the
configured private key. The public JWKS endpoint contains the active public key
and, during rotation, explicitly configured previous public keys.

## Required access-token claims

`sub`, `iss`, `aud`, `iat`, `exp`, and `jti` are required and independently
validated by Identity Service, API Gateway, Academic, Exam, Submission, and
Scoring services. User tokens use the configured `oralai-api` audience by
default; service tokens use the audience configured for their client. Resource
servers accept the common user audience and their own service audience. Each
service has an independent `*_JWT_AUDIENCES` setting; do not broaden one
service's audience list to simplify deployment.

User tokens carry role and permission codes derived from Identity-owned
database assignments. Service tokens have a `service:<client-id>` subject,
`token_type=service`, a single configured audience, and only the permissions
granted to that client. Tokens contain no password, password hash, or sensitive
profile information.

Identity and every resource server allow only `RS256`, require the configured
issuer and an explicitly accepted audience, and validate signature, `iat`,
`exp`, and required claims. Unsigned tokens (`alg=none`) and other signing
algorithms are rejected. Authorization never trusts role or permission values
from request parameters or payloads.

## Key configuration

Configure these environment variables for Identity Service:

| Variable | Purpose |
| --- | --- |
| `JWT_KEY_ID` | Unique `kid` for the active key. |
| `JWT_PRIVATE_KEY_PATH` | PKCS#8 PEM private key; never commit or distribute it. |
| `JWT_PUBLIC_KEY_PATH` | X.509 SubjectPublicKeyInfo PEM public key. |
| `JWT_PREVIOUS_PUBLIC_JWKS_PATH` | Optional public-only JWKS used during rotation. |
| `JWT_ISSUER` | Exact issuer URI expected by every resource server. |
| `JWT_USER_AUDIENCE` | User-token audience; defaults to `oralai-api`. |
| `JWT_ACCESS_TOKEN_TTL` | Access lifetime; defaults to `PT10M`. |
| `JWT_REFRESH_TOKEN_TTL` | Refresh lifetime; defaults to `P30D`. |

Generate keys outside version control, for example with OpenSSL:

```powershell
New-Item -ItemType Directory -Force secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out secrets/identity-private.pem
openssl pkey -in secrets/identity-private.pem -pubout -out secrets/identity-public.pem
```

Set `JWT_PRIVATE_KEY_PATH=secrets/identity-private.pem` and
`JWT_PUBLIC_KEY_PATH=secrets/identity-public.pem`. Keep the private key in a
secret manager in shared/production environments. Startup fails closed if key
paths or key ID are missing, malformed, or mismatched.

## Rotation procedure

1. Generate a new RSA keypair and assign a never-reused `kid`.
2. Deploy the new public key in the previous-public JWKS list to resource
   servers (or ensure they consume the live JWKS).
3. Switch Identity Service to the new private/public key and retain the prior
   public key in `JWT_PREVIOUS_PUBLIC_JWKS_PATH`.
4. Confirm JWKS contains both public keys and newly issued tokens use the new
   `kid`.
5. Retain the old public key for at least the maximum access-token lifetime
   plus clock-skew allowance; then remove it from the previous-key set.
6. Securely retire the old private key. Never publish or package either private
   key.

All resource servers use issuer and audience validators plus standard timestamp
validation. JWKS is fetched on demand by resource servers and must be reachable
from their runtime network. A JWKS outage can prevent validation of a token
whose key is not cached; monitor identity availability and deploy public keys
according to the target environment's availability requirements.
