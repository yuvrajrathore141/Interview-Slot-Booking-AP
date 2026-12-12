CREATE TABLE IF NOT EXISTS slot (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at   TIMESTAMPTZ NOT NULL,
  CHECK (ends_at > starts_at)
);

CREATE TABLE IF NOT EXISTS booking (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  slot_id         BIGINT NOT NULL REFERENCES slot(id),
  candidate_email VARCHAR(254) NOT NULL,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_booking_slot UNIQUE (slot_id)
);
