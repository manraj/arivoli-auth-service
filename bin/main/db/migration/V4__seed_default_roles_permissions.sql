INSERT INTO roles (code, name, description, active) VALUES
    ('SUPER_ADMIN', 'Super Administrator', 'Full platform access', TRUE),
    ('ADMIN', 'Administrator', 'Administrative access', TRUE),
    ('USER', 'User', 'Standard user access', TRUE);

INSERT INTO permissions (code, name, description, active) VALUES
    ('USER_VIEW', 'View Users', 'View user records', TRUE),
    ('USER_CREATE', 'Create Users', 'Create user records', TRUE),
    ('USER_UPDATE', 'Update Users', 'Update user records', TRUE),
    ('USER_DELETE', 'Delete Users', 'Delete user records', TRUE),
    ('ROLE_VIEW', 'View Roles', 'View role records', TRUE),
    ('ROLE_ASSIGN', 'Assign Roles', 'Assign roles to users', TRUE),
    ('AUTH_MANAGE', 'Manage Authentication', 'Manage authentication settings', TRUE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
CROSS JOIN permissions p
WHERE r.code = 'SUPER_ADMIN';

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code = 'USER_VIEW'
WHERE r.code = 'USER';
