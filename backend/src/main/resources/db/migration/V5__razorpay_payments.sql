CREATE TABLE payment_orders (
    id VARCHAR(80) PRIMARY KEY,
    booking_id UUID NOT NULL UNIQUE REFERENCES bookings(id),
    amount_paise INTEGER NOT NULL CHECK (amount_paise > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE payment_attempts (
    id VARCHAR(80) PRIMARY KEY,
    order_id VARCHAR(80) NOT NULL REFERENCES payment_orders(id),
    amount_paise INTEGER NOT NULL CHECK (amount_paise > 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('AUTHORIZED','FAILED','CAPTURED')),
    applied BOOLEAN NOT NULL DEFAULT false CHECK (NOT applied OR status = 'CAPTURED'),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_attempts_order ON payment_attempts(order_id);
CREATE UNIQUE INDEX uq_applied_payment ON payment_attempts(order_id) WHERE applied;
CREATE TABLE payment_webhook_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(80) NOT NULL,
    body_digest CHAR(64) NOT NULL UNIQUE,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE payment_refunds (
    id UUID PRIMARY KEY,
    payment_id VARCHAR(80) NOT NULL REFERENCES payment_attempts(id),
    provider_id VARCHAR(80) UNIQUE,
    amount_paise INTEGER NOT NULL CHECK (amount_paise > 0),
    reason VARCHAR(300) NOT NULL,
    requested_by UUID REFERENCES users(id),
    approved_by UUID REFERENCES users(id),
    status VARCHAR(20) NOT NULL CHECK (status IN ('REQUESTED','QUEUED','PENDING','PROCESSED','FAILED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refund_payment ON payment_refunds(payment_id);
CREATE UNIQUE INDEX uq_open_refund_review ON payment_refunds(payment_id) WHERE status = 'REQUESTED';
CREATE INDEX idx_refund_queue ON payment_refunds(next_attempt_at) WHERE status = 'QUEUED';
