CREATE TABLE beneficiary_view (
    id          VARCHAR(36)  NOT NULL,
    customer_id VARCHAR(80)  NOT NULL,
    first_name  VARCHAR(60)  NOT NULL,
    last_name   VARCHAR(60)  NOT NULL,
    rib         VARCHAR(24)  NOT NULL,
    person_type VARCHAR(20)  NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_beneficiary_view PRIMARY KEY (id),
    CONSTRAINT uk_beneficiary_view_customer_rib UNIQUE (customer_id, rib),
    CONSTRAINT ck_beneficiary_view_person_type CHECK (person_type IN ('INDIVIDUAL', 'CORPORATE')),
    CONSTRAINT ck_beneficiary_view_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_beneficiary_view_customer_created
    ON beneficiary_view (customer_id, created_at);

CREATE TABLE beneficiary_creation (
    beneficiary_id VARCHAR(36) NOT NULL,
    customer_id    VARCHAR(80) NOT NULL,
    rib            VARCHAR(24) NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_beneficiary_creation PRIMARY KEY (beneficiary_id),
    CONSTRAINT uk_beneficiary_creation_customer_rib UNIQUE (customer_id, rib)
);

-- Axon JDBC tracking-token store (schema consumed by org.axonframework...JdbcTokenStore).
CREATE TABLE token_entry (
    processor_name VARCHAR(255) NOT NULL,
    segment        INTEGER      NOT NULL,
    token          BYTEA,
    token_type     VARCHAR(255),
    timestamp      VARCHAR(255) NOT NULL,
    owner          VARCHAR(255),
    CONSTRAINT pk_token_entry PRIMARY KEY (processor_name, segment)
);
