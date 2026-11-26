CREATE TABLE events (
    id           BIGSERIAL PRIMARY KEY,
    organizer_id BIGINT       NOT NULL REFERENCES users (id),
    name         VARCHAR(200) NOT NULL,
    venue        VARCHAR(200) NOT NULL,
    starts_at    TIMESTAMPTZ  NOT NULL,
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'CANCELLED')),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_events_starts_at ON events (starts_at);
CREATE INDEX idx_events_organizer ON events (organizer_id);

CREATE TABLE seats (
    id       BIGSERIAL PRIMARY KEY,
    event_id BIGINT         NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    label    VARCHAR(50)    NOT NULL,
    price    NUMERIC(10, 2) NOT NULL CHECK (price > 0),
    status   VARCHAR(20)    NOT NULL DEFAULT 'AVAILABLE' CHECK (status IN ('AVAILABLE', 'HELD', 'BOOKED')),
    version  BIGINT         NOT NULL DEFAULT 0,
    -- A seat label is unique within one event.
    CONSTRAINT uq_seats_event_label UNIQUE (event_id, label)
);

CREATE INDEX idx_seats_event_status ON seats (event_id, status);
