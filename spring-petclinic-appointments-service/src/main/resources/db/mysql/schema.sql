CREATE DATABASE IF NOT EXISTS petclinic;

USE petclinic;

CREATE TABLE IF NOT EXISTS appointments (
  id               INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  vet_id           INT(4) UNSIGNED NOT NULL,
  owner_id         INT(4) UNSIGNED NOT NULL,
  pet_id           INT(4) UNSIGNED NOT NULL,
  vet_name         VARCHAR(255),
  pet_name         VARCHAR(255),
  pet_type         VARCHAR(255),
  owner_name       VARCHAR(255),
  appointment_date DATE NOT NULL,
  appointment_time VARCHAR(5) NOT NULL,
  description      VARCHAR(500),
  status           VARCHAR(20) NOT NULL,
  created_at       TIMESTAMP NOT NULL,
  INDEX appointments_vet_date (vet_id, appointment_date)
) engine=InnoDB;

SET @vet_name_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'appointments' AND COLUMN_NAME = 'vet_name'
);
SET @add_vet_name = IF(@vet_name_exists = 0,
  'ALTER TABLE appointments ADD COLUMN vet_name VARCHAR(255)', 'SELECT 1');
PREPARE add_vet_name FROM @add_vet_name;
EXECUTE add_vet_name;
DEALLOCATE PREPARE add_vet_name;

SET @pet_name_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'appointments' AND COLUMN_NAME = 'pet_name'
);
SET @add_pet_name = IF(@pet_name_exists = 0,
  'ALTER TABLE appointments ADD COLUMN pet_name VARCHAR(255)', 'SELECT 1');
PREPARE add_pet_name FROM @add_pet_name;
EXECUTE add_pet_name;
DEALLOCATE PREPARE add_pet_name;

SET @pet_type_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'appointments' AND COLUMN_NAME = 'pet_type'
);
SET @add_pet_type = IF(@pet_type_exists = 0,
  'ALTER TABLE appointments ADD COLUMN pet_type VARCHAR(255)', 'SELECT 1');
PREPARE add_pet_type FROM @add_pet_type;
EXECUTE add_pet_type;
DEALLOCATE PREPARE add_pet_type;

SET @owner_name_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'appointments' AND COLUMN_NAME = 'owner_name'
);
SET @add_owner_name = IF(@owner_name_exists = 0,
  'ALTER TABLE appointments ADD COLUMN owner_name VARCHAR(255)', 'SELECT 1');
PREPARE add_owner_name FROM @add_owner_name;
EXECUTE add_owner_name;
DEALLOCATE PREPARE add_owner_name;

CREATE TABLE IF NOT EXISTS appointments_outbox (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  event_id       VARCHAR(36) NOT NULL UNIQUE,
  topic          VARCHAR(100) NOT NULL,
  aggregate_type VARCHAR(100) NOT NULL,
  aggregate_id   VARCHAR(100) NOT NULL,
  event_type     VARCHAR(100) NOT NULL,
  payload        LONGTEXT NOT NULL,
  created_at     TIMESTAMP(6) NOT NULL,
  published_at   TIMESTAMP(6) NULL,
  INDEX appointments_outbox_pending (published_at)
) engine=InnoDB;
