-- Platform roles
INSERT INTO roles (code, name, description, active) VALUES
('SUPER_ADMIN', 'Super Administrator', 'Platform-wide administrator', TRUE),
('TENANT_ADMIN', 'Tenant Administrator', 'Administrator for one tenant', TRUE),
('ORG_ADMIN', 'Organization Administrator', 'Administrator for assigned organization(s)', TRUE),
('ORG_UNIT_ADMIN', 'Organization Unit Administrator', 'Store / organization-unit administrator', TRUE),
('ORG_MANAGER', 'Organization Manager', 'Operational manager for assigned organization(s)', TRUE),
('ECOM_ADMIN', 'Ecommerce Administrator', 'Ecommerce administrator within tenant/organization scope', TRUE),
('ECOM_MANAGER', 'Ecommerce Manager', 'Operational ecommerce manager', TRUE),
('STAFF', 'Staff', 'Basic operational user with explicit permissions', TRUE),
('USER', 'User', 'Default authenticated end-user', TRUE);

-- Core auth / profile permissions
INSERT INTO permissions (code, name, description, active) VALUES
('USER_VIEW', 'View users', 'View auth users', TRUE),
('USER_CREATE', 'Create users', 'Create auth users', TRUE),
('USER_UPDATE', 'Update users', 'Update auth users', TRUE),
('USER_DELETE', 'Delete users', 'Delete auth users', TRUE),
('USER_PASSWORD_RESET', 'Reset user password', 'Admin-triggered password reset for scoped users', TRUE),
('ROLE_VIEW', 'View roles', 'View roles and assignments', TRUE),
('ROLE_ASSIGN', 'Assign roles', 'Assign scoped roles to users', TRUE),
('AUTH_MANAGE', 'Manage auth', 'Manage authentication settings', TRUE),
('USER_PROFILE_VIEW', 'View own profile', 'View own user profile', TRUE),
('USER_PROFILE_CREATE', 'Create own profile', 'Create own user profile', TRUE),
('USER_PROFILE_UPDATE', 'Update own profile', 'Update own user profile', TRUE),
('USER_PROFILE_ADMIN_VIEW', 'Admin view profiles', 'View any user profile', TRUE),
('USER_PROFILE_ADMIN_UPDATE', 'Admin update profiles', 'Update any user profile', TRUE);

-- Organization / tenant permissions
INSERT INTO permissions (code, name, description, active) VALUES
('ORGANIZATION_TENANT_VIEW', 'View tenants', 'View tenants', TRUE),
('ORGANIZATION_TENANT_CREATE', 'Create tenants', 'Create tenants', TRUE),
('ORGANIZATION_TENANT_UPDATE', 'Update tenants', 'Update tenants', TRUE),
('ORGANIZATION_TENANT_STATUS_UPDATE', 'Update tenant status', 'Change tenant status', TRUE),
('ORGANIZATION_VIEW', 'View organizations', 'View organizations', TRUE),
('ORGANIZATION_CREATE', 'Create organizations', 'Create organizations', TRUE),
('ORGANIZATION_UPDATE', 'Update organizations', 'Update organizations', TRUE),
('ORGANIZATION_STATUS_UPDATE', 'Update organization status', 'Change organization status', TRUE),
('ORGANIZATION_UNIT_VIEW', 'View organization units', 'View organization units', TRUE),
('ORGANIZATION_UNIT_CREATE', 'Create organization units', 'Create organization units', TRUE),
('ORGANIZATION_UNIT_UPDATE', 'Update organization units', 'Update organization units', TRUE),
('ORGANIZATION_UNIT_STATUS_UPDATE', 'Update unit status', 'Change organization unit status', TRUE),
('ORGANIZATION_MEMBER_VIEW', 'View members', 'View organization members', TRUE),
('ORGANIZATION_MEMBER_CREATE', 'Create members', 'Create organization members', TRUE),
('ORGANIZATION_MEMBER_UPDATE', 'Update members', 'Update organization members', TRUE),
('ORGANIZATION_MEMBER_STATUS_UPDATE', 'Update member status', 'Change organization member status', TRUE),
('ORGANIZATION_LOCATION_VIEW', 'View locations', 'View locations', TRUE),
('ORGANIZATION_LOCATION_CREATE', 'Create locations', 'Create locations', TRUE),
('ORGANIZATION_LOCATION_UPDATE', 'Update locations', 'Update locations', TRUE),
('ORGANIZATION_LOCATION_STATUS_UPDATE', 'Update location status', 'Change location status', TRUE),
('ORGANIZATION_APPLICATION_VIEW', 'View tenant applications', 'View tenant applications', TRUE),
('ORGANIZATION_APPLICATION_CREATE', 'Create tenant applications', 'Enable tenant applications', TRUE),
('ORGANIZATION_APPLICATION_UPDATE', 'Update tenant applications', 'Update tenant applications', TRUE),
('ORGANIZATION_APPLICATION_MANAGE', 'Manage tenant applications', 'Enable/disable tenant applications', TRUE);

