INSERT INTO permissions (code, name, description, active) VALUES
    ('ECOMMERCE_PRODUCT_ADMIN_VIEW', 'View Ecommerce Products (Admin)', 'View admin product catalog', TRUE),
    ('ECOMMERCE_PRODUCT_ADMIN_CREATE', 'Create Ecommerce Products (Admin)', 'Create products in admin catalog', TRUE),
    ('ECOMMERCE_PRODUCT_ADMIN_UPDATE', 'Update Ecommerce Products (Admin)', 'Update products in admin catalog', TRUE);

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.code IN (
    'ECOMMERCE_PRODUCT_ADMIN_VIEW',
    'ECOMMERCE_PRODUCT_ADMIN_CREATE',
    'ECOMMERCE_PRODUCT_ADMIN_UPDATE'
)
WHERE r.code IN ('SUPER_ADMIN', 'ADMIN')
  AND NOT EXISTS (
    SELECT 1
    FROM role_permissions rp
    WHERE rp.role_id = r.id
      AND rp.permission_id = p.id
);
