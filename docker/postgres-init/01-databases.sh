#!/bin/bash
# Creates one isolated PostgreSQL database and owner per business service.
# Runs only on first initialization of the postgres volume.
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v beneficiary_password="$BENEFICIARY_DB_PASSWORD" \
  -v transfer_password="$TRANSFER_DB_PASSWORD" <<'SQL'
CREATE ROLE beneficiary LOGIN PASSWORD :'beneficiary_password';
CREATE ROLE transfer LOGIN PASSWORD :'transfer_password';
CREATE DATABASE beneficiary_db OWNER beneficiary;
CREATE DATABASE transfer_db OWNER transfer;
GRANT ALL PRIVILEGES ON DATABASE beneficiary_db TO beneficiary;
GRANT ALL PRIVILEGES ON DATABASE transfer_db TO transfer;
SQL
