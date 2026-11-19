-- =====================================================================
--  Optional: a dedicated, least-privilege MySQL account for LendLoop.
--  Run once as root (e.g. in MySQL Workbench), then put the same user
--  name and password in config/db.properties.
--  Using this account instead of root means the app can only touch the
--  lendloop databases, never the rest of your MySQL server.
-- =====================================================================
CREATE USER IF NOT EXISTS 'lendloop_app'@'localhost' IDENTIFIED BY 'choose-a-strong-password';
GRANT ALL PRIVILEGES ON lendloop.*      TO 'lendloop_app'@'localhost';
GRANT ALL PRIVILEGES ON lendloop_test.* TO 'lendloop_app'@'localhost';  -- used by the automated tests
FLUSH PRIVILEGES;
