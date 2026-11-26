CREATE TABLE bookings (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT         NOT NULL REFERENCES users (id),
    status     VARCHAR(20)    NOT NULL CHECK (status IN ('CONFIRMED', 'CANCELLED')),
    total      NUMERIC(10, 2) NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_bookings_user ON bookings (user_id, created_at DESC);

CREATE TABLE booking_seats (
    booking_id BIGINT NOT NULL REFERENCES bookings (id) ON DELETE CASCADE,
    -- UNIQUE: a seat can belong to at most one booking, whatever the application does.
    seat_id    BIGINT NOT NULL UNIQUE REFERENCES seats (id),
    PRIMARY KEY (booking_id, seat_id)
);

CREATE TABLE payments (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT         NOT NULL REFERENCES users (id),
    hold_id         BIGINT         NOT NULL REFERENCES seat_holds (id),
    booking_id      BIGINT REFERENCES bookings (id),
    amount          NUMERIC(10, 2) NOT NULL,
    status          VARCHAR(20)    NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED')),
    idempotency_key VARCHAR(100)   NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    -- Idempotency: one payment per (user, key). A retry of the same request hits this and is replayed.
    CONSTRAINT uq_payment_idempotency UNIQUE (user_id, idempotency_key),
    -- A hold can be paid for only once, even with different keys.
    CONSTRAINT uq_payment_hold UNIQUE (hold_id)
);
