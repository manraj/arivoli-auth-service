ALTER TABLE auth_users ADD COLUMN password_change_required BOOLEAN NOT NULL DEFAULT FALSE;

-- Scoped admins activate and deactivate the users they manage.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code = 'USER_UPDATE'
WHERE r.code IN ('TENANT_ADMIN', 'ORG_ADMIN', 'ORG_UNIT_ADMIN')
  AND NOT EXISTS (
      SELECT 1 FROM role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
