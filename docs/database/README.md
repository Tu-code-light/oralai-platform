# Database Architecture

Each business service owns a separate PostgreSQL database and its Flyway
migrations. Do not share persistence entities or create cross-service foreign
keys. Use UUIDs for identifiers exchanged through APIs. See
[database-ownership.md](./database-ownership.md) for the system-wide diagram,
[academic-schema.md](./academic-schema.md), and
[exam-schema.md](./exam-schema.md) for OP-5 schemas.
