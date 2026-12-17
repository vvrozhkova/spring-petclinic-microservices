DROP TABLE appointments_outbox IF EXISTS;
DROP TABLE appointments IF EXISTS;

CREATE TABLE appointments (
  id               INTEGER IDENTITY PRIMARY KEY,
  vet_id           INTEGER NOT NULL,
  owner_id         INTEGER NOT NULL,
  pet_id           INTEGER NOT NULL,
  vet_name         VARCHAR(255),
  pet_name         VARCHAR(255),
  pet_type         VARCHAR(255),
  owner_name       VARCHAR(255),
  appointment_date DATE NOT NULL,
  appointment_time VARCHAR(5) NOT NULL,
  description      VARCHAR(500),
  status           VARCHAR(20) NOT NULL,
  created_at       TIMESTAMP NOT NULL
);

CREATE INDEX appointments_vet_date ON appointments (vet_id, appointment_date);

CREATE TABLE appointments_outbox (
  id             BIGINT IDENTITY PRIMARY KEY,
  event_id       VARCHAR(36) NOT NULL UNIQUE,
  topic          VARCHAR(100) NOT NULL,
  aggregate_type VARCHAR(100) NOT NULL,
  aggregate_id   VARCHAR(100) NOT NULL,
  event_type     VARCHAR(100) NOT NULL,
  payload        LONGVARCHAR NOT NULL,
  created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
  published_at   TIMESTAMP WITH TIME ZONE
);

CREATE INDEX appointments_outbox_pending ON appointments_outbox (published_at);
