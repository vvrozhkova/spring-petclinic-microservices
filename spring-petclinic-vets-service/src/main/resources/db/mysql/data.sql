INSERT INTO vets (id, first_name, last_name, username, password_hash) VALUES (1, 'James', 'Carter', 'jamescarter', 'pbkdf2$120000$fHvrVmAp/jxfwTZDewHH0w$brIO/Bdw/CF9wezZrQfJ5824uTF/VteTQufedxKW8IY') ON DUPLICATE KEY UPDATE username = VALUES(username), password_hash = VALUES(password_hash);
INSERT INTO vets (id, first_name, last_name, username, password_hash) VALUES (2, 'Helen', 'Leary', 'helenleary', 'pbkdf2$120000$mGZTr5CgUPu+kBZfSND7cw$XSoIt80VoBDqMfGT/UA4m6F1MQVyS9APddSDUMYKZuQ') ON DUPLICATE KEY UPDATE username = VALUES(username), password_hash = VALUES(password_hash);
INSERT INTO vets (id, first_name, last_name, username, password_hash) VALUES (3, 'Linda', 'Douglas', 'lindadouglas', 'pbkdf2$120000$hFD0tPZWYS77HXwwjJ5a2A$ToFg3TrLEvyu8ETMZCD599mDu1l+IScpV2o4WJLSA0Y') ON DUPLICATE KEY UPDATE username = VALUES(username), password_hash = VALUES(password_hash);
INSERT INTO vets (id, first_name, last_name, username, password_hash) VALUES (4, 'Rafael', 'Ortega', 'rafaelortega', 'pbkdf2$120000$OmpF7QWRSbUF/R+FoL1RrA$cpkMd7HmNwl8Ri2T+lzjofcDp+6qg7t/fSDcP9t0bCU') ON DUPLICATE KEY UPDATE username = VALUES(username), password_hash = VALUES(password_hash);
INSERT INTO vets (id, first_name, last_name, username, password_hash) VALUES (5, 'Henry', 'Stevens', 'henrystevens', 'pbkdf2$120000$aPrIrRJnANxCLK8ke7DimQ$ECWBALxwrLRCoJQzz7/IVfDxJq+542sA3JFd9qJKTS8') ON DUPLICATE KEY UPDATE username = VALUES(username), password_hash = VALUES(password_hash);
INSERT INTO vets (id, first_name, last_name, username, password_hash) VALUES (6, 'Sharon', 'Jenkins', 'sharonjenkins', 'pbkdf2$120000$QDPK2ONXXUWbtmnj0A1xNg$pPf5quCvQXADggGWqo98FqXKUh/PFBGMxZJ7gd6UBPY') ON DUPLICATE KEY UPDATE username = VALUES(username), password_hash = VALUES(password_hash);

INSERT INTO admin_accounts (username, password_hash, first_name, last_name) VALUES ('admin', 'pbkdf2$120000$0Qe59sd2yoUr+WxH3KPk4A$jXY8yqww/wmWeQjuKt4Q2yrlTwH4FxKr++Oj4xDjEI4', 'Practice', 'Administrator') ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), first_name = VALUES(first_name), last_name = VALUES(last_name);

INSERT IGNORE INTO specialties (id, name) VALUES (1, 'radiology');
INSERT IGNORE INTO specialties (id, name) VALUES (2, 'surgery');
INSERT IGNORE INTO specialties (id, name) VALUES (3, 'dentistry');

INSERT IGNORE INTO vet_specialties (vet_id, specialty_id) VALUES (2, 1);
INSERT IGNORE INTO vet_specialties (vet_id, specialty_id) VALUES (3, 2);
INSERT IGNORE INTO vet_specialties (vet_id, specialty_id) VALUES (3, 3);
INSERT IGNORE INTO vet_specialties (vet_id, specialty_id) VALUES (4, 2);
INSERT IGNORE INTO vet_specialties (vet_id, specialty_id) VALUES (5, 1);
