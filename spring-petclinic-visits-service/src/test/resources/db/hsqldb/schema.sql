DROP TABLE visits_outbox IF EXISTS;
DROP TABLE visits IF EXISTS;

CREATE TABLE visits (
  id          INTEGER IDENTITY PRIMARY KEY,
  pet_id      INTEGER NOT NULL,
  visit_date  DATE,
  description VARCHAR(8192)
);

CREATE INDEX visits_pet_id ON visits (pet_id);

CREATE TABLE visits_outbox (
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
CREATE INDEX visits_outbox_pending ON visits_outbox (published_at);
