#!/bin/sh
# Runs once, when the database volume is first created.
# The app and Keycloak each get their own database and user, so neither can read the other's data.
set -eu

create() {
    psql -v ON_ERROR_STOP=1 -U postgres -v name="$1" -v password="$2" <<'SQL'
create user :"name" password :'password';
create database :"name" owner :"name";
revoke connect on database :"name" from public;
SQL
}

create expense_reimbursement "$APP_DB_PASSWORD"
create keycloak "$KEYCLOAK_DB_PASSWORD"
