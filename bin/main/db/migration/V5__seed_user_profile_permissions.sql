INSERT INTO permissions (code, name, description, active) VALUES
    ('USER_PROFILE_VIEW', 'View User Profile', 'View own user profile', TRUE),
    ('USER_PROFILE_CREATE', 'Create User Profile', 'Create own user profile', TRUE),
    ('USER_PROFILE_UPDATE', 'Update User Profile', 'Update own user profile', TRUE),
    ('USER_PROFILE_ADMIN_VIEW', 'Admin View User Profiles', 'View any user profile', TRUE),
    ('USER_PROFILE_ADMIN_UPDATE', 'Admin Update User Profiles', 'Update any user profile', TRUE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'USER_PROFILE_VIEW',
    'USER_PROFILE_CREATE',
    'USER_PROFILE_UPDATE'
)
WHERE r.code = 'USER'
  AND NOT EXISTS (
    SELECT 1
    FROM role_permissions rp
    WHERE rp.role_id = r.id
      AND rp.permission_id = p.id
);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'USER_PROFILE_VIEW',
    'USER_PROFILE_CREATE',
    'USER_PROFILE_UPDATE',
    'USER_PROFILE_ADMIN_VIEW',
    'USER_PROFILE_ADMIN_UPDATE'
)
WHERE r.code IN ('SUPER_ADMIN', 'ADMIN')
  AND NOT EXISTS (
    SELECT 1
    FROM role_permissions rp
    WHERE rp.role_id = r.id
      AND rp.permission_id = p.id
);
