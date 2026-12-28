DROP TABLE vet_specialties IF EXISTS;
DROP TABLE vets IF EXISTS;
DROP TABLE admin_accounts IF EXISTS;
DROP TABLE specialties IF EXISTS;

CREATE TABLE vets (
  id            INTEGER IDENTITY PRIMARY KEY,
  first_name    VARCHAR(30),
  last_name     VARCHAR(30),
  username      VARCHAR(80),
  password_hash VARCHAR(255)
);
CREATE INDEX vets_last_name ON vets (last_name);
CREATE UNIQUE INDEX vets_username_uq ON vets (username);

CREATE TABLE admin_accounts (
  id            INTEGER IDENTITY PRIMARY KEY,
  username      VARCHAR(80) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  first_name    VARCHAR(80),
  last_name     VARCHAR(80)
);

CREATE TABLE specialties (
  id   INTEGER IDENTITY PRIMARY KEY,
  name VARCHAR(80)
);
CREATE INDEX specialties_name ON specialties (name);

CREATE TABLE vet_specialties (
  vet_id       INTEGER NOT NULL,
  specialty_id INTEGER NOT NULL
);
ALTER TABLE vet_specialties ADD CONSTRAINT fk_vet_specialties_vets FOREIGN KEY (vet_id) REFERENCES vets (id);
ALTER TABLE vet_specialties ADD CONSTRAINT fk_vet_specialties_specialties FOREIGN KEY (specialty_id) REFERENCES specialties (id);
