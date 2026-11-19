-- Test accounts (reference data comes from the V2 migration). Passwords: Student@123 / Admin@123.
INSERT INTO users (id, roll_number, full_name, email, password_hash, phone, department_id, year_of_study, hostel_id, role, status,
                   verification_status, demo) VALUES
 (1, NULL,       'Admin Office', 'admin@thapar.test',  '$2a$10$WPyT.w.mudBpk3WTe3Ex0uF2zuOzxSUKS.hquBCf2IxeMRVlAuaoi', '+91 90000 00001', 11, NULL, NULL, 'ADMIN',   'ACTIVE',    'VERIFIED', TRUE),
 (2, 'TEST0002', 'Aarav Mehta',  'aarav@thapar.test',  '$2a$10$fpJj4rR4GblfVeis3ISJm.BRSjTzAxWCqrclJ.u5sbOf8nHMQxkAe', '+91 90000 00002', 1, 3, 1, 'STUDENT', 'ACTIVE',    'VERIFIED', TRUE),
 (3, 'TEST0003', 'Bela Kapoor',  'bela@thapar.test',   '$2a$10$fpJj4rR4GblfVeis3ISJm.BRSjTzAxWCqrclJ.u5sbOf8nHMQxkAe', '+91 90000 00003', 1, 2, 1, 'STUDENT', 'ACTIVE',    'VERIFIED', TRUE),
 (4, 'TEST0004', 'Chirag Rao',   'chirag@thapar.test', '$2a$10$fpJj4rR4GblfVeis3ISJm.BRSjTzAxWCqrclJ.u5sbOf8nHMQxkAe', '+91 90000 00004', 2, 4, 1, 'STUDENT', 'ACTIVE',    'VERIFIED', TRUE),
 (5, 'TEST0005', 'Dev Joshi',    'dev@thapar.test',    '$2a$10$fpJj4rR4GblfVeis3ISJm.BRSjTzAxWCqrclJ.u5sbOf8nHMQxkAe', '+91 90000 00005', 2, 1, 1, 'STUDENT', 'ACTIVE',    'PENDING',  TRUE),
 (6, 'TEST0006', 'Esha Nair',    'esha@thapar.test',   '$2a$10$fpJj4rR4GblfVeis3ISJm.BRSjTzAxWCqrclJ.u5sbOf8nHMQxkAe', '+91 90000 00002', 1, 2, 1, 'STUDENT', 'ACTIVE',    'VERIFIED', TRUE),
 (7, 'TEST0007', 'Farhan Ali',   'farhan@thapar.test', '$2a$10$fpJj4rR4GblfVeis3ISJm.BRSjTzAxWCqrclJ.u5sbOf8nHMQxkAe', '+91 90000 00007', 2, 3, 1, 'STUDENT', 'SUSPENDED', 'VERIFIED', TRUE);

INSERT INTO student_verifications (user_id, method, verified_at, notes) VALUES
 (2, 'ADMIN_MANUAL', LOCALTIMESTAMP, 'fixture'),
 (3, 'ADMIN_MANUAL', LOCALTIMESTAMP, 'fixture'),
 (4, 'ADMIN_MANUAL', LOCALTIMESTAMP, 'fixture'),
 (5, NULL,           NULL,           NULL),
 (6, 'ADMIN_MANUAL', LOCALTIMESTAMP, 'fixture'),
 (7, 'ADMIN_MANUAL', LOCALTIMESTAMP, 'fixture');

SELECT setval(pg_get_serial_sequence('users', 'id'), 100);
