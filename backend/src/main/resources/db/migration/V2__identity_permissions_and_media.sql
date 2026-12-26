CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username VARCHAR(40) NOT NULL,
    email VARCHAR(320) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    bio VARCHAR(500),
    account_status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    token_version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_username_lower CHECK (username = lower(username) AND length(username) BETWEEN 3 AND 40),
    CONSTRAINT ck_users_email_lower CHECK (email = lower(email)),
    CONSTRAINT ck_users_account_status CHECK (account_status IN ('ACTIVE', 'SUSPENDED', 'DISABLED')),
    CONSTRAINT ck_users_token_version CHECK (token_version >= 0)
);

CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(40) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    description VARCHAR(300),
    CONSTRAINT uq_roles_code UNIQUE (code),
    CONSTRAINT ck_roles_code CHECK (code IN ('USER', 'ADMIN', 'MODERATOR', 'SUPER_ADMIN'))
);

CREATE TABLE permissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(80) NOT NULL,
    description VARCHAR(300) NOT NULL,
    CONSTRAINT uq_permissions_code UNIQUE (code)
);

CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions (id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles (id) ON DELETE RESTRICT,
    assigned_by UUID REFERENCES users (id) ON DELETE SET NULL,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, role_id)
);
CREATE INDEX ix_user_roles_role_id ON user_roles (role_id, user_id);

CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_password_reset_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_password_reset_hash_hex CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_password_reset_expiry CHECK (expires_at > created_at)
);
CREATE INDEX ix_password_reset_active_user ON password_reset_tokens (user_id, expires_at)
    WHERE consumed_at IS NULL;

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id UUID NOT NULL,
    refresh_token_hash CHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revoke_reason VARCHAR(80),
    replaced_by_session_id UUID REFERENCES auth_sessions (id) ON DELETE SET NULL,
    user_agent VARCHAR(500),
    remote_address INET,
    CONSTRAINT uq_auth_sessions_token_hash UNIQUE (refresh_token_hash),
    CONSTRAINT ck_auth_session_hash_hex CHECK (refresh_token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_auth_session_expiry CHECK (expires_at > created_at)
);
CREATE INDEX ix_auth_sessions_user_active ON auth_sessions (user_id, expires_at)
    WHERE revoked_at IS NULL;
CREATE INDEX ix_auth_sessions_family ON auth_sessions (family_id);

CREATE TABLE media_assets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id UUID REFERENCES users (id) ON DELETE SET NULL,
    storage_key VARCHAR(300) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    byte_size BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    media_kind VARCHAR(32) NOT NULL,
    publication_state VARCHAR(24) NOT NULL DEFAULT 'PRIVATE',
    width INTEGER NOT NULL CHECK (width > 0),
    height INTEGER NOT NULL CHECK (height > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_media_storage_key UNIQUE (storage_key),
    CONSTRAINT ck_media_content_type CHECK (content_type IN ('image/jpeg', 'image/png')),
    CONSTRAINT ck_media_byte_size CHECK (byte_size > 0),
    CONSTRAINT ck_media_sha256 CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_media_kind CHECK (media_kind IN ('PROFILE_IMAGE', 'CONTENT_PHOTO', 'HERO_DEMO')),
    CONSTRAINT ck_media_publication_state CHECK (publication_state IN ('PRIVATE', 'PUBLIC', 'REJECTED'))
);
CREATE INDEX ix_media_assets_owner_created ON media_assets (owner_id, created_at DESC);
CREATE INDEX ix_media_assets_publication_state ON media_assets (publication_state, media_kind);

ALTER TABLE users
    ADD COLUMN profile_image_media_id UUID REFERENCES media_assets (id) ON DELETE SET NULL;
CREATE INDEX ix_users_profile_image ON users (profile_image_media_id);

CREATE TABLE homepage_hero_slides (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    media_asset_id UUID NOT NULL REFERENCES media_assets (id) ON DELETE RESTRICT,
    eyebrow VARCHAR(100) NOT NULL,
    title VARCHAR(180) NOT NULL,
    description VARCHAR(500) NOT NULL,
    alt_text VARCHAR(300) NOT NULL,
    credit_name VARCHAR(180) NOT NULL,
    credit_url VARCHAR(600) NOT NULL,
    license_name VARCHAR(100) NOT NULL,
    license_url VARCHAR(600) NOT NULL,
    display_order INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_homepage_hero_order UNIQUE (display_order),
    CONSTRAINT ck_homepage_hero_order CHECK (display_order >= 0)
);
CREATE INDEX ix_homepage_hero_active_order ON homepage_hero_slides (active, display_order);

CREATE TABLE admin_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id UUID REFERENCES users (id) ON DELETE SET NULL,
    action_code VARCHAR(100) NOT NULL,
    target_type VARCHAR(80) NOT NULL,
    target_id UUID,
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    remote_address INET,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_admin_audit_actor_created ON admin_audit_logs (actor_id, created_at DESC);
CREATE INDEX ix_admin_audit_target_created ON admin_audit_logs (target_type, target_id, created_at DESC);

INSERT INTO roles (code, display_name, description) VALUES
    ('USER', 'User', 'Authenticated community member.'),
    ('ADMIN', 'Admin', 'Staff member with explicitly assigned management permissions.'),
    ('MODERATOR', 'Moderator', 'Staff member with content review permissions.'),
    ('SUPER_ADMIN', 'Super Admin', 'Trusted operator with all administrative permissions.');

INSERT INTO permissions (code, description) VALUES
    ('admin.dashboard.read', 'Open the administration dashboard.'),
    ('users.read', 'View user account information.'),
    ('users.manage', 'Change user account status and roles.'),
    ('content.manage', 'Create and update managed cultural content.'),
    ('quiz.manage', 'Manage quiz question bank content.'),
    ('content.moderate', 'Review, approve, reject, or remove submissions.'),
    ('feedback.manage', 'Review user feedback and contact messages.'),
    ('rewards.configure', 'Change points and reward configuration.'),
    ('roles.manage', 'Assign administrative roles and permissions.');

INSERT INTO role_permissions (role_id, permission_id)
SELECT roles.id, permissions.id
FROM roles CROSS JOIN permissions
WHERE roles.code = 'SUPER_ADMIN';

INSERT INTO role_permissions (role_id, permission_id)
SELECT roles.id, permissions.id
FROM roles CROSS JOIN permissions
WHERE roles.code = 'ADMIN'
  AND permissions.code IN (
      'admin.dashboard.read', 'users.read', 'users.manage', 'content.manage',
      'quiz.manage', 'feedback.manage'
  );

INSERT INTO role_permissions (role_id, permission_id)
SELECT roles.id, permissions.id
FROM roles CROSS JOIN permissions
WHERE roles.code = 'MODERATOR'
  AND permissions.code IN ('admin.dashboard.read', 'content.moderate');

