CREATE TABLE auth_users (
    id CHAR(36) NOT NULL PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(150) NOT NULL,
    status VARCHAR(20) NOT NULL,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    first_login BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMP(6) NULL,
    created_by VARCHAR(100) NOT NULL,
    created_date TIMESTAMP(6) NOT NULL,
    modified_by VARCHAR(100) NULL,
    modified_date TIMESTAMP(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_auth_users_username UNIQUE (username),
    CONSTRAINT uk_auth_users_email UNIQUE (email)
);

CREATE INDEX idx_auth_users_status ON auth_users (status);
CREATE INDEX idx_auth_users_created_date ON auth_users (created_date);
