-- Constraint names match those Hibernate generated, so older and new databases stay the same

create table app_user (
    id                   uuid         not null primary key,
    identity_provider_id varchar(255) not null constraint ukorwn7r6db1la6qg3mvfxmqmfu unique,
    username             varchar(255) not null constraint uk3k4cplvh82srueuttfkwnylq0 unique,
    email                varchar(255) not null constraint uk1j9d9a06i600gd43uu3km82jw unique,
    first_name           varchar(255) not null,
    last_name            varchar(255) not null,
    role                 varchar(255) not null
        constraint app_user_role_check check (role in ('EMPLOYEE', 'MANAGER', 'FINANCE', 'ADMIN'))
);

create table expense_claim (
    id               uuid           not null primary key,
    title            varchar(255)   not null,
    description      varchar(1000)  not null,
    status           varchar(255)   not null
        constraint expense_claim_status_check
            check (status in ('DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'PAID')),
    total_amount     numeric(12, 2) not null,
    employee_id      uuid constraint fkiemrvyndpwdrb1ls7v3ynd10t references app_user (id),
    submission_date  timestamp(6),
    rejection_reason varchar(1000),
    rejected_at      timestamp(6),
    approved_at      timestamp(6),
    paid_at          timestamp(6),
    created_at       timestamp(6)   not null,
    updated_at       timestamp(6)
);

create table expense_item (
    id           uuid           not null primary key,
    claim_id     uuid           not null constraint fk5guddw8m1xe07w762clwbgfux references expense_claim (id),
    description  varchar(255)   not null,
    amount       numeric(12, 2) not null,
    expense_date date           not null,
    category     varchar(255)   not null
        constraint expense_item_category_check
            check (category in ('TRANSPORT', 'MEAL', 'ACCOMMODATION', 'PARKING', 'OFFICE_SUPPLIES', 'OTHER'))
);

create table receipt (
    id                uuid         not null primary key,
    item_id           uuid         not null constraint fkop9qnnkh04xeyot3w13558tfq references expense_item (id),
    object_key        varchar(255) not null constraint uk93bh3jrsousmyc80jnhqeoqr0 unique,
    original_filename varchar(255) not null,
    content_type      varchar(255) not null,
    size_bytes        bigint       not null,
    uploaded_at       timestamp(6) not null
);
