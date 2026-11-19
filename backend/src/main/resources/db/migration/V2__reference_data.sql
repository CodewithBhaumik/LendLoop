-- Reference data used by every installation: departments, campus places and categories.
-- Campus places are generic examples; edit them to match your campus.

INSERT INTO departments (id, code, name, academic) VALUES
 (1,  'CSE',  'Computer Science and Engineering', TRUE),
 (2,  'ECE',  'Electronics and Communication Engineering', TRUE),
 (3,  'EIE',  'Electrical and Instrumentation Engineering', TRUE),
 (4,  'ME',   'Mechanical Engineering', TRUE),
 (5,  'CE',   'Civil Engineering', TRUE),
 (6,  'CHE',  'Chemical Engineering', TRUE),
 (7,  'BT',   'Biotechnology', TRUE),
 (8,  'MATH', 'Mathematics', TRUE),
 (9,  'PHY',  'Physics and Materials Science', TRUE),
 (10, 'MBA',  'Management Studies', TRUE),
 (11, 'SA',   'Student Affairs Office', FALSE);

INSERT INTO campus_locations (id, name, zone, sort_order) VALUES
 (1,  'Hostel A', 'HOSTEL', 1),
 (2,  'Hostel B', 'HOSTEL', 2),
 (3,  'Hostel C', 'HOSTEL', 3),
 (4,  'Hostel D', 'HOSTEL', 4),
 (5,  'Hostel E', 'HOSTEL', 5),
 (6,  'Hostel H', 'HOSTEL', 6),
 (7,  'Hostel J', 'HOSTEL', 7),
 (8,  'Hostel K', 'HOSTEL', 8),
 (9,  'Central Library', 'ACADEMIC', 9),
 (10, 'Main Academic Block', 'ACADEMIC', 10),
 (11, 'Computer Centre', 'ACADEMIC', 11),
 (12, 'Mechanical Workshop', 'ACADEMIC', 12),
 (13, 'Main Cafeteria', 'COMMON', 13),
 (14, 'Sports Complex', 'COMMON', 14),
 (15, 'Student Activity Centre', 'COMMON', 15),
 (16, 'Main Gate', 'COMMON', 16);

INSERT INTO categories (id, name, description, icon_key, color_hex, sort_order) VALUES
 (1,  'Electronics',        'Laptops, calculators, audio, cameras and gadgets',      'laptop',        '#6366F1', 1),
 (2,  'Books & Notes',      'Textbooks, reference books, notes and exam prep',       'book-open',     '#0EA5E9', 2),
 (3,  'Lab & Engineering',  'Lab coats, instruments, kits and drawing tools',        'flask-conical', '#14B8A6', 3),
 (4,  'Sports & Fitness',   'Sports gear, fitness equipment and games',              'volleyball',    '#F59E0B', 4),
 (5,  'Tools & DIY',        'Hand tools, power tools and repair kits',               'wrench',        '#F97316', 5),
 (6,  'Hostel Essentials',  'Mattresses, fans, lamps, kettles and room gear',        'bed-double',    '#EC4899', 6),
 (7,  'Cycles & Travel',    'Cycles, bags, tents and trip gear',                     'bike',          '#10B981', 7),
 (8,  'Music & Hobbies',    'Instruments, camera gear, board games and hobby kits',  'guitar',        '#8B5CF6', 8),
 (9,  'Clothing & Formals', 'Blazers, formal shoes and fest outfits',                'shirt',         '#EF4444', 9),
 (10, 'Art & Stationery',   'Paints, sketching kits and craft supplies',             'palette',       '#D946EF', 10);

SELECT setval(pg_get_serial_sequence('departments', 'id'), (SELECT MAX(id) FROM departments));
SELECT setval(pg_get_serial_sequence('campus_locations', 'id'), (SELECT MAX(id) FROM campus_locations));
SELECT setval(pg_get_serial_sequence('categories', 'id'), (SELECT MAX(id) FROM categories));
