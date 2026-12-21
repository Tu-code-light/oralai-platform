# Security

Identity Service issues RSA-signed access tokens and rotating refresh tokens.
The Gateway and each resource service independently validate bearer-token
signature, issuer, audience, required claims, and expiration. Services apply
permission checks locally; the gateway is not an authorization boundary.

- [Authentication endpoints and lifecycle](./authentication.md)
- [JWT architecture and key rotation](./jwt-architecture.md)
- [Roles, permissions, and enforcement](./rbac.md)
- [Service-to-service credentials](./service-to-service-security.md)

Academic Service enforces lecturer-to-subject ownership, and Exam Service
enforces exam-officer/candidate assignments. Submission, Scoring, and Learning
Outcome business APIs are not implemented yet, so their resource ownership
checks remain blocked on those domain APIs and schemas. Never treat a
permission alone as proof of resource ownership.
