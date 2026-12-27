-- User tables owned by UserManagement.
-- library_id is the business key on users only.
-- user_credentials references users.id (no duplicated library_id column).
-- role defaults to BORROWER (SUPER_ADMIN | ADMIN | LIBRARIAN | BORROWER).
-- roles and user_roles store the same role names as a many-to-many link.
-- user_roles.user_id references users.id.
-- permissions and role_permissions store permission codes per role.
-- role_permissions.role_id references roles.role_id.

CREATE TABLE IF NOT EXISTS users (
    id         BIGSERIAL PRIMARY KEY,
    library_id VARCHAR(100) NOT NULL UNIQUE,
    name       VARCHAR(255) NOT NULL,
    email      VARCHAR(255) NOT NULL,
    role       VARCHAR(50) NOT NULL DEFAULT 'BORROWER'
);

-- Concurrent registrations take the next value from this sequence.
CREATE SEQUENCE IF NOT EXISTS library_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS user_credentials (
    id          BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    username    VARCHAR(100) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS roles (
    role_id   BIGSERIAL PRIMARY KEY,
    role_name VARCHAR(50) NOT NULL UNIQUE
);

-- include roles.sql

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles (role_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

CREATE TABLE IF NOT EXISTS permissions (
    permission_id   BIGSERIAL PRIMARY KEY,
    permission_code VARCHAR(100) NOT NULL UNIQUE
);

-- include permissions.sql

CREATE TABLE IF NOT EXISTS role_permissions (
    role_id       BIGINT NOT NULL REFERENCES roles (role_id) ON DELETE CASCADE,
    permission_id BIGINT NOT NULL REFERENCES permissions (permission_id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);
