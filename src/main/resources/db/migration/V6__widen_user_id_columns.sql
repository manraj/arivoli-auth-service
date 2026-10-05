-- New user ids are 12 characters; existing UUID ids stay. CHAR(36) would pad the short ids.
ALTER TABLE user_roles DROP CONSTRAINT fk_user_roles_user;
ALTER TABLE refresh_tokens DROP CONSTRAINT fk_refresh_tokens_user;

ALTER TABLE auth_users ALTER COLUMN id SET DATA TYPE VARCHAR(36);
ALTER TABLE user_roles ALTER COLUMN user_id SET DATA TYPE VARCHAR(36);
ALTER TABLE refresh_tokens ALTER COLUMN user_id SET DATA TYPE VARCHAR(36);

ALTER TABLE user_roles ADD CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES auth_users (id);
ALTER TABLE refresh_tokens ADD CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES auth_users (id);
