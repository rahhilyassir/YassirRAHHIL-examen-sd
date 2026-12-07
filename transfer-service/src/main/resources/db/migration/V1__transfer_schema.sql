CREATE TABLE transfer_view (
    id                     VARCHAR(36)    NOT NULL,
    customer_id            VARCHAR(80)    NOT NULL,
    beneficiary_id         VARCHAR(36)    NOT NULL,
    beneficiary_first_name VARCHAR(60)    NOT NULL,
    beneficiary_last_name  VARCHAR(60)    NOT NULL,
    source_account_rib     VARCHAR(24)    NOT NULL,
    amount                 NUMERIC(19, 2) NOT NULL,
    currency               VARCHAR(3)     NOT NULL,
    description            VARCHAR(255)   NOT NULL,
    type                   VARCHAR(20)    NOT NULL,
    status                 VARCHAR(20)    NOT NULL,
    requested_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    executed_at            TIMESTAMP WITH TIME ZONE,
    rejected_at            TIMESTAMP WITH TIME ZONE,
    canceled_at            TIMESTAMP WITH TIME ZONE,
    reason                 VARCHAR(255),
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_transfer_view PRIMARY KEY (id),
    CONSTRAINT ck_transfer_view_amount CHECK (amount > 100),
    CONSTRAINT ck_transfer_view_type CHECK (type IN ('NORMAL', 'INSTANT')),
    CONSTRAINT ck_transfer_view_status CHECK (status IN ('PENDING', 'EXECUTED', 'REJECTED', 'CANCELED'))
);

CREATE INDEX idx_transfer_view_customer_requested
    ON transfer_view (customer_id, requested_at);

CREATE TABLE transfer_idempotency (
    id                     VARCHAR(36)  NOT NULL,
    customer_id            VARCHAR(80)  NOT NULL,
    idempotency_key        VARCHAR(100) NOT NULL,
    transfer_id            VARCHAR(36)  NOT NULL,
    request_hash           VARCHAR(64)  NOT NULL,
    beneficiary_first_name VARCHAR(60)  NOT NULL,
    beneficiary_last_name  VARCHAR(60)  NOT NULL,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_transfer_idempotency PRIMARY KEY (id),
    CONSTRAINT uk_transfer_idempotency_customer_key UNIQUE (customer_id, idempotency_key)
);

CREATE INDEX idx_transfer_idempotency_transfer ON transfer_idempotency (transfer_id);

-- Axon JDBC tracking-token store.
CREATE TABLE token_entry (
    processor_name VARCHAR(255) NOT NULL,
    segment        INTEGER      NOT NULL,
    token          BYTEA,
    token_type     VARCHAR(255),
    timestamp      VARCHAR(255) NOT NULL,
    owner          VARCHAR(255),
    CONSTRAINT pk_transfer_token_entry PRIMARY KEY (processor_name, segment)
);
