CREATE TABLE seat_holds (
    id         BIGSERIAL PRIMARY KEY,
    seat_id    BIGINT      NOT NULL REFERENCES seats (id),
    user_id    BIGINT      NOT NULL REFERENCES users (id),
    expires_at TIMESTAMPTZ NOT NULL,
    status     VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'EXPIRED', 'CONVERTED', 'RELEASED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Last line of defence against double-holding: at most ONE active hold per seat,
-- enforced by the database no matter what the application code does.
CREATE UNIQUE INDEX uq_active_hold_per_seat ON seat_holds (seat_id) WHERE status = 'ACTIVE';

-- Lets the expiry sweeper find stale holds quickly.
CREATE INDEX idx_active_holds_expiry ON seat_holds (expires_at) WHERE status = 'ACTIVE';
