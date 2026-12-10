-- Digital Wallet Demo - Relational Database Schema
-- Compatible with PostgreSQL 16+ and H2 (MODE=PostgreSQL)

CREATE TABLE IF NOT EXISTS users (
    id              BIGSERIAL PRIMARY KEY,
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(160) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS wallets (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    wallet_number   VARCHAR(32) NOT NULL UNIQUE,
    balance         NUMERIC(19, 2) NOT NULL DEFAULT 0.00 CHECK (balance >= 0),
    currency        VARCHAR(3) NOT NULL DEFAULT 'INR',
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version         BIGINT NOT NULL DEFAULT 0,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS beneficiaries (
    id              BIGSERIAL PRIMARY KEY,
    owner_user_id   BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    wallet_id       BIGINT NOT NULL REFERENCES wallets(id) ON DELETE CASCADE,
    display_name    VARCHAR(120) NOT NULL,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_beneficiary_owner_wallet UNIQUE (owner_user_id, wallet_id)
);

CREATE TABLE IF NOT EXISTS transactions (
    id                      BIGSERIAL PRIMARY KEY,
    reference_id            VARCHAR(64) NOT NULL UNIQUE,
    wallet_id               BIGINT NOT NULL REFERENCES wallets(id) ON DELETE CASCADE,
    counterparty_wallet_id  BIGINT REFERENCES wallets(id),
    type                    VARCHAR(24) NOT NULL, -- TOP_UP, WITHDRAWAL, TRANSFER_OUT, TRANSFER_IN
    amount                  NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    balance_after           NUMERIC(19, 2) NOT NULL,
    status                  VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',
    description             VARCHAR(255),
    created_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_wallets_user_id ON wallets(user_id);
CREATE INDEX IF NOT EXISTS idx_wallets_number ON wallets(wallet_number);
CREATE INDEX IF NOT EXISTS idx_tx_wallet_created ON transactions(wallet_id, created_at DESC);

CREATE TABLE IF NOT EXISTS trip_plans (
    id              BIGSERIAL PRIMARY KEY,
    trip_name       VARCHAR(120) NOT NULL,
    origin_city     VARCHAR(120) NOT NULL,
    start_date      DATE NOT NULL,
    trip_days       INTEGER NOT NULL CHECK (trip_days > 0),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trip_participants (
    trip_id             BIGINT NOT NULL REFERENCES trip_plans(id) ON DELETE CASCADE,
    participant_order   INTEGER NOT NULL,
    participant_name    VARCHAR(80) NOT NULL,
    PRIMARY KEY (trip_id, participant_order)
);

CREATE TABLE IF NOT EXISTS trip_expenses (
    id              BIGSERIAL PRIMARY KEY,
    trip_id         BIGINT NOT NULL REFERENCES trip_plans(id) ON DELETE CASCADE,
    category        VARCHAR(24) NOT NULL,
    description     VARCHAR(160) NOT NULL,
    paid_by          VARCHAR(80) NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_trip_expenses_trip_created
    ON trip_expenses(trip_id, created_at DESC);
