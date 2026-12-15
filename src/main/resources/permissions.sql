-- Permission rows table creation. permission_id follows declaration order, starting at 1.
-- Re-running this script leaves existing role names unchanged.

INSERT INTO permissions (permission_id, permission_code) VALUES
    (1, 'DASHBOARD_VIEW'),
    (2, 'SYSTEM_STATISTICS_VIEW'),
    (3, 'LIBRARY_STATISTICS_VIEW'),
    (4, 'LIBRARY_REPORT_VIEW'),
    (5, 'USER_VIEW'),
    (6, 'ADMIN_CREATE'),
    (7, 'LIBRARIAN_CREATE'),
    (8, 'BORROWER_CREATE'),
    (9, 'USER_UPDATE'),
    (10, 'USER_DEACTIVATE'),
    (11, 'LIBRARIAN_ROLE_ASSIGN'),
    (12, 'USER_ROLE_ASSIGN'),
    (13, 'BORROWER_ROLE_ASSIGN'),
    (14, 'USER_PASSWORD_RESET'),
    (15, 'ROLE_MANAGE'),
    (16, 'PERMISSION_MANAGE'),
    (17, 'BOOK_VIEW'),
    (18, 'BOOK_CREATE'),
    (19, 'BOOK_UPDATE'),
    (20, 'BOOK_DELETE'),
    (21, 'BOOK_COPY_MANAGE'),
    (22, 'BOOK_COPY_VIEW'),
    (23, 'BORROWER_VIEW'),
    (24, 'BORROWER_UPDATE'),
    (25, 'BOOK_ISSUE'),
    (26, 'BOOK_RETURN'),
    (27, 'BOOK_RENEW'),
    (28, 'BOOK_RESERVE'),
    (29, 'RESERVATION_CANCEL'),
    (30, 'OVERDUE_VIEW'),
    (31, 'OVERDUE_MANAGE'),
    (32, 'AUDIT_LOG_VIEW'),
    (33, 'SYSTEM_CONFIG_MANAGE'),
    (34, 'SECURITY_SETTINGS_MANAGE'),
    (35, 'OWN_PROFILE_VIEW'),
    (36, 'OWN_PROFILE_UPDATE'),
    (37, 'OWN_BORROWING_HISTORY_VIEW'),
    (38, 'OWN_BORROWED_BOOK_VIEW'),
    (39, 'OWN_BOOK_RENEW_REQUEST'),
    (40, 'OWN_BOOK_RESERVE'),
    (41, 'OWN_RESERVATION_VIEW'),
    (42, 'OWN_RESERVATION_CANCEL'),
    (43, 'OWN_OVERDUE_VIEW')
ON CONFLICT (permission_id) DO NOTHING;

SELECT setval(
    pg_get_serial_sequence('permissions', 'permission_id'),
    (SELECT COALESCE(MAX(permission_id), 1) FROM permissions)
);
