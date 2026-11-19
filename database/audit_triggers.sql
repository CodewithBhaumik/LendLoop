-- =====================================================================
--  Optional: make the admin audit log append-only at database level.
--  Run as root after importing lendloop.sql:
--      mysql -u root -p lendloop < database/audit_triggers.sql
--  (Creating triggers needs the SUPER privilege when binary logging is on,
--   which is why this is not part of the main script.)
-- =====================================================================
USE lendloop;

DROP TRIGGER IF EXISTS trg_admin_actions_no_update;
DROP TRIGGER IF EXISTS trg_admin_actions_no_delete;

CREATE TRIGGER trg_admin_actions_no_update BEFORE UPDATE ON admin_actions
    FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'admin_actions is an append-only audit log';

CREATE TRIGGER trg_admin_actions_no_delete BEFORE DELETE ON admin_actions
    FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'admin_actions is an append-only audit log';
