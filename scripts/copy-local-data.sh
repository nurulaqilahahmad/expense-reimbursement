#!/bin/sh
# One-time copy of the claims data from the PostgreSQL on your PC into the Docker database.
# Runs inside the db container. The database on your PC is only read, never changed.
set -eu

SOURCE_HOST="${SOURCE_HOST:-host.docker.internal}"
DB=expense_reimbursement
DUMP=$(mktemp)
trap 'rm -f "$DUMP"; [ ! -t 0 ] || stty echo' EXIT
trap 'exit 1' INT TERM

target() { psql -X -q -v ON_ERROR_STOP=1 -U postgres -d "$DB" "$@"; }
source_db() { PGPASSWORD="$SOURCE_PASSWORD" psql -X -w -v ON_ERROR_STOP=1 -h "$SOURCE_HOST" -U postgres -d "$DB" "$@"; }

if [ "$(target -tAc 'select count(*) from expense_claim')" != 0 ]; then
    echo "Stopped: the Docker database already has claims, and copying would replace them."
    exit 1
fi

printf 'Password of the PostgreSQL on your PC (hidden while typing): '
[ ! -t 0 ] || stty -echo
IFS= read -r SOURCE_PASSWORD
[ ! -t 0 ] || stty echo
echo

claims=$(source_db -tAc 'select count(*) from expense_claim')
echo "Claims found on your PC: $claims"
if [ "$claims" = 0 ]; then
    echo "Stopped: there is nothing to copy."
    exit 1
fi

PGPASSWORD="$SOURCE_PASSWORD" pg_dump -w -h "$SOURCE_HOST" -U postgres -d "$DB" --data-only \
    -t public.app_user -t public.expense_claim -t public.expense_item -t public.receipt > "$DUMP"

# All or nothing: if any step fails, the Docker database stays as it was
target --single-transaction \
    -c 'truncate app_user, expense_claim, expense_item, receipt' \
    -f "$DUMP" > /dev/null

echo "Copied. The Docker database now contains:"
target -c 'select u.username, u.role, u.identity_provider_id as keycloak_id, count(c.id) as claims
           from app_user u left join expense_claim c on c.employee_id = u.id
           group by u.id order by u.username'
