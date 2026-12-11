package com.exam.server;

import com.exam.rmi.ExamResultDTO;
import com.exam.rmi.ExamRmiService;
import com.exam.rmi.ParticipantDTO;
import com.exam.rmi.QuestionDTO;
import com.exam.rmi.QuestionReviewDTO;
import com.exam.rmi.QuizDTO;
import com.exam.rmi.QuizDetailDTO;
import com.exam.rmi.SessionDTO;
import com.exam.rmi.UserDTO;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public class ExamRmiServiceImpl extends UnicastRemoteObject implements ExamRmiService {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter LOG_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter RESULT_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM");
    private static final long TIME_GRACE_SECONDS = 30L;

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final ConcurrentHashMap<String, Object> roomLocks = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public ExamRmiServiceImpl(int objectPort, String dbUrl, String dbUser, String dbPassword) throws RemoteException {
        super(objectPort);
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    private void log(String message) {
        System.out.printf("[RMI-LOG] [%s] %s%n", LocalTime.now().format(LOG_TIME_FMT), message);
    }

    @Override
    public UserDTO register(String username, String password, String fullName, String role) throws RemoteException {
        String cleanUser = username == null ? "" : username.trim();
        String cleanPass = password == null ? "" : password.trim();
        String cleanName = fullName == null ? "" : fullName.trim();
        String cleanRole = ("TEACHER".equalsIgnoreCase(role)) ? "TEACHER" : "STUDENT";

        if (cleanUser.isEmpty() || cleanPass.isEmpty() || cleanName.isEmpty()) {
            throw new RemoteException("Vui lòng nhập đầy đủ họ tên, tên đăng nhập và mật khẩu.");
        }

        String hashedPass = PasswordUtil.hash(cleanPass);
        String checkSql = "SELECT id FROM users WHERE username = ?";
        String insertSql = "INSERT INTO users (username, password, full_name, role) VALUES (?, ?, ?, ?)";

        try (Connection conn = getConnection()) {
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
                checkStmt.setString(1, cleanUser);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next()) {
                        throw new RemoteException("Tên đăng nhập '" + cleanUser + "' đã tồn tại.");
                    }
                }
            }

            try (PreparedStatement insertStmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                insertStmt.setString(1, cleanUser);
                insertStmt.setString(2, hashedPass);
                insertStmt.setString(3, cleanName);
                insertStmt.setString(4, cleanRole);
                insertStmt.executeUpdate();

                try (ResultSet keys = insertStmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        int id = keys.getInt(1);
                        log("register() -> Tạo tài khoản '" + cleanUser + "' (" + cleanRole + ") [PBKDF2]");
                        return new UserDTO(id, cleanUser, cleanName, cleanRole);
                    }
                }
            }
            throw new RemoteException("Không thể tạo tài khoản mới.");
        } catch (SQLException e) {
            throw new RemoteException("Lỗi cơ sở dữ liệu khi đăng ký: " + e.getMessage(), e);
        }
    }

    @Override
    public UserDTO login(String username, String password) throws RemoteException {
        String cleanUser = username == null ? "" : username.trim();
        String cleanPass = password == null ? "" : password.trim();

        String sql = "SELECT id, username, password, full_name, role FROM users WHERE username = ?";
        String upgradeSql = "UPDATE users SET password = ? WHERE id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, cleanUser);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String storedPass = rs.getString("password");
                    if (PasswordUtil.verify(cleanPass, storedPass)) {
                        int userId = rs.getInt("id");
                        // Auto-upgrade legacy plain-text password to PBKDF2 hash
                        if (!PasswordUtil.isHashed(storedPass)) {
                            try (PreparedStatement upStmt = conn.prepareStatement(upgradeSql)) {
                                upStmt.setString(1, PasswordUtil.hash(cleanPass));
                                upStmt.setInt(2, userId);
                                upStmt.executeUpdate();
                            }
                        }
                        UserDTO user = new UserDTO(
                                userId,
                                rs.getString("username"),
                                rs.getString("full_name"),
                                rs.getString("role")
                        );
                        log("login() -> '" + user.getUsername() + "' (" + user.getRole() + ") đăng nhập thành công");
                        return user;
                    }
                }
            }
            throw new RemoteException("Sai tên đăng nhập hoặc mật khẩu.");
        } catch (SQLException e) {
            throw new RemoteException("Lỗi cơ sở dữ liệu khi đăng nhập: " + e.getMessage(), e);
        }
    }

    @Override
    public QuizDTO createQuiz(int teacherId, String title, String description, int timeLimit, List<QuestionDTO> questions) throws RemoteException {
        if (title == null || title.trim().isEmpty()) {
            throw new RemoteException("Tên bộ đề không được để trống.");
        }
        if (questions == null || questions.isEmpty()) {
            throw new RemoteException("Bộ đề phải có ít nhất 1 câu hỏi.");
        }

        int safeTime = timeLimit > 0 ? timeLimit : 5;
        String quizSql = "INSERT INTO quizzes (title, description, teacher_id, time_limit_minutes) VALUES (?, ?, ?, ?)";
        String questionSql = "INSERT INTO questions (quiz_id, content, option_a, option_b, option_c, option_d, correct_index) VALUES (?, ?, ?, ?, ?, ?, ?)";
        String teacherSql = "SELECT full_name FROM users WHERE id = ?";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                int quizId;
                try (PreparedStatement quizStmt = conn.prepareStatement(quizSql, Statement.RETURN_GENERATED_KEYS)) {
                    quizStmt.setString(1, title.trim());
                    quizStmt.setString(2, description != null ? description.trim() : "");
                    quizStmt.setInt(3, teacherId);
                    quizStmt.setInt(4, safeTime);
                    quizStmt.executeUpdate();
                    try (ResultSet keys = quizStmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Không lấy được ID bộ đề mới.");
                        }
                        quizId = keys.getInt(1);
                    }
                }

                insertQuestionsBatch(conn, questionSql, quizId, questions);
                String teacherName = fetchTeacherName(conn, teacherSql, teacherId);

                conn.commit();
                log("createQuiz() -> Tạo đề '" + title.trim() + "' (" + questions.size() + " câu) bởi teacherId=" + teacherId);
                return new QuizDTO(quizId, title.trim(), description, teacherName, safeTime, questions.size());
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tạo bộ đề: " + e.getMessage(), e);
        }
    }

    @Override
    public QuizDetailDTO getQuizDetail(int quizId, int teacherId) throws RemoteException {
        String quizSql = "SELECT q.id, q.title, q.description, u.full_name AS teacher_name, q.time_limit_minutes " +
                "FROM quizzes q JOIN users u ON q.teacher_id = u.id " +
                "WHERE q.id = ? AND q.teacher_id = ? AND q.id NOT IN (SELECT quiz_id FROM archived_quizzes)";
        String qSql = "SELECT id, content, option_a, option_b, option_c, option_d, correct_index " +
                "FROM questions WHERE quiz_id = ? ORDER BY id ASC";

        try (Connection conn = getConnection()) {
            QuizDTO quiz;
            try (PreparedStatement stmt = conn.prepareStatement(quizSql)) {
                stmt.setInt(1, quizId);
                stmt.setInt(2, teacherId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new RemoteException("Không tìm thấy bộ đề hoặc bạn không có quyền xem.");
                    }
                    quiz = new QuizDTO(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getString("description"),
                            rs.getString("teacher_name"),
                            rs.getInt("time_limit_minutes"),
                            0
                    );
                }
            }

            List<QuestionDTO> questions = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(qSql)) {
                stmt.setInt(1, quizId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        List<String> opts = Arrays.asList(
                                rs.getString("option_a"),
                                rs.getString("option_b"),
                                rs.getString("option_c"),
                                rs.getString("option_d")
                        );
                        questions.add(new QuestionDTO(
                                rs.getInt("id"),
                                rs.getString("content"),
                                opts,
                                rs.getInt("correct_index")
                        ));
                    }
                }
            }
            quiz.setQuestionCount(questions.size());
            log("getQuizDetail(quizId=" + quizId + ") -> " + questions.size() + " câu hỏi");
            return new QuizDetailDTO(quiz, questions);
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy chi tiết bộ đề: " + e.getMessage(), e);
        }
    }

    @Override
    public QuizDTO updateQuiz(int quizId, int teacherId, String title, String description, int timeLimit, List<QuestionDTO> questions) throws RemoteException {
        if (title == null || title.trim().isEmpty()) {
            throw new RemoteException("Tên bộ đề không được để trống.");
        }
        if (questions == null || questions.isEmpty()) {
            throw new RemoteException("Bộ đề phải có ít nhất 1 câu hỏi.");
        }

        int safeTime = timeLimit > 0 ? timeLimit : 5;
        String updateQuizSql = "UPDATE quizzes SET title = ?, description = ?, time_limit_minutes = ? WHERE id = ? AND teacher_id = ? AND id NOT IN (SELECT quiz_id FROM archived_quizzes)";
        String updateQuestionSql = "UPDATE questions SET content = ?, option_a = ?, option_b = ?, option_c = ?, option_d = ?, correct_index = ? WHERE id = ? AND quiz_id = ?";
        String insertQuestionSql = "INSERT INTO questions (quiz_id, content, option_a, option_b, option_c, option_d, correct_index) VALUES (?, ?, ?, ?, ?, ?, ?)";
        String teacherSql = "SELECT full_name FROM users WHERE id = ?";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement uStmt = conn.prepareStatement(updateQuizSql)) {
                    uStmt.setString(1, title.trim());
                    uStmt.setString(2, description != null ? description.trim() : "");
                    uStmt.setInt(3, safeTime);
                    uStmt.setInt(4, quizId);
                    uStmt.setInt(5, teacherId);
                    int affected = uStmt.executeUpdate();
                    if (affected == 0) {
                        throw new RemoteException("Không tìm thấy bộ đề hoặc bạn không có quyền sửa.");
                    }
                }

                List<Integer> keptIds = new ArrayList<>();
                List<QuestionDTO> toInsert = new ArrayList<>();

                try (PreparedStatement upQStmt = conn.prepareStatement(updateQuestionSql)) {
                    for (QuestionDTO q : questions) {
                        List<String> opts = q.getOptions();
                        if (opts == null || opts.size() < 4) {
                            throw new SQLException("Mỗi câu hỏi phải có đủ 4 đáp án A, B, C, D.");
                        }
                        int correctIdx = q.getCorrectIndex() != null ? q.getCorrectIndex() : 0;
                        if (q.getId() > 0) {
                            upQStmt.setString(1, q.getContent());
                            upQStmt.setString(2, opts.get(0));
                            upQStmt.setString(3, opts.get(1));
                            upQStmt.setString(4, opts.get(2));
                            upQStmt.setString(5, opts.get(3));
                            upQStmt.setInt(6, correctIdx);
                            upQStmt.setInt(7, q.getId());
                            upQStmt.setInt(8, quizId);
                            int updated = upQStmt.executeUpdate();
                            if (updated > 0) {
                                keptIds.add(q.getId());
                            } else {
                                toInsert.add(q);
                            }
                        } else {
                            toInsert.add(q);
                        }
                    }
                }

                if (keptIds.isEmpty()) {
                    try (PreparedStatement dStmt = conn.prepareStatement("DELETE FROM questions WHERE quiz_id = ?")) {
                        dStmt.setInt(1, quizId);
                        dStmt.executeUpdate();
                    }
                } else {
                    String placeholders = String.join(",", Collections.nCopies(keptIds.size(), "?"));
                    String delRemovedSql = "DELETE FROM questions WHERE quiz_id = ? AND id NOT IN (" + placeholders + ")";
                    try (PreparedStatement dStmt = conn.prepareStatement(delRemovedSql)) {
                        dStmt.setInt(1, quizId);
                        for (int i = 0; i < keptIds.size(); i++) {
                            dStmt.setInt(i + 2, keptIds.get(i));
                        }
                        dStmt.executeUpdate();
                    }
                }

                if (!toInsert.isEmpty()) {
                    insertQuestionsBatch(conn, insertQuestionSql, quizId, toInsert);
                }

                String teacherName = fetchTeacherName(conn, teacherSql, teacherId);

                conn.commit();
                log("updateQuiz(quizId=" + quizId + ") -> Cập nhật '" + title.trim() + "' (" + questions.size() + " câu)");
                return new QuizDTO(quizId, title.trim(), description, teacherName, safeTime, questions.size());
            } catch (SQLException | RemoteException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RemoteException("Lỗi cập nhật bộ đề: " + e.getMessage(), e);
        }
    }

    private void insertQuestionsBatch(Connection conn, String questionSql, int quizId, List<QuestionDTO> questions) throws SQLException {
        try (PreparedStatement qStmt = conn.prepareStatement(questionSql)) {
            for (QuestionDTO q : questions) {
                List<String> opts = q.getOptions();
                if (opts == null || opts.size() < 4) {
                    throw new SQLException("Mỗi câu hỏi phải có đủ 4 đáp án A, B, C, D.");
                }
                int correctIdx = q.getCorrectIndex() != null ? q.getCorrectIndex() : 0;
                qStmt.setInt(1, quizId);
                qStmt.setString(2, q.getContent());
                qStmt.setString(3, opts.get(0));
                qStmt.setString(4, opts.get(1));
                qStmt.setString(5, opts.get(2));
                qStmt.setString(6, opts.get(3));
                qStmt.setInt(7, correctIdx);
                qStmt.addBatch();
            }
            qStmt.executeBatch();
        }
    }

    private String fetchTeacherName(Connection conn, String teacherSql, int teacherId) throws SQLException {
        try (PreparedStatement tStmt = conn.prepareStatement(teacherSql)) {
            tStmt.setInt(1, teacherId);
            try (ResultSet rs = tStmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("full_name");
                }
            }
        }
        return "Giáo viên";
    }

    @Override
    public List<QuizDTO> getQuizzesByTeacher(int teacherId) throws RemoteException {
        String sql = "SELECT q.id, q.title, q.description, u.full_name AS teacher_name, q.time_limit_minutes, " +
                "(SELECT COUNT(*) FROM questions qs WHERE qs.quiz_id = q.id) AS q_count " +
                "FROM quizzes q JOIN users u ON q.teacher_id = u.id " +
                "WHERE q.teacher_id = ? AND q.id NOT IN (SELECT quiz_id FROM archived_quizzes) ORDER BY q.id DESC";

        List<QuizDTO> list = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new QuizDTO(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getString("description"),
                            rs.getString("teacher_name"),
                            rs.getInt("time_limit_minutes"),
                            rs.getInt("q_count")
                    ));
                }
            }
            log("getQuizzesByTeacher(" + teacherId + ") -> " + list.size() + " bộ đề");
            return list;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách bộ đề: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteQuiz(int quizId, int teacherId) throws RemoteException {
        String sql = "INSERT IGNORE INTO archived_quizzes (quiz_id) SELECT id FROM quizzes WHERE id = ? AND teacher_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, quizId);
            stmt.setInt(2, teacherId);
            int affected = stmt.executeUpdate();
            log("deleteQuiz(quizId=" + quizId + ") -> " + (affected > 0));
            return affected > 0;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi xóa bộ đề: " + e.getMessage(), e);
        }
    }

    @Override
    public SessionDTO openExamSession(int quizId, int teacherId) throws RemoteException {
        String quizSql = "SELECT title, time_limit_minutes FROM quizzes WHERE id = ? AND teacher_id = ? AND id NOT IN (SELECT quiz_id FROM archived_quizzes) FOR UPDATE";
        String insertSql = "INSERT INTO exam_sessions (quiz_id, room_pin, is_active) VALUES (?, ?, TRUE)";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            String quizTitle;
            int timeLimit;
            try (PreparedStatement qStmt = conn.prepareStatement(quizSql)) {
                qStmt.setInt(1, quizId);
                qStmt.setInt(2, teacherId);
                try (ResultSet rs = qStmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new RemoteException("Không tìm thấy bộ đề ID=" + quizId);
                    }
                    quizTitle = rs.getString("title");
                    timeLimit = rs.getInt("time_limit_minutes");
                }
            }

            String roomPin = generateUniquePin(conn);
            try (PreparedStatement insStmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                insStmt.setInt(1, quizId);
                insStmt.setString(2, roomPin);
                insStmt.executeUpdate();
                try (ResultSet keys = insStmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        int sessionId = keys.getInt(1);
                        try (PreparedStatement version = conn.prepareStatement("INSERT INTO room_versions (session_id,title,minutes) VALUES (?,?,?)");
                             PreparedStatement copy = conn.prepareStatement("INSERT INTO room_questions SELECT ?,id,content,option_a,option_b,option_c,option_d,correct_index FROM questions WHERE quiz_id=?")) {
                            version.setInt(1, sessionId);
                            version.setString(2, quizTitle);
                            version.setInt(3, timeLimit);
                            version.executeUpdate();
                            copy.setInt(1, sessionId);
                            copy.setInt(2, quizId);
                            if (copy.executeUpdate() == 0) throw new SQLException("Bộ đề chưa có câu hỏi");
                        }
                        conn.commit();
                        log("openExamSession(quizId=" + quizId + ") -> Mở phòng PIN=" + roomPin);
                        return new SessionDTO(sessionId, roomPin, quizTitle, timeLimit, true);
                    }
                }
            }
            throw new RemoteException("Không thể tạo phiên thi mới.");
        } catch (SQLException e) {
            throw new RemoteException("Lỗi mở phòng thi: " + e.getMessage(), e);
        }
    }

    private String generateUniquePin(Connection conn) throws SQLException {
        String checkSql = "SELECT id FROM exam_sessions WHERE room_pin = ?";
        for (int attempt = 0; attempt < 20; attempt++) {
            String pin = String.format("%06d", random.nextInt(1_000_000));
            try (PreparedStatement stmt = conn.prepareStatement(checkSql)) {
                stmt.setString(1, pin);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        return pin;
                    }
                }
            }
        }
        throw new SQLException("Không thể sinh mã PIN duy nhất.");
    }

    @Override
    public boolean canReadRoom(String roomPin, int userId, boolean teacher) throws RemoteException {
        String sql = teacher
                ? "SELECT 1 FROM exam_sessions s JOIN quizzes q ON q.id=s.quiz_id WHERE s.room_pin=? AND q.teacher_id=?"
                : "SELECT 1 FROM exam_sessions s JOIN session_participants p ON p.session_id=s.id WHERE s.room_pin=? AND p.student_id=?";
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin);
            stmt.setInt(2, userId);
            try (ResultSet rs = stmt.executeQuery()) { return rs.next(); }
        } catch (SQLException e) { throw new RemoteException("Lỗi kiểm tra quyền phòng", e); }
    }

    @Override
    public boolean closeExamSession(String roomPin) throws RemoteException {
        String sql = "UPDATE exam_sessions SET is_active = FALSE WHERE room_pin = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin);
            int updated = stmt.executeUpdate();
            log("closeExamSession(PIN=" + roomPin + ") -> " + (updated > 0));
            return updated > 0;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi đóng phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public SessionDTO joinSessionByPin(String roomPin) throws RemoteException {
        String sql = "SELECT s.id, s.room_pin, s.is_active, q.title, q.minutes AS time_limit_minutes " +
                "FROM exam_sessions s JOIN room_versions q ON s.id = q.session_id WHERE s.room_pin = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new RemoteException("Không tìm thấy phòng thi với mã PIN: " + roomPin);
                }
                boolean active = rs.getBoolean("is_active");
                if (!active) {
                    throw new RemoteException("Phòng thi " + roomPin + " đã kết thúc.");
                }
                SessionDTO session = new SessionDTO(
                        rs.getInt("id"),
                        rs.getString("room_pin"),
                        rs.getString("title"),
                        rs.getInt("time_limit_minutes"),
                        true
                );
                log("joinSessionByPin(PIN=" + roomPin + ") -> Tham gia '" + session.getQuizTitle() + "'");
                return session;
            }
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tham gia phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<QuestionDTO> getQuestionsForStudent(String roomPin, int studentId) throws RemoteException {
        String cleanPin = roomPin == null ? "" : roomPin.trim();
        String sessionSql = "SELECT id, quiz_id, is_active FROM exam_sessions WHERE room_pin = ?";
        String dupSql = "SELECT id FROM submissions WHERE session_id = ? AND student_id = ?";
        String trackSql = "INSERT IGNORE INTO session_participants (session_id, student_id, status) VALUES (?, ?, 'IN_PROGRESS')";
        String qSql = "SELECT id, content, option_a, option_b, option_c, option_d FROM room_questions WHERE session_id = ? ORDER BY id ASC";

        List<QuestionDTO> questions = new ArrayList<>();
        try (Connection conn = getConnection()) {
            int sessionId;
            try (PreparedStatement sStmt = conn.prepareStatement(sessionSql)) {
                sStmt.setString(1, cleanPin);
                try (ResultSet rs = sStmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new RemoteException("Phòng thi không tồn tại: " + cleanPin);
                    }
                    if (!rs.getBoolean("is_active")) {
                        throw new RemoteException("Phòng thi " + cleanPin + " đã kết thúc.");
                    }
                    sessionId = rs.getInt("id");
                }
            }

            if (studentId > 0) {
                try (PreparedStatement dStmt = conn.prepareStatement(dupSql)) {
                    dStmt.setInt(1, sessionId);
                    dStmt.setInt(2, studentId);
                    try (ResultSet rs = dStmt.executeQuery()) {
                        if (rs.next()) {
                            throw new RemoteException("Bạn đã hoàn thành bài thi trong phòng này rồi!");
                        }
                    }
                }
                try (PreparedStatement tStmt = conn.prepareStatement(trackSql)) {
                    tStmt.setInt(1, sessionId);
                    tStmt.setInt(2, studentId);
                    tStmt.executeUpdate();
                }
            }

            try (PreparedStatement stmt = conn.prepareStatement(qSql)) {
                stmt.setInt(1, sessionId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        List<String> options = Arrays.asList(
                                rs.getString("option_a"),
                                rs.getString("option_b"),
                                rs.getString("option_c"),
                                rs.getString("option_d")
                        );
                        // Anti-cheat: correctIndex MUST be null when sending questions to students.
                        questions.add(new QuestionDTO(
                                rs.getInt("id"),
                                rs.getString("content"),
                                options,
                                null
                        ));
                    }
                }
            }
            if (questions.isEmpty()) {
                throw new RemoteException("Bộ đề chưa có câu hỏi nào.");
            }
            try (PreparedStatement deadline = conn.prepareStatement(
                    "SELECT TIMESTAMPDIFF(MICROSECOND,NOW(3),TIMESTAMPADD(MINUTE,GREATEST(v.minutes,1),p.joined_at)) DIV 1000 AS remaining " +
                    "FROM session_participants p JOIN room_versions v ON v.session_id=p.session_id WHERE p.session_id=? AND p.student_id=?")) {
                deadline.setInt(1, sessionId);
                deadline.setInt(2, studentId);
                try (ResultSet rs = deadline.executeQuery()) {
                    if (!rs.next()) throw new RemoteException("Không tìm thấy lượt thi.");
                    long remaining = Math.max(0L, rs.getLong("remaining"));
                    for (QuestionDTO q : questions) q.setRemainingMillis(remaining);
                }
            }
            // Shuffle question order for anti-cheat
            Collections.shuffle(questions, new Random(31L * sessionId + studentId));
            log("getQuestionsForStudent(PIN=" + cleanPin + ", studentId=" + studentId + ") -> " + questions.size() + " câu (đã trộn & ẩn đáp án)");
            return questions;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tải câu hỏi: " + e.getMessage(), e);
        }
    }

    @Override
    public ExamResultDTO submitExam(String roomPin, int studentId, Map<Integer, Integer> answers) throws RemoteException {
        String cleanPin = roomPin == null ? "" : roomPin.trim();
        Object roomLock = roomLocks.computeIfAbsent(cleanPin, k -> new Object());

        synchronized (roomLock) {
            String sessionSql = "SELECT s.id, s.quiz_id, s.is_active, q.minutes AS time_limit_minutes " +
                    "FROM exam_sessions s JOIN room_versions q ON s.id = q.session_id WHERE s.room_pin = ?";
            String dupSql = "SELECT id FROM submissions WHERE session_id = ? AND student_id = ?";
            String participantSql = "SELECT joined_at FROM session_participants WHERE session_id = ? AND student_id = ?";
            String keySql = "SELECT id, correct_index FROM room_questions WHERE session_id = ?";
            String insertSubSql = "INSERT INTO submissions (session_id, student_id, score, total_questions, grade_scale_10) VALUES (?, ?, ?, ?, ?)";
            String insertAnsSql = "INSERT INTO room_answers (submission_id, question_id, chosen_index, is_correct) VALUES (?, ?, ?, ?)";
            String markSubmittedSql = "INSERT INTO session_participants (session_id, student_id, status) VALUES (?, ?, 'SUBMITTED') " +
                    "ON DUPLICATE KEY UPDATE status = 'SUBMITTED'";
            String studentSql = "SELECT full_name FROM users WHERE id = ?";

            try (Connection conn = getConnection()) {
                int sessionId;
                boolean isActive;
                int timeLimitMinutes;

                try (PreparedStatement sStmt = conn.prepareStatement(sessionSql)) {
                    sStmt.setString(1, cleanPin);
                    try (ResultSet rs = sStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new RemoteException("Phòng thi không tồn tại: " + cleanPin);
                        }
                        sessionId = rs.getInt("id");
                        isActive = rs.getBoolean("is_active");
                        timeLimitMinutes = rs.getInt("time_limit_minutes");
                    }
                }

                // Server-side room active check
                if (!isActive) {
                    throw new RemoteException("Phòng thi đã kết thúc, không thể nộp bài.");
                }

                try (PreparedStatement dStmt = conn.prepareStatement(dupSql)) {
                    dStmt.setInt(1, sessionId);
                    dStmt.setInt(2, studentId);
                    try (ResultSet rs = dStmt.executeQuery()) {
                        if (rs.next()) {
                            throw new RemoteException("Bạn đã nộp bài trong phòng thi này rồi!");
                        }
                    }
                }

                // Server-side timer validation (with 30s grace period for network latency)
                try (PreparedStatement pStmt = conn.prepareStatement(participantSql)) {
                    pStmt.setInt(1, sessionId);
                    pStmt.setInt(2, studentId);
                    try (ResultSet rs = pStmt.executeQuery()) {
                        if (!rs.next()) throw new RemoteException("Bạn chưa vào thi.");
                        {
                            Timestamp joinedAt = rs.getTimestamp("joined_at");
                            if (joinedAt != null) {
                                long elapsedSec = Duration.between(joinedAt.toInstant(), Instant.now()).getSeconds();
                                long allowedSec = (Math.max(timeLimitMinutes, 1) * 60L) + TIME_GRACE_SECONDS;
                                if (elapsedSec > allowedSec) {
                                    throw new RemoteException("Đã quá thời gian làm bài cho phép (" + timeLimitMinutes + " phút). Server từ chối nộp bài.");
                                }
                            }
                        }
                    }
                }

                Map<Integer, Integer> answerKey = new HashMap<>();
                try (PreparedStatement kStmt = conn.prepareStatement(keySql)) {
                    kStmt.setInt(1, sessionId);
                    try (ResultSet rs = kStmt.executeQuery()) {
                        while (rs.next()) {
                            answerKey.put(rs.getInt("id"), rs.getInt("correct_index"));
                        }
                    }
                }

                Map<Integer, Integer> safeAnswers = answers != null ? answers : Collections.emptyMap();
                int score = 0;
                for (Map.Entry<Integer, Integer> entry : answerKey.entrySet()) {
                    Integer chosen = safeAnswers.get(entry.getKey());
                    if (chosen != null && chosen.equals(entry.getValue())) {
                        score++;
                    }
                }

                int total = answerKey.size();
                double gradeScale10 = total > 0 ? Math.round(((score * 10.0) / total) * 100.0) / 100.0 : 0.0;

                conn.setAutoCommit(false);
                int submissionId;
                try {
                    try (PreparedStatement insStmt = conn.prepareStatement(insertSubSql, Statement.RETURN_GENERATED_KEYS)) {
                        insStmt.setInt(1, sessionId);
                        insStmt.setInt(2, studentId);
                        insStmt.setInt(3, score);
                        insStmt.setInt(4, total);
                        insStmt.setDouble(5, gradeScale10);
                        insStmt.executeUpdate();
                        try (ResultSet keys = insStmt.getGeneratedKeys()) {
                            submissionId = keys.next() ? keys.getInt(1) : 0;
                        }
                    }

                    if (submissionId > 0) {
                        try (PreparedStatement ansStmt = conn.prepareStatement(insertAnsSql)) {
                            for (Map.Entry<Integer, Integer> entry : answerKey.entrySet()) {
                                int qId = entry.getKey();
                                int correctIdx = entry.getValue();
                                Integer chosen = safeAnswers.get(qId);
                                boolean isCorrect = chosen != null && chosen.equals(correctIdx);

                                ansStmt.setInt(1, submissionId);
                                ansStmt.setInt(2, qId);
                                if (chosen != null) {
                                    ansStmt.setInt(3, chosen);
                                } else {
                                    ansStmt.setNull(3, Types.INTEGER);
                                }
                                ansStmt.setBoolean(4, isCorrect);
                                ansStmt.addBatch();
                            }
                            ansStmt.executeBatch();
                        }
                    }

                    try (PreparedStatement mStmt = conn.prepareStatement(markSubmittedSql)) {
                        mStmt.setInt(1, sessionId);
                        mStmt.setInt(2, studentId);
                        mStmt.executeUpdate();
                    }

                    conn.commit();
                } catch (SQLException ex) {
                    conn.rollback();
                    throw ex;
                } finally {
                    conn.setAutoCommit(true);
                }

                String studentName = "Học sinh #" + studentId;
                try (PreparedStatement uStmt = conn.prepareStatement(studentSql)) {
                    uStmt.setInt(1, studentId);
                    try (ResultSet rs = uStmt.executeQuery()) {
                        if (rs.next()) {
                            studentName = rs.getString("full_name");
                        }
                    }
                }

                String submittedAt = LocalTime.now().format(LOG_TIME_FMT);
                log(String.format("submitExam(PIN=%s) -> '%s' đạt %d/%d (%.2f điểm)",
                        cleanPin, studentName, score, total, gradeScale10));
                return new ExamResultDTO(submissionId, studentName, score, total, gradeScale10, submittedAt);
            } catch (SQLException e) {
                throw new RemoteException("Lỗi nộp bài: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public List<ExamResultDTO> getSessionLeaderboard(String roomPin) throws RemoteException {
        String sql = "SELECT sub.id, u.full_name, sub.score, sub.total_questions, sub.grade_scale_10, sub.submitted_at " +
                "FROM submissions sub " +
                "JOIN exam_sessions s ON sub.session_id = s.id " +
                "JOIN users u ON sub.student_id = u.id " +
                "WHERE s.room_pin = ? " +
                "ORDER BY sub.score DESC, sub.submitted_at ASC";

        List<ExamResultDTO> results = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("submitted_at");
                    String timeStr = ts != null ? ts.toLocalDateTime().format(RESULT_TIME_FMT) : "";
                    results.add(new ExamResultDTO(
                            rs.getInt("id"),
                            rs.getString("full_name"),
                            rs.getInt("score"),
                            rs.getInt("total_questions"),
                            rs.getDouble("grade_scale_10"),
                            timeStr
                    ));
                }
            }
            return results;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy bảng xếp hạng: " + e.getMessage(), e);
        }
    }

    @Override
    public List<ParticipantDTO> getSessionParticipants(String roomPin) throws RemoteException {
        String sql = "SELECT p.student_id, u.full_name, p.status, p.joined_at " +
                "FROM session_participants p " +
                "JOIN exam_sessions s ON p.session_id = s.id " +
                "JOIN users u ON p.student_id = u.id " +
                "WHERE s.room_pin = ? " +
                "ORDER BY p.status ASC, p.joined_at ASC";

        List<ParticipantDTO> participants = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("joined_at");
                    String timeStr = ts != null ? ts.toLocalDateTime().format(LOG_TIME_FMT) : "";
                    participants.add(new ParticipantDTO(
                            rs.getInt("student_id"),
                            rs.getString("full_name"),
                            rs.getString("status"),
                            timeStr
                    ));
                }
            }
            return participants;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách thí sinh trong phòng: " + e.getMessage(), e);
        }
    }

    @Override
    public List<QuestionReviewDTO> getSubmissionReview(int submissionId, int studentId) throws RemoteException {
        String checkSql = "SELECT id FROM submissions WHERE id = ? AND student_id = ?";
        String sql = "SELECT q.id, q.content, q.option_a, q.option_b, q.option_c, q.option_d, q.correct_index, " +
                "sa.chosen_index, sa.is_correct " +
                "FROM room_answers sa JOIN submissions sub ON sub.id = sa.submission_id " +
                "JOIN room_questions q ON sa.question_id = q.id AND sub.session_id = q.session_id " +
                "WHERE sa.submission_id = ? " +
                "ORDER BY q.id ASC";

        try (Connection conn = getConnection()) {
            try (PreparedStatement cStmt = conn.prepareStatement(checkSql)) {
                cStmt.setInt(1, submissionId);
                cStmt.setInt(2, studentId);
                try (ResultSet rs = cStmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new RemoteException("Không tìm thấy bài làm hoặc bạn không có quyền xem.");
                    }
                }
            }

            List<QuestionReviewDTO> reviews = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setInt(1, submissionId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        List<String> opts = Arrays.asList(
                                rs.getString("option_a"),
                                rs.getString("option_b"),
                                rs.getString("option_c"),
                                rs.getString("option_d")
                        );
                        Object rawChosen = rs.getObject("chosen_index");
                        Integer chosen = rawChosen != null ? ((Number) rawChosen).intValue() : null;
                        reviews.add(new QuestionReviewDTO(
                                rs.getInt("id"),
                                rs.getString("content"),
                                opts,
                                chosen,
                                rs.getInt("correct_index"),
                                rs.getBoolean("is_correct")
                        ));
                    }
                }
            }
            return reviews;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy chi tiết bài làm: " + e.getMessage(), e);
        }
    }

    @Override
    public List<ExamResultDTO> getStudentHistory(int studentId) throws RemoteException {
        String sql = "SELECT sub.id, q.title, sub.score, sub.total_questions, sub.grade_scale_10, sub.submitted_at " +
                "FROM submissions sub " +
                "JOIN exam_sessions s ON sub.session_id = s.id " +
                "JOIN room_versions q ON s.id = q.session_id " +
                "WHERE sub.student_id = ? " +
                "ORDER BY sub.submitted_at DESC";

        List<ExamResultDTO> history = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("submitted_at");
                    String timeStr = ts != null ? ts.toLocalDateTime().format(RESULT_TIME_FMT) : "";
                    history.add(new ExamResultDTO(
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getInt("score"),
                            rs.getInt("total_questions"),
                            rs.getDouble("grade_scale_10"),
                            timeStr
                    ));
                }
            }
            log("getStudentHistory(studentId=" + studentId + ") -> " + history.size() + " bài thi");
            return history;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy lịch sử thi: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean ping() throws RemoteException {
        return true;
    }
}
