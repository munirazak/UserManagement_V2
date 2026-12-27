package com.kopibru.usermanagement.config;

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Ensures the database from {@code spring.datasource.url} exists (local TCP only),
 * then runs table DDL from {@code schema.sql}.
 * A line {@code -- include file.sql} in that script loads and runs another classpath SQL file.
 * <p>
 * Managed hosts (Neon, Cloud SQL Java Connector) skip {@code CREATE DATABASE} —
 * create the database in the provider console first.
 */
public class SchemaBootstrap implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    private static final Pattern SAFE_DB_NAME = Pattern.compile("[a-zA-Z_][a-zA-Z0-9_]*");

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        Environment env = event.getEnvironment();
        if (!env.getProperty("app.schema-bootstrap.enabled", Boolean.class, true)) {
            return;
        }

        String jdbcUrl = env.getRequiredProperty("spring.datasource.url");
        String username = env.getRequiredProperty("spring.datasource.username");
        String password = env.getProperty("spring.datasource.password", "");

        validateProdDatasource(env, jdbcUrl);

        String databaseName = extractDatabaseName(jdbcUrl);
        if (!SAFE_DB_NAME.matcher(databaseName).matches()) {
            throw new IllegalStateException("Unsafe database name in datasource URL: " + databaseName);
        }

        boolean managedRemote = isManagedRemoteDatasource(jdbcUrl);

        try {
            if (!managedRemote) {
                String adminUrl = buildAdminUrl(jdbcUrl);
                ensureDatabaseExists(adminUrl, username, password, databaseName);
            }
            executeSchemaScript(jdbcUrl, username, password);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize database schema", ex);
        }
    }

    /**
     * Fail fast in prod when the datasource still points at localhost.
     */
    private void validateProdDatasource(Environment env, String jdbcUrl) {
        boolean prod = false;
        for (String profile : env.getActiveProfiles()) {
            if ("prod".equalsIgnoreCase(profile)) {
                prod = true;
                break;
            }
        }
        if (!prod) {
            return;
        }

        String lower = jdbcUrl.toLowerCase();
        if (lower.contains("localhost") || lower.contains("127.0.0.1")) {
            throw new IllegalStateException(
                    "Prod datasource points at localhost. Set DB_URL to your Neon JDBC URL "
                            + "(e.g. jdbc:postgresql://....neon.tech/book_catalogue"
                            + "?sslmode=require&channelBinding=require).");
        }

        if (isCloudSqlConnectorUrl(jdbcUrl)) {
            String instance = env.getProperty("CLOUD_SQL_INSTANCE", "");
            if (!StringUtils.hasText(instance) && !jdbcUrl.matches("(?i).*cloudSqlInstance=[^&]+.*")) {
                throw new IllegalStateException(
                        "CLOUD_SQL_INSTANCE is required for Cloud SQL Java Connector "
                                + "(format: project:region:instance), or switch DB_URL to Neon.");
            }
            if (lower.contains("cloudsqlinstance=&") || lower.endsWith("cloudsqlinstance=")) {
                throw new IllegalStateException(
                        "CLOUD_SQL_INSTANCE is empty. Set it to your Cloud SQL instance "
                                + "connection name, or use a Neon DB_URL instead.");
            }
        }
    }

    /**
     * Managed / remote providers where CREATE DATABASE via an admin URL is not appropriate.
     */
    private boolean isManagedRemoteDatasource(String jdbcUrl) {
        return isCloudSqlConnectorUrl(jdbcUrl) || isNeonUrl(jdbcUrl);
    }

    private boolean isNeonUrl(String jdbcUrl) {
        return jdbcUrl.toLowerCase().contains("neon.tech");
    }

    private boolean isCloudSqlConnectorUrl(String jdbcUrl) {
        String lower = jdbcUrl.toLowerCase();
        return lower.contains("cloudsqlinstance=")
                || lower.contains("socketfactory=com.google.cloud.sql");
    }

    private String buildAdminUrl(String jdbcUrl) {
        String[] parts = jdbcUrl.split("\\?", 2);
        String base = parts[0];
        String query = parts.length > 1 ? "?" + parts[1] : "";
        int lastSlash = base.lastIndexOf('/');
        return base.substring(0, lastSlash + 1) + "postgres" + query;
    }

    private void ensureDatabaseExists(
            String adminUrl, String username, String password, String databaseName) throws Exception {
        try (Connection conn = DriverManager.getConnection(adminUrl, username, password);
             Statement stmt = conn.createStatement()) {
            if (!databaseExists(stmt, databaseName)) {
                stmt.execute("CREATE DATABASE " + databaseName);
            }
        }
    }

    private void executeSchemaScript(String jdbcUrl, String username, String password) throws Exception {
        List<String> statements = parseStatements(loadSchemaSql());
        try (Connection conn = DriverManager.getConnection(jdbcUrl, username, password);
             Statement stmt = conn.createStatement()) {
            migrateRenameBorrowerTables(conn, stmt);
            for (String sql : statements) {
                stmt.execute(sql);
            }
            migrateRenameCredentialUserColumn(conn, stmt);
            migrateCredentialsFkToUserId(conn, stmt);
            migrateEnsureUserRole(conn, stmt);
            migrateLibraryIdSequence(conn, stmt);
        }
    }

    /**
     * Rename the previous table names before CREATE TABLE, so an existing database
     * keeps its rows instead of gaining empty users and user_credentials tables.
     */
    private void migrateRenameBorrowerTables(Connection conn, Statement stmt) throws Exception {
        if (tableExists(conn, "borrowers") && !tableExists(conn, "users")) {
            stmt.execute("ALTER TABLE borrowers RENAME TO users");
        }
        if (tableExists(conn, "borrower_credentials") && !tableExists(conn, "user_credentials")) {
            stmt.execute("ALTER TABLE borrower_credentials RENAME TO user_credentials");
        }
    }

    /**
     * Keep library_id_seq ahead of existing LIB- numbers so a new registration
     * cannot reuse an id that was entered by hand.
     */
    private void migrateLibraryIdSequence(Connection conn, Statement stmt) throws Exception {
        if (!tableExists(conn, "users")) {
            return;
        }
        stmt.execute("CREATE SEQUENCE IF NOT EXISTS library_id_seq START WITH 1 INCREMENT BY 1");
        long maxExisting = 0L;
        try (ResultSet rs = stmt.executeQuery("""
                SELECT COALESCE(MAX(CAST(SUBSTRING(library_id FROM 5) AS BIGINT)), 0)
                FROM users
                WHERE library_id ~ '^LIB-[0-9]+$'
                """)) {
            if (rs.next()) {
                maxExisting = rs.getLong(1);
            }
        }
        if (maxExisting <= 0L) {
            return;
        }
        stmt.execute("""
                SELECT setval(
                    'library_id_seq',
                    GREATEST((SELECT last_value FROM library_id_seq), %d),
                    true)
                """.formatted(maxExisting));
    }

    /**
     * Existing users tables created before role was added need the column.
     * {@code CREATE TABLE IF NOT EXISTS} does not alter existing tables.
     */
    private void migrateEnsureUserRole(Connection conn, Statement stmt) throws Exception {
        if (!tableExists(conn, "users")) {
            return;
        }
        if (!columnExists(conn, "users", "role")) {
            stmt.execute("""
                    ALTER TABLE users
                    ADD COLUMN role VARCHAR(50) NOT NULL DEFAULT 'BORROWER'
                    """);
        } else {
            stmt.execute("""
                    UPDATE users
                    SET role = 'BORROWER'
                    WHERE role IS NULL OR TRIM(role) = ''
                    """);
            stmt.execute("ALTER TABLE users ALTER COLUMN role SET DEFAULT 'BORROWER'");
            stmt.execute("ALTER TABLE users ALTER COLUMN role SET NOT NULL");
        }
        stmt.execute("""
                ALTER TABLE users
                DROP CONSTRAINT IF EXISTS borrowers_role_check
                """);
        stmt.execute("""
                ALTER TABLE users
                DROP CONSTRAINT IF EXISTS users_role_check
                """);
        stmt.execute("""
                ALTER TABLE users
                ADD CONSTRAINT users_role_check
                CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'LIBRARIAN', 'BORROWER'))
                """);
    }

    /**
     * Existing databases still have user_credentials.borrower_id.
     * Rename it to user_id before Hibernate starts. If both columns exist, keep user_id.
     */
    private void migrateRenameCredentialUserColumn(Connection conn, Statement stmt) throws Exception {
        if (!tableExists(conn, "user_credentials")) {
            return;
        }
        boolean hasBorrowerId = columnExists(conn, "user_credentials", "borrower_id");
        boolean hasUserId = columnExists(conn, "user_credentials", "user_id");
        if (!hasBorrowerId) {
            return;
        }
        if (!hasUserId) {
            stmt.execute("ALTER TABLE user_credentials RENAME COLUMN borrower_id TO user_id");
            renameConstraintIfExists(stmt, "user_credentials_borrower_id_fkey", "user_credentials_user_id_fkey");
            renameConstraintIfExists(stmt, "borrower_credentials_borrower_id_fkey", "user_credentials_user_id_fkey");
            renameConstraintIfExists(stmt, "user_credentials_borrower_id_key", "user_credentials_user_id_key");
            renameConstraintIfExists(stmt, "borrower_credentials_borrower_id_key", "user_credentials_user_id_key");
            return;
        }

        stmt.execute("""
                UPDATE user_credentials
                SET user_id = borrower_id
                WHERE user_id IS NULL AND borrower_id IS NOT NULL
                """);
        dropForeignKeysOnColumn(conn, stmt, "user_credentials", "borrower_id");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS borrower_credentials_borrower_id_fkey");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS user_credentials_borrower_id_fkey");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS borrower_credentials_borrower_id_key");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS user_credentials_borrower_id_key");
        stmt.execute("ALTER TABLE user_credentials DROP COLUMN borrower_id CASCADE");
        ensureUserIdConstraints(conn, stmt);
    }

    /**
     * Older schema stored library_id on user_credentials (duplicating users.library_id).
     * Migrate to user_id → users.id when the legacy column is still present.
     */
    private void migrateCredentialsFkToUserId(Connection conn, Statement stmt) throws Exception {
        if (!tableExists(conn, "user_credentials")) {
            return;
        }
        boolean hasLegacyLibraryId = columnExists(conn, "user_credentials", "library_id");
        boolean hasUserId = columnExists(conn, "user_credentials", "user_id");
        if (!hasLegacyLibraryId) {
            return;
        }

        if (!hasUserId) {
            stmt.execute("ALTER TABLE user_credentials ADD COLUMN user_id BIGINT");
        }

        stmt.execute("""
                UPDATE user_credentials uc
                SET user_id = u.id
                FROM users u
                WHERE uc.library_id = u.library_id
                  AND (uc.user_id IS NULL OR uc.user_id <> u.id)
                """);

        dropForeignKeysOnColumn(conn, stmt, "user_credentials", "library_id");
        stmt.execute("ALTER TABLE user_credentials DROP COLUMN IF EXISTS library_id");
        ensureUserIdConstraints(conn, stmt);
    }

    private void ensureUserIdConstraints(Connection conn, Statement stmt) throws Exception {
        stmt.execute("ALTER TABLE user_credentials ALTER COLUMN user_id SET NOT NULL");
        dropForeignKeysOnColumn(conn, stmt, "user_credentials", "user_id");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS borrower_credentials_borrower_id_fkey");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS user_credentials_borrower_id_fkey");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS user_credentials_user_id_fkey");
        stmt.execute("""
                ALTER TABLE user_credentials
                ADD CONSTRAINT user_credentials_user_id_fkey
                FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
                """);
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS borrower_credentials_borrower_id_key");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS user_credentials_borrower_id_key");
        stmt.execute("ALTER TABLE user_credentials DROP CONSTRAINT IF EXISTS user_credentials_user_id_key");
        stmt.execute("""
                ALTER TABLE user_credentials
                ADD CONSTRAINT user_credentials_user_id_key UNIQUE (user_id)
                """);
    }

    private void renameConstraintIfExists(Statement stmt, String from, String to) throws Exception {
        if (!constraintExists(stmt, from) || constraintExists(stmt, to)) {
            return;
        }
        stmt.execute("ALTER TABLE user_credentials RENAME CONSTRAINT " + from + " TO " + to);
    }

    private boolean constraintExists(Statement stmt, String name) throws Exception {
        try (ResultSet rs = stmt.executeQuery(
                "SELECT 1 FROM pg_constraint WHERE conname = '" + name + "'")) {
            return rs.next();
        }
    }

    private boolean tableExists(Connection conn, String table) throws Exception {
        try (ResultSet rs = conn.getMetaData().getTables(null, "public", table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private boolean columnExists(Connection conn, String table, String column) throws Exception {
        try (ResultSet rs = conn.getMetaData().getColumns(null, "public", table, column)) {
            return rs.next();
        }
    }

    private void dropForeignKeysOnColumn(
            Connection conn, Statement stmt, String table, String column) throws Exception {
        try (ResultSet rs = conn.getMetaData().getImportedKeys(null, "public", table)) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("FKCOLUMN_NAME"))) {
                    String fkName = rs.getString("FK_NAME");
                    if (fkName != null && !fkName.isBlank()) {
                        stmt.execute("ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + fkName);
                    }
                }
            }
        }
    }

    private boolean databaseExists(Statement stmt, String databaseName) throws Exception {
        try (ResultSet rs = stmt.executeQuery(
                "SELECT 1 FROM pg_database WHERE datname = '" + databaseName + "'")) {
            return rs.next();
        }
    }

    private String extractDatabaseName(String jdbcUrl) {
        String withoutParams = jdbcUrl.split("\\?", 2)[0];
        int lastSlash = withoutParams.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash == withoutParams.length() - 1) {
            throw new IllegalStateException("Cannot parse database name from JDBC URL: " + jdbcUrl);
        }
        return withoutParams.substring(lastSlash + 1);
    }

    private String loadSchemaSql() throws Exception {
        return loadClasspathSql("schema.sql");
    }

    private String loadClasspathSql(String resource) throws Exception {
        ClassPathResource classpathResource = new ClassPathResource(resource);
        if (!classpathResource.exists()) {
            throw new IllegalStateException("Schema SQL file not found: " + resource);
        }
        return StreamUtils.copyToString(classpathResource.getInputStream(), StandardCharsets.UTF_8);
    }

    private List<String> parseStatements(String script) throws Exception {
        return parseStatements(script, new HashSet<>());
    }

    private List<String> parseStatements(String script, Set<String> included) throws Exception {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.startsWith("--")) {
                if (trimmed.startsWith("-- include ")) {
                    String resource = trimmed.substring("-- include ".length()).trim();
                    if (!resource.matches("[A-Za-z0-9_.-]+") || !included.add(resource)) {
                        throw new IllegalStateException("Unsafe or repeated schema include: " + resource);
                    }
                    statements.addAll(parseStatements(loadClasspathSql(resource), included));
                }
                continue;
            }
            current.append(trimmed).append(' ');
            if (trimmed.endsWith(";")) {
                String sql = current.toString().trim();
                statements.add(sql.substring(0, sql.length() - 1).trim());
                current.setLength(0);
            }
        }
        return statements;
    }
}
