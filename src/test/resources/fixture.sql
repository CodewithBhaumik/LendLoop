-- Minimal fixture for the automated tests (loaded after database/schema.sql).
-- {{ADMIN_HASH}} and {{STUDENT_HASH}} are replaced by the test with PBKDF2 hashes.

INSERT INTO departments (department_id, code, name, is_academic) VALUES
 (1, 'CSE', 'Computer Science and Engineering', TRUE),
 (2, 'ECE', 'Electronics and Communication Engineering', TRUE),
 (3, 'SA',  'Student Affairs Office', FALSE);

INSERT INTO campus_locations (location_id, name, zone, sort_order) VALUES
 (1, 'Hostel A', 'HOSTEL', 1),
 (2, 'Central Library', 'ACADEMIC', 2),
 (3, 'Main Cafeteria', 'COMMON', 3);

INSERT INTO categories (category_id, name, description, icon_key, color_hex, sort_order) VALUES
 (1, 'Electronics', 'Gadgets', 'laptop', '#6366F1', 1),
 (2, 'Books', 'Textbooks', 'book-open', '#0EA5E9', 2),
 (3, 'Sports', 'Gear', 'dumbbell', '#22C55E', 3);

INSERT INTO users (user_id, roll_number, full_name, email, password_hash, phone, department_id, year_of_study,
                   hostel_location_id, role, status, email_verified, is_demo) VALUES
 (1, NULL,       'Admin Office',  'admin@thapar.test',  '{{ADMIN_HASH}}',   '+91 90000 00001', 3, NULL, NULL, 'ADMIN',   'ACTIVE',    TRUE,  TRUE),
 (2, 'TEST0002', 'Aarav Mehta',   'aarav@thapar.test',  '{{STUDENT_HASH}}', '+91 90000 00002', 1, 3, 1, 'STUDENT', 'ACTIVE',    TRUE,  TRUE),
 (3, 'TEST0003', 'Bela Kapoor',   'bela@thapar.test',   '{{STUDENT_HASH}}', '+91 90000 00003', 1, 2, 1, 'STUDENT', 'ACTIVE',    TRUE,  TRUE),
 (4, 'TEST0004', 'Chirag Rao',    'chirag@thapar.test', '{{STUDENT_HASH}}', '+91 90000 00004', 2, 4, 1, 'STUDENT', 'ACTIVE',    TRUE,  TRUE),
 (5, 'TEST0005', 'Dev Joshi',     'dev@thapar.test',    '{{STUDENT_HASH}}', '+91 90000 00005', 2, 1, 1, 'STUDENT', 'ACTIVE',    FALSE, TRUE),
 (6, 'TEST0006', 'Esha Nair',     'esha@thapar.test',   '{{STUDENT_HASH}}', '+91 90000 00002', 1, 2, 1, 'STUDENT', 'ACTIVE',    TRUE,  TRUE),
 (7, 'TEST0007', 'Farhan Ali',    'farhan@thapar.test', '{{STUDENT_HASH}}', '+91 90000 00007', 2, 3, 1, 'STUDENT', 'SUSPENDED', TRUE,  TRUE);

INSERT INTO student_verification (user_id, status, method, verified_at, notes) VALUES
 (2, 'VERIFIED', 'ADMIN_MANUAL', NOW(), 'fixture'),
 (3, 'VERIFIED', 'ADMIN_MANUAL', NOW(), 'fixture'),
 (4, 'VERIFIED', 'ADMIN_MANUAL', NOW(), 'fixture'),
 (5, 'PENDING',  NULL,           NULL,  NULL),
 (6, 'VERIFIED', 'ADMIN_MANUAL', NOW(), 'fixture'),
 (7, 'VERIFIED', 'ADMIN_MANUAL', NOW(), 'fixture');
