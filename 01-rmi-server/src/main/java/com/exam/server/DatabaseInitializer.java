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
 * Automatically initializes or migrates the MySQL database schema for NodeQuiz.
 */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize(String dbUrl, String dbUser, String dbPassword) throws SQLException, IOException {
        String serverBaseUrl = extractServerBaseUrl(dbUrl);

        try (Connection conn = DriverManager.getConnection(serverBaseUrl, dbUser, dbPassword)) {
            if (isSchemaFullyUpgraded(conn)) {
                try (Statement stmt = conn.createStatement()) {
                    applyColumnMigrations(stmt);
                }
                ensureSeedData(conn);
                System.out.println("[DB-INIT] Cơ sở dữ liệu rmi_wayground_db đã sẵn sàng.");
                return;
            }

            System.out.println("[DB-INIT] Đang khởi tạo / nâng cấp database từ schema.sql...");
            String sqlScript = loadSchemaSql();
            String[] statements = sqlScript.split(";");

            try (Statement stmt = conn.createStatement()) {
                for (String raw : statements) {
                    String sql = raw.trim();
                    if (!sql.isEmpty() && !sql.toUpperCase().startsWith("INSERT")) {
                        stmt.execute(sql);
                    }
                }
                applyColumnMigrations(stmt);
                for (String raw : statements) {
                    String sql = raw.trim();
                    if (sql.toUpperCase().startsWith("INSERT")) {
                        stmt.execute(sql);
                    }
                }
            }
            System.out.println("[DB-INIT] Khởi tạo & đồng bộ MySQL schema thành công!");
        }
    }

    private static boolean isSchemaFullyUpgraded(Connection conn) {
        String tableCheck = "SELECT COUNT(*) FROM information_schema.tables " +
                "WHERE table_schema = 'rmi_wayground_db' " +
                "AND table_name IN ('users','quizzes','questions','exam_sessions','session_participants','question_responses','submissions')";
        String colCheck = "SELECT COUNT(*) FROM information_schema.columns " +
                "WHERE table_schema = 'rmi_wayground_db' AND table_name = 'questions' " +
                "AND column_name IN ('question_type','correct_indices','time_limit_seconds','explanation')";
        try (Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery(tableCheck)) {
                if (!rs.next() || rs.getInt(1) < 7) return false;
            }
            try (ResultSet rs2 = stmt.executeQuery(colCheck)) {
                if (!rs2.next() || rs2.getInt(1) < 4) return false;
            }
            return true;
        } catch (SQLException ignored) {
            return false;
        }
    }

    private static void ensureSeedData(Connection conn) throws SQLException, IOException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM rmi_wayground_db.users")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }
        System.out.println("[DB-INIT] Bảng users đang trống, đang nạp lại dữ liệu mẫu...");
        String[] statements = loadSchemaSql().split(";");
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("USE rmi_wayground_db");
            for (String raw : statements) {
                String sql = raw.trim();
                if (sql.toUpperCase().startsWith("INSERT")) {
                    stmt.execute(sql);
                }
            }
        }
    }

    private static void applyColumnMigrations(Statement stmt) {
        String[] safeAlters = {
                "ALTER TABLE rmi_wayground_db.questions ADD COLUMN question_type ENUM('SINGLE','MULTIPLE') NOT NULL DEFAULT 'SINGLE'",
                "ALTER TABLE rmi_wayground_db.questions ADD COLUMN correct_indices VARCHAR(20) NOT NULL DEFAULT '0'",
                "ALTER TABLE rmi_wayground_db.questions ADD COLUMN time_limit_seconds INT NOT NULL DEFAULT 30",
                "ALTER TABLE rmi_wayground_db.questions ADD COLUMN explanation TEXT",
                "ALTER TABLE rmi_wayground_db.exam_sessions ADD COLUMN status ENUM('WAITING','PLAYING','FINISHED') NOT NULL DEFAULT 'WAITING'",
                "ALTER TABLE rmi_wayground_db.exam_sessions ADD COLUMN shuffle_questions BOOLEAN DEFAULT FALSE",
                "ALTER TABLE rmi_wayground_db.exam_sessions ADD COLUMN shuffle_options BOOLEAN DEFAULT FALSE",
                "ALTER TABLE rmi_wayground_db.exam_sessions ADD COLUMN show_answers BOOLEAN DEFAULT TRUE",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN student_name VARCHAR(100) NOT NULL DEFAULT ''",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN score INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN total_questions INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN game_points INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN current_streak INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN max_streak INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.session_participants ADD COLUMN answered_count INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.submissions ADD COLUMN game_points INT NOT NULL DEFAULT 0",
                "ALTER TABLE rmi_wayground_db.submissions ADD COLUMN max_streak INT NOT NULL DEFAULT 0"
        };
        for (String alter : safeAlters) {
            try {
                stmt.execute(alter);
            } catch (SQLException ignored) {
                // Column already exists
            }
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
