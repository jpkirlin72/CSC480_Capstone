--liquibase formatted sql
--changeset deli:001
create table staff_user (
    username varchar(64) primary key,
    password_hash varchar(100) not null,
    role varchar(24) not null check (role in ('EMPLOYEE', 'SHIFT_MANAGER', 'GENERAL_MANAGER')),
    active boolean not null default true
);

create table inventory_item (
    id uuid primary key,
    name varchar(120) not null,
    unit varchar(24) not null,
    created_on date not null,
    opening_quantity numeric(14,3) not null default 0,
    quantity numeric(14,3) not null default 0,
    minimum_quantity numeric(14,3) not null default 0 check (minimum_quantity >= 0),
    active boolean not null default true,
    version bigint not null default 0
);

create unique index inventory_name_unique on inventory_item (lower(name));

-- Serialize inventory changes and audit finalization for a single store.
create table inventory_write_gate (id integer primary key);
insert into inventory_write_gate values (1);

create table daily_audit (
    business_date date primary key,
    revision bigint not null default 0,
    status varchar(12) not null default 'OPEN' check (status in ('OPEN','FINALIZED')),
    reviewer varchar(64) references staff_user(username),
    finalized_at timestamptz
);

create table shipment (
    id uuid primary key,
    reference varchar(120) not null,
    author varchar(64) not null references staff_user(username),
    received_at timestamptz not null
);

create table stock_movement (
    id uuid primary key,
    item_id uuid not null references inventory_item(id),
    kind varchar(12) not null check (kind in ('RECEIPT', 'USAGE', 'WASTE', 'ADJUSTMENT')),
    delta numeric(14,3) not null check (delta <> 0),
    reason varchar(240) not null,
    author varchar(64) not null references staff_user(username),
    entered_at timestamptz not null,
    business_date date not null references daily_audit(business_date),
    status varchar(14) not null check (status in ('PENDING_REVIEW','REVIEWED')),
    shipment_id uuid references shipment(id),
    corrects_id uuid references stock_movement(id),
    check ((kind = 'RECEIPT') = (shipment_id is not null)),
    check ((kind = 'ADJUSTMENT') = (corrects_id is not null)),
    check ((kind = 'RECEIPT' and delta > 0) or
           (kind in ('USAGE','WASTE') and delta < 0) or kind = 'ADJUSTMENT')
);

create index movement_date_idx on stock_movement (business_date, entered_at, id);
create index movement_item_idx on stock_movement (item_id, business_date);

create table audit_item (
    business_date date not null references daily_audit(business_date),
    item_id uuid not null references inventory_item(id),
    name varchar(120) not null,
    unit varchar(24) not null,
    opening numeric(14,3) not null,
    receipts numeric not null,
    usage numeric not null,
    waste numeric not null,
    corrections numeric not null,
    expected numeric(14,3) not null,
    actual_quantity numeric(14,3) check (actual_quantity >= 0),
    note varchar(240) not null,
    primary key (business_date, item_id)
);

create table operation_request (
    request_id uuid primary key,
    fingerprint char(64) not null,
    result_id uuid not null
);

--changeset deli:002
create index shipment_recent_idx on shipment (received_at desc, id desc);
create index movement_shipment_idx on stock_movement (shipment_id) where shipment_id is not null;

--changeset deli:003
alter table stock_movement
    add column recipe_batch_id uuid references operation_request(request_id),
    add constraint recipe_usage_only check (recipe_batch_id is null or kind = 'USAGE');
create index movement_recipe_batch_idx on stock_movement (recipe_batch_id) where recipe_batch_id is not null;
