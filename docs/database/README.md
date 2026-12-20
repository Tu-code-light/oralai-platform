# Database Architecture

Each business service owns a separate PostgreSQL database and its Flyway
migrations. Do not share persistence entities or create cross-service foreign
keys. Use UUIDs for identifiers exchanged through APIs. Schema migration
configuration will be added with the relevant service work; this initialization
does not create database credentials or schemas.
