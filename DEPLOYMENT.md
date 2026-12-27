# Deployment

Runs the frontend, backend, Keycloak and PostgreSQL on one Linux server with Docker Compose.

## Before you start

- A server with Docker and at least 4 GB of memory (8 GB is comfortable), with only ports 22, 80 and 443 open
- A DuckDNS name pointing to the server's IP address. `app.`, `api.` and `auth.` in front of it work automatically
- A private storage bucket for receipts, and an access key limited to that bucket

## First deployment

On the server:

```bash
git clone https://github.com/nurulaqilahahmad/expense-reimbursement.git
cd expense-reimbursement
cp .env.production.example .env
nano .env
docker compose -f compose.prod.yaml up -d --build
```

Fill in every value in `.env` except `STORAGE_ENDPOINT`. The first start takes a few minutes.

Check that it works: `https://api.<your domain>/api/health`

## Create users

1. Open `https://auth.<your domain>/admin` and log in as `admin` with `KEYCLOAK_ADMIN_PASSWORD`.
2. Create a permanent administrator with a strong password, then delete the temporary `admin` user.
3. Switch to the **expense-reimbursement** realm.
4. Add each user with an email, first name and last name, and set a password.
5. Under **Role mapping**, assign a client role from `expense-reimbursement-api`: `EMPLOYEE`, `MANAGER` or `FINANCE`.

## Update to a new version

```bash
git pull
docker compose -f compose.prod.yaml up -d --build
```

## Useful commands

```bash
docker compose -f compose.prod.yaml ps
docker compose -f compose.prod.yaml logs -f server
docker compose -f compose.prod.yaml down
```

Never add `-v` to `down`: it deletes the database.

## Changing the database

Add a new file such as `V2__add_department.sql` in `src/main/resources/db/migration`. It runs once, at the next start.
Never edit a migration that has already run.
