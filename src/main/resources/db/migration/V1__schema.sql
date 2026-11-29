-- Schema of the decision-service, as described in monedasegura-infra/docs/model.md §2.
-- Never edit this file once merged: later changes go in the next V<n>.

-- Access (RBAC)

CREATE TABLE app_user (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name     varchar(120) NOT NULL,
    email         varchar(160) NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    active        boolean      NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE role (
    id   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code varchar(40) NOT NULL UNIQUE
        CHECK (code IN ('ANALYST', 'RISK_LEAD', 'DATA_SCIENTIST', 'AUDITOR', 'ADMIN')),
    name varchar(80) NOT NULL
);

CREATE TABLE permission (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code        varchar(60)  NOT NULL UNIQUE
        CHECK (code IN ('CASE_READ', 'CASE_RESOLVE', 'RULE_READ', 'RULE_WRITE', 'RULE_APPROVE',
                        'MODEL_READ', 'MODEL_TRAIN', 'SIMULATOR_RUN', 'DASHBOARD_READ', 'USER_ADMIN')),
    description varchar(200) NOT NULL
);

CREATE TABLE user_role (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid        NOT NULL REFERENCES app_user (id),
    role_id     uuid        NOT NULL REFERENCES role (id),
    assigned_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, role_id)
);

CREATE TABLE role_permission (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    role_id       uuid NOT NULL REFERENCES role (id),
    permission_id uuid NOT NULL REFERENCES permission (id),
    UNIQUE (role_id, permission_id)
);

-- Customers and events

CREATE TABLE customer (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name       varchar(120)     NOT NULL,
    document_number varchar(20)      NOT NULL,
    country         char(2)          NOT NULL DEFAULT 'CO',
    home_city       varchar(80)      NOT NULL,
    home_latitude   double precision NOT NULL,
    home_longitude  double precision NOT NULL,
    created_at      timestamptz      NOT NULL DEFAULT now()
);

CREATE TABLE device (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    fingerprint   varchar(64) NOT NULL UNIQUE,
    os            varchar(20) CHECK (os IN ('ANDROID', 'IOS')),
    first_seen_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE session_event (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     uuid        NOT NULL REFERENCES customer (id),
    device_id       uuid        NOT NULL REFERENCES device (id),
    event_type      varchar(30) NOT NULL
        CHECK (event_type IN ('LOGIN_OK', 'LOGIN_FAILED', 'PASSWORD_CHANGED', 'DEVICE_REGISTERED')),
    ip_address      inet,
    idempotency_key varchar(64) NOT NULL UNIQUE,
    occurred_at     timestamptz NOT NULL
);

CREATE INDEX session_event_device_occurred_idx ON session_event (device_id, occurred_at);
CREATE INDEX session_event_customer_device_idx ON session_event (customer_id, device_id);
CREATE INDEX session_event_customer_occurred_idx ON session_event (customer_id, occurred_at);

CREATE TABLE transaction (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     uuid             NOT NULL REFERENCES customer (id),
    device_id       uuid REFERENCES device (id),
    type            varchar(20)      NOT NULL
        CHECK (type IN ('DEBIT', 'CREDIT', 'TRANSFER', 'BALANCE_QUERY')),
    category        varchar(30),
    amount          numeric(14, 2)   NOT NULL,
    currency        char(3)          NOT NULL DEFAULT 'COP',
    latitude        double precision NOT NULL,
    longitude       double precision NOT NULL,
    counterparty    varchar(120),
    source          varchar(20)      NOT NULL CHECK (source IN ('SEED_DATASET', 'SIMULATOR')),
    scenario        varchar(20)
        CHECK (scenario IN ('NORMAL', 'DATASET_FRAUD', 'CARD_FRAUD', 'ORIGINATION', 'ATO')),
    idempotency_key varchar(64)      NOT NULL UNIQUE,
    occurred_at     timestamptz      NOT NULL,
    CHECK (device_id IS NOT NULL OR source = 'SEED_DATASET')
);

CREATE INDEX transaction_device_occurred_idx ON transaction (device_id, occurred_at);
CREATE INDEX transaction_customer_device_idx ON transaction (customer_id, device_id);
CREATE INDEX transaction_customer_occurred_idx ON transaction (customer_id, occurred_at);

-- Decision and model

CREATE TABLE model_version (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trained_by_id   uuid REFERENCES app_user (id),
    version         varchar(20)  NOT NULL,
    trigger         varchar(20)  NOT NULL CHECK (trigger IN ('SCHEDULED', 'MANUAL')),
    algorithm       varchar(30)  NOT NULL,
    metrics_json    jsonb        NOT NULL,
    artifact_uri    varchar(200) NOT NULL UNIQUE,
    artifact_sha256 char(64)     NOT NULL,
    status          varchar(20)  NOT NULL CHECK (status IN ('CANDIDATE', 'ACTIVE', 'RETIRED')),
    trained_at      timestamptz  NOT NULL
);

CREATE TABLE decision (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_id   uuid        NOT NULL REFERENCES transaction (id),
    model_version_id uuid REFERENCES model_version (id),
    kind             varchar(20) NOT NULL CHECK (kind IN ('ORIGINAL', 'REEVALUATION')),
    verdict          varchar(10) NOT NULL CHECK (verdict IN ('APPROVE', 'REVIEW', 'BLOCK')),
    score            numeric(5, 4),
    degraded         boolean     NOT NULL DEFAULT false,
    features_json    jsonb       NOT NULL,
    latency_ms       integer     NOT NULL,
    decided_at       timestamptz NOT NULL
);

CREATE INDEX decision_transaction_idx ON decision (transaction_id);

-- Rules

CREATE TABLE rule (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code        varchar(40)  NOT NULL UNIQUE,
    name        varchar(120) NOT NULL,
    description text,
    created_at  timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE rule_version (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_id          uuid        NOT NULL REFERENCES rule (id),
    created_by_id    uuid        NOT NULL REFERENCES app_user (id),
    approved_by_id   uuid REFERENCES app_user (id),
    version          integer     NOT NULL,
    condition_json   jsonb       NOT NULL,
    action           varchar(10) NOT NULL CHECK (action IN ('REVIEW', 'BLOCK')),
    status           varchar(20) NOT NULL
        CHECK (status IN ('DRAFT', 'SHADOW', 'PENDING_APPROVAL', 'ACTIVE', 'RETIRED')),
    backtest_json    jsonb,
    created_at       timestamptz NOT NULL DEFAULT now(),
    approved_at      timestamptz,
    rejection_reason text,
    UNIQUE (rule_id, version),
    CHECK (approved_by_id IS NULL OR approved_by_id <> created_by_id)
);

CREATE TABLE decision_rule_hit (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    decision_id     uuid    NOT NULL REFERENCES decision (id),
    rule_version_id uuid    NOT NULL REFERENCES rule_version (id),
    matched         boolean NOT NULL,
    shadow          boolean NOT NULL DEFAULT false
);

CREATE INDEX decision_rule_hit_decision_idx ON decision_rule_hit (decision_id);
CREATE INDEX decision_rule_hit_rule_version_idx ON decision_rule_hit (rule_version_id);

-- Cases

CREATE TABLE fraud_case (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    decision_id    uuid        NOT NULL UNIQUE REFERENCES decision (id),
    assigned_to_id uuid REFERENCES app_user (id),
    status         varchar(20) NOT NULL CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED')),
    label          varchar(20) CHECK (label IN ('CONFIRMED_FRAUD', 'DISMISSED')),
    notes          text,
    opened_at      timestamptz NOT NULL,
    resolved_at    timestamptz
);