-- Ecommerce permissions
INSERT INTO permissions (code, name, description, active) VALUES
('ECOMMERCE_PRODUCT_ADMIN_VIEW', 'View products', 'View ecommerce products', TRUE),
('ECOMMERCE_PRODUCT_ADMIN_CREATE', 'Create products', 'Create ecommerce products', TRUE),
('ECOMMERCE_PRODUCT_ADMIN_UPDATE', 'Update products', 'Update ecommerce products', TRUE),
('ECOMMERCE_CATEGORY_ADMIN_VIEW', 'View categories', 'View ecommerce categories', TRUE),
('ECOMMERCE_CATEGORY_ADMIN_MANAGE', 'Manage categories', 'Manage ecommerce categories', TRUE),
('ECOMMERCE_STORE_ADMIN_VIEW', 'View online stores', 'View online store profile and settings', TRUE),
('ECOMMERCE_STORE_ADMIN_MANAGE', 'Manage online stores', 'Enable online stores and update store settings', TRUE),
('ECOMMERCE_PRICING_ADMIN_VIEW', 'View store pricing', 'View store assortment and prices', TRUE),
('ECOMMERCE_PRICING_ADMIN_UPDATE', 'Update store pricing', 'Update store assortment and prices', TRUE),
('ECOMMERCE_INVENTORY_ADMIN_VIEW', 'View store inventory', 'View store stock and movements', TRUE),
('ECOMMERCE_INVENTORY_ADMIN_ADJUST', 'Adjust store inventory', 'Record store stock adjustments', TRUE),
('ECOMMERCE_ORDER_ADMIN_VIEW', 'View store orders', 'View store orders', TRUE),
('ECOMMERCE_ORDER_ADMIN_UPDATE', 'Update store orders', 'Update store order status', TRUE),
('ECOMMERCE_ORDER_PLACE', 'Place orders', 'Customer checkout and own orders', TRUE);

-- SUPER_ADMIN gets every permission
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p WHERE r.code = 'SUPER_ADMIN';

-- TENANT_ADMIN
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ORGANIZATION_TENANT_VIEW', 'ORGANIZATION_TENANT_UPDATE', 'ORGANIZATION_TENANT_STATUS_UPDATE',
    'ORGANIZATION_VIEW', 'ORGANIZATION_CREATE', 'ORGANIZATION_UPDATE', 'ORGANIZATION_STATUS_UPDATE',
    'ORGANIZATION_UNIT_VIEW', 'ORGANIZATION_UNIT_CREATE', 'ORGANIZATION_UNIT_UPDATE', 'ORGANIZATION_UNIT_STATUS_UPDATE',
    'ORGANIZATION_MEMBER_VIEW', 'ORGANIZATION_MEMBER_CREATE', 'ORGANIZATION_MEMBER_UPDATE', 'ORGANIZATION_MEMBER_STATUS_UPDATE',
    'ORGANIZATION_LOCATION_VIEW', 'ORGANIZATION_LOCATION_CREATE', 'ORGANIZATION_LOCATION_UPDATE', 'ORGANIZATION_LOCATION_STATUS_UPDATE',
    'ORGANIZATION_APPLICATION_VIEW', 'ORGANIZATION_APPLICATION_CREATE', 'ORGANIZATION_APPLICATION_UPDATE', 'ORGANIZATION_APPLICATION_MANAGE',
    'ECOMMERCE_PRODUCT_ADMIN_VIEW', 'ECOMMERCE_PRODUCT_ADMIN_CREATE', 'ECOMMERCE_PRODUCT_ADMIN_UPDATE',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW', 'ECOMMERCE_CATEGORY_ADMIN_MANAGE',
    'ECOMMERCE_STORE_ADMIN_VIEW', 'ECOMMERCE_STORE_ADMIN_MANAGE',
    'ECOMMERCE_PRICING_ADMIN_VIEW', 'ECOMMERCE_PRICING_ADMIN_UPDATE',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW', 'ECOMMERCE_INVENTORY_ADMIN_ADJUST',
    'ECOMMERCE_ORDER_ADMIN_VIEW', 'ECOMMERCE_ORDER_ADMIN_UPDATE',
    'USER_VIEW', 'USER_CREATE', 'USER_PASSWORD_RESET',
    'ROLE_VIEW', 'ROLE_ASSIGN',
    'USER_PROFILE_ADMIN_VIEW', 'USER_PROFILE_ADMIN_UPDATE'
)
WHERE r.code = 'TENANT_ADMIN';

