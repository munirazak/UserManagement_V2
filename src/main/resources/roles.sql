-- Role rows for the UserRole enum. role_id follows declaration order, starting at 1.
-- Re-running this script leaves existing role names unchanged.

INSERT INTO roles (role_id, role_name) VALUES
    (1, 'SUPER_ADMIN'),
    (2, 'ADMIN'),
    (3, 'LIBRARIAN'),
    (4, 'BORROWER')
ON CONFLICT (role_name) DO NOTHING;

SELECT setval(
    pg_get_serial_sequence('roles', 'role_id'),
    (SELECT COALESCE(MAX(role_id), 1) FROM roles)
);
