CREATE TABLE bookings (
    id UUID PRIMARY KEY,
    student_id UUID NOT NULL REFERENCES users(id),
    tutor_id UUID NOT NULL REFERENCES users(id),
    subject_id UUID NOT NULL REFERENCES subjects(id),
    student_name VARCHAR(120) NOT NULL,
    tutor_name VARCHAR(120) NOT NULL,
    subject_name VARCHAR(100) NOT NULL,
    timezone VARCHAR(60) NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    occupied_until TIMESTAMPTZ NOT NULL,
    duration_minutes INTEGER NOT NULL CHECK (duration_minutes BETWEEN 15 AND 120),
    price_paise INTEGER NOT NULL CHECK (price_paise > 0),
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING_PAYMENT','CONFIRMED','CANCELLED','EXPIRED','COMPLETED')),
    idempotency_key UUID NOT NULL,
    confirmed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    cancelled_by UUID REFERENCES users(id),
    completed_at TIMESTAMPTZ,
    CHECK (student_id <> tutor_id),
    CHECK (ends_at = starts_at + duration_minutes * INTERVAL '1 minute'),
    CHECK (occupied_until BETWEEN ends_at AND ends_at + INTERVAL '60 minutes'),
    CHECK (created_at < expires_at AND expires_at <= starts_at),
    CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL AND cancelled_by IS NOT NULL)),
    CHECK (cancelled_by IS NULL OR cancelled_by IN (student_id, tutor_id)),
    CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL)),
    CHECK (status NOT IN ('CONFIRMED','COMPLETED') OR confirmed_at IS NOT NULL),
    UNIQUE (student_id, idempotency_key),
    EXCLUDE USING gist (tutor_id WITH =, tstzrange(starts_at, occupied_until) WITH &&)
        WHERE (status IN ('PENDING_PAYMENT','CONFIRMED')),
    EXCLUDE USING gist (student_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
        WHERE (status IN ('PENDING_PAYMENT','CONFIRMED'))
);

CREATE INDEX idx_booking_expiry ON bookings (expires_at, id) WHERE status = 'PENDING_PAYMENT';
CREATE INDEX idx_student_bookings ON bookings (student_id, starts_at DESC, id DESC);
CREATE INDEX idx_tutor_bookings ON bookings (tutor_id, starts_at DESC, id DESC);