-- ORG_ADMIN
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ORGANIZATION_VIEW', 'ORGANIZATION_UPDATE', 'ORGANIZATION_STATUS_UPDATE',
    'ORGANIZATION_UNIT_VIEW', 'ORGANIZATION_UNIT_CREATE', 'ORGANIZATION_UNIT_UPDATE', 'ORGANIZATION_UNIT_STATUS_UPDATE',
    'ORGANIZATION_MEMBER_VIEW', 'ORGANIZATION_MEMBER_CREATE', 'ORGANIZATION_MEMBER_UPDATE', 'ORGANIZATION_MEMBER_STATUS_UPDATE',
    'ORGANIZATION_LOCATION_VIEW', 'ORGANIZATION_LOCATION_CREATE', 'ORGANIZATION_LOCATION_UPDATE', 'ORGANIZATION_LOCATION_STATUS_UPDATE',
    'ECOMMERCE_PRODUCT_ADMIN_VIEW', 'ECOMMERCE_PRODUCT_ADMIN_CREATE', 'ECOMMERCE_PRODUCT_ADMIN_UPDATE',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW', 'ECOMMERCE_CATEGORY_ADMIN_MANAGE',
    'ECOMMERCE_STORE_ADMIN_VIEW', 'ECOMMERCE_STORE_ADMIN_MANAGE',
    'ECOMMERCE_PRICING_ADMIN_VIEW', 'ECOMMERCE_PRICING_ADMIN_UPDATE',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW', 'ECOMMERCE_INVENTORY_ADMIN_ADJUST',
    'ECOMMERCE_ORDER_ADMIN_VIEW', 'ECOMMERCE_ORDER_ADMIN_UPDATE',
    'USER_VIEW', 'USER_CREATE', 'USER_PASSWORD_RESET',
    'ROLE_VIEW', 'ROLE_ASSIGN',
    'USER_PROFILE_ADMIN_VIEW'
)
WHERE r.code = 'ORG_ADMIN';

-- ORG_UNIT_ADMIN (Store Admin) — unit-scoped store operations
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ORGANIZATION_VIEW',
    'ORGANIZATION_UNIT_VIEW', 'ORGANIZATION_UNIT_UPDATE',
    'ORGANIZATION_MEMBER_VIEW', 'ORGANIZATION_MEMBER_CREATE', 'ORGANIZATION_MEMBER_UPDATE', 'ORGANIZATION_MEMBER_STATUS_UPDATE',
    'ORGANIZATION_LOCATION_VIEW', 'ORGANIZATION_LOCATION_CREATE', 'ORGANIZATION_LOCATION_UPDATE', 'ORGANIZATION_LOCATION_STATUS_UPDATE',
    'ECOMMERCE_PRODUCT_ADMIN_VIEW', 'ECOMMERCE_PRODUCT_ADMIN_CREATE', 'ECOMMERCE_PRODUCT_ADMIN_UPDATE',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW', 'ECOMMERCE_CATEGORY_ADMIN_MANAGE',
    'ECOMMERCE_STORE_ADMIN_VIEW', 'ECOMMERCE_STORE_ADMIN_MANAGE',
    'ECOMMERCE_PRICING_ADMIN_VIEW', 'ECOMMERCE_PRICING_ADMIN_UPDATE',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW', 'ECOMMERCE_INVENTORY_ADMIN_ADJUST',
    'ECOMMERCE_ORDER_ADMIN_VIEW', 'ECOMMERCE_ORDER_ADMIN_UPDATE',
    'USER_VIEW', 'USER_CREATE', 'USER_PASSWORD_RESET',
    'ROLE_VIEW', 'ROLE_ASSIGN',
    'USER_PROFILE_ADMIN_VIEW'
)
WHERE r.code = 'ORG_UNIT_ADMIN';

