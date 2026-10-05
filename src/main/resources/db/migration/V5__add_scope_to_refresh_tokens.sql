-- Active scope of the session that owns the refresh token; NULL ids mean "not narrowed to that level".
ALTER TABLE refresh_tokens ADD COLUMN scope_tenant_id VARCHAR(36) NULL;
ALTER TABLE refresh_tokens ADD COLUMN scope_organization_id VARCHAR(36) NULL;
ALTER TABLE refresh_tokens ADD COLUMN scope_organization_unit_id VARCHAR(36) NULL;
