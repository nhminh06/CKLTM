package com.exam.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Automatically checks and initializes the MySQL database and tables from schema.sql
 * if the database or required tables do not yet exist.
 */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize(String dbUrl, String dbUser, String dbPassword) throws SQLException, IOException {
        String serverBaseUrl = extractServerBaseUrl(dbUrl);

        try (Connection conn = DriverManager.getConnection(serverBaseUrl, dbUser, dbPassword)) {
            if (isSchemaReady(conn)) {
                ensureUpgradeTables(conn);
                System.out.println("[DB-INIT] Cơ sở dữ liệu rmi_wayground_db đã sẵn sàng.");
                return;
            }

            System.out.println("[DB-INIT] Đang khởi tạo database và dữ liệu mẫu từ schema.sql...");
            String sqlScript = loadSchemaSql();
            String[] statements = sqlScript.split(";");

            try (Statement stmt = conn.createStatement()) {
                for (String raw : statements) {
                    String sql = raw.trim();
                    if (!sql.isEmpty()) {
                        stmt.execute(sql);
                    }
                }
            }
            System.out.println("[DB-INIT] Khởi tạo MySQL schema & seed data thành công!");
        }
    }

    private static boolean isSchemaReady(Connection conn) {
        String checkSql = "SELECT COUNT(*) FROM information_schema.tables " +
                "WHERE table_schema = 'rmi_wayground_db' AND table_name IN ('users','quizzes','questions','exam_sessions','submissions')";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(checkSql)) {
            if (rs.next()) {
                return rs.getInt(1) == 5;
            }
        } catch (SQLException ignored) {
        }
        return false;
    }

    private static void ensureUpgradeTables(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("USE rmi_wayground_db");
            stmt.execute("ALTER TABLE users MODIFY COLUMN password VARCHAR(255) NOT NULL");
            stmt.execute("CREATE TABLE IF NOT EXISTS session_participants (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY," +
                    "session_id INT NOT NULL," +
                    "student_id INT NOT NULL," +
                    "status ENUM('IN_PROGRESS', 'SUBMITTED') NOT NULL DEFAULT 'IN_PROGRESS'," +
                    "joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                    "UNIQUE KEY uk_session_student (session_id, student_id)," +
                    "CONSTRAINT fk_participants_session FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE," +
                    "CONSTRAINT fk_participants_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
            stmt.execute("CREATE TABLE IF NOT EXISTS submission_answers (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY," +
                    "submission_id INT NOT NULL," +
                    "question_id INT NOT NULL," +
                    "chosen_index INT NULL," +
                    "is_correct BOOLEAN NOT NULL DEFAULT FALSE," +
                    "CONSTRAINT fk_sub_answers_submission FOREIGN KEY (submission_id) REFERENCES submissions(id) ON DELETE CASCADE," +
                    "CONSTRAINT fk_sub_answers_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci");
        }
    }

    private static String extractServerBaseUrl(String dbUrl) {
        int queryIdx = dbUrl.indexOf('?');
        String query = queryIdx >= 0 ? dbUrl.substring(queryIdx) : "";
        String withoutQuery = queryIdx >= 0 ? dbUrl.substring(0, queryIdx) : dbUrl;

        int lastSlash = withoutQuery.lastIndexOf('/');
        String base = (lastSlash > "jdbc:mysql://".length())
                ? withoutQuery.substring(0, lastSlash + 1)
                : withoutQuery;
        return base + query;
    }

    private static String loadSchemaSql() throws IOException {
        try (InputStream in = DatabaseInitializer.class.getClassLoader().getResourceAsStream("schema.sql")) {
            if (in == null) {
                throw new IOException("Không tìm thấy schema.sql trong resources");
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("--")) {
                        sb.append(line).append('\n');
                    }
                }
            }
            return sb.toString();
        }
    }
}