-- ORG_MANAGER (view-only for ecommerce)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ORGANIZATION_VIEW',
    'ORGANIZATION_UNIT_VIEW', 'ORGANIZATION_UNIT_CREATE', 'ORGANIZATION_UNIT_UPDATE',
    'ORGANIZATION_MEMBER_VIEW',
    'ORGANIZATION_LOCATION_VIEW', 'ORGANIZATION_LOCATION_CREATE', 'ORGANIZATION_LOCATION_UPDATE',
    'ECOMMERCE_PRODUCT_ADMIN_VIEW',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW',
    'ECOMMERCE_STORE_ADMIN_VIEW',
    'ECOMMERCE_PRICING_ADMIN_VIEW',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW',
    'ECOMMERCE_ORDER_ADMIN_VIEW'
)
WHERE r.code = 'ORG_MANAGER';

-- ECOM_ADMIN
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ORGANIZATION_VIEW', 'ORGANIZATION_LOCATION_VIEW',
    'ECOMMERCE_PRODUCT_ADMIN_VIEW', 'ECOMMERCE_PRODUCT_ADMIN_CREATE', 'ECOMMERCE_PRODUCT_ADMIN_UPDATE',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW', 'ECOMMERCE_CATEGORY_ADMIN_MANAGE',
    'ECOMMERCE_STORE_ADMIN_VIEW',
    'ECOMMERCE_PRICING_ADMIN_VIEW', 'ECOMMERCE_PRICING_ADMIN_UPDATE',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW', 'ECOMMERCE_INVENTORY_ADMIN_ADJUST',
    'ECOMMERCE_ORDER_ADMIN_VIEW', 'ECOMMERCE_ORDER_ADMIN_UPDATE'
)
WHERE r.code = 'ECOM_ADMIN';

-- ECOM_MANAGER
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ORGANIZATION_VIEW', 'ORGANIZATION_LOCATION_VIEW',
    'ECOMMERCE_PRODUCT_ADMIN_VIEW', 'ECOMMERCE_PRODUCT_ADMIN_CREATE', 'ECOMMERCE_PRODUCT_ADMIN_UPDATE',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW',
    'ECOMMERCE_STORE_ADMIN_VIEW',
    'ECOMMERCE_PRICING_ADMIN_VIEW', 'ECOMMERCE_PRICING_ADMIN_UPDATE',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW', 'ECOMMERCE_INVENTORY_ADMIN_ADJUST',
    'ECOMMERCE_ORDER_ADMIN_VIEW', 'ECOMMERCE_ORDER_ADMIN_UPDATE'
)
WHERE r.code = 'ECOM_MANAGER';

-- STAFF (store floor operations: view catalog and prices, adjust stock, process orders)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'ECOMMERCE_PRODUCT_ADMIN_VIEW',
    'ECOMMERCE_CATEGORY_ADMIN_VIEW',
    'ECOMMERCE_STORE_ADMIN_VIEW',
    'ECOMMERCE_PRICING_ADMIN_VIEW',
    'ECOMMERCE_INVENTORY_ADMIN_VIEW', 'ECOMMERCE_INVENTORY_ADMIN_ADJUST',
    'ECOMMERCE_ORDER_ADMIN_VIEW', 'ECOMMERCE_ORDER_ADMIN_UPDATE'
)
WHERE r.code = 'STAFF';

-- USER (self profile + customer checkout)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r
JOIN permissions p ON p.code IN (
    'USER_PROFILE_VIEW', 'USER_PROFILE_CREATE', 'USER_PROFILE_UPDATE',
    'ECOMMERCE_ORDER_PLACE'
)
WHERE r.code = 'USER';
