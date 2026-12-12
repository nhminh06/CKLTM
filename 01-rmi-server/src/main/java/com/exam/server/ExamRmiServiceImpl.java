package com.exam.server;

import com.exam.rmi.*;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class ExamRmiServiceImpl extends UnicastRemoteObject implements ExamRmiService {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter LOG_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter RESULT_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM");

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

    private List<Integer> parseIndices(String raw) {
        if (raw == null || raw.trim().isEmpty()) return Collections.emptyList();
        List<Integer> list = new ArrayList<>();
        for (String part : raw.split(",")) {
            try {
                list.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        Collections.sort(list);
        return list;
    }

    private String joinIndices(List<Integer> indices) {
        if (indices == null || indices.isEmpty()) return "";
        return indices.stream()
                .distinct()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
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
                insertStmt.setString(2, cleanPass);
                insertStmt.setString(3, cleanName);
                insertStmt.setString(4, cleanRole);
                insertStmt.executeUpdate();

                try (ResultSet keys = insertStmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        log("register() -> '" + cleanUser + "' (" + cleanRole + ")");
                        return new UserDTO(keys.getInt(1), cleanUser, cleanName, cleanRole);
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

        String sql = "SELECT id, username, full_name, role FROM users WHERE username = ? AND password = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, cleanUser);
            stmt.setString(2, cleanPass);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    UserDTO user = new UserDTO(
                            rs.getInt("id"),
                            rs.getString("username"),
                            rs.getString("full_name"),
                            rs.getString("role")
                    );
                    log("login() -> '" + user.getUsername() + "' (" + user.getRole() + ")");
                    return user;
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
                        if (!keys.next()) throw new SQLException("Không lấy được ID bộ đề mới.");
                        quizId = keys.getInt(1);
                    }
                }

                insertQuestionsBatch(conn, quizId, questions);
                String teacherName = getUserFullName(conn, teacherId, "Giáo viên");
                conn.commit();

                log("createQuiz() -> '" + title.trim() + "' (" + questions.size() + " câu)");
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

    private void insertQuestionsBatch(Connection conn, int quizId, List<QuestionDTO> questions) throws SQLException {
        String questionSql = "INSERT INTO questions (quiz_id, content, option_a, option_b, option_c, option_d, " +
                "correct_index, question_type, correct_indices, time_limit_seconds, explanation) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement qStmt = conn.prepareStatement(questionSql)) {
            for (QuestionDTO q : questions) {
                List<String> opts = q.getOptions();
                if (opts == null || opts.size() < 4) {
                    throw new SQLException("Mỗi câu hỏi phải có đủ 4 đáp án A, B, C, D.");
                }
                List<Integer> correctList = q.getCorrectIndices();
                if (correctList == null || correctList.isEmpty()) {
                    correctList = List.of(q.getCorrectIndex() != null ? q.getCorrectIndex() : 0);
                }
                String qType = correctList.size() > 1 || "MULTIPLE".equalsIgnoreCase(q.getQuestionType())
                        ? "MULTIPLE" : "SINGLE";
                int firstCorrect = correctList.get(0);
                int timeSec = q.getTimeLimitSeconds() > 0 ? q.getTimeLimitSeconds() : 30;

                qStmt.setInt(1, quizId);
                qStmt.setString(2, q.getContent());
                qStmt.setString(3, opts.get(0));
                qStmt.setString(4, opts.get(1));
                qStmt.setString(5, opts.get(2));
                qStmt.setString(6, opts.get(3));
                qStmt.setInt(7, firstCorrect);
                qStmt.setString(8, qType);
                qStmt.setString(9, joinIndices(correctList));
                qStmt.setInt(10, timeSec);
                qStmt.setString(11, q.getExplanation() != null ? q.getExplanation().trim() : "");
                qStmt.addBatch();
            }
            qStmt.executeBatch();
        }
    }

    @Override
    public QuizDetailDTO getQuizDetail(int quizId, int teacherId) throws RemoteException {
        String quizSql = "SELECT q.id, q.title, q.description, u.full_name AS teacher_name, q.time_limit_minutes " +
                "FROM quizzes q JOIN users u ON q.teacher_id = u.id WHERE q.id = ? AND q.teacher_id = ?";
        String qSql = "SELECT id, content, option_a, option_b, option_c, option_d, correct_index, question_type, correct_indices, time_limit_seconds, explanation " +
                "FROM questions WHERE quiz_id = ? ORDER BY id ASC";

        try (Connection conn = getConnection()) {
            QuizDTO quiz;
            try (PreparedStatement stmt = conn.prepareStatement(quizSql)) {
                stmt.setInt(1, quizId);
                stmt.setInt(2, teacherId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        throw new RemoteException("Không tìm thấy bộ đề hoặc bạn không có quyền sửa.");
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
            try (PreparedStatement qStmt = conn.prepareStatement(qSql)) {
                qStmt.setInt(1, quizId);
                try (ResultSet rs = qStmt.executeQuery()) {
                    while (rs.next()) {
                        List<String> opts = Arrays.asList(
                                rs.getString("option_a"),
                                rs.getString("option_b"),
                                rs.getString("option_c"),
                                rs.getString("option_d")
                        );
                        List<Integer> cIndices = parseIndices(rs.getString("correct_indices"));
                        if (cIndices.isEmpty()) cIndices = List.of(rs.getInt("correct_index"));
                        questions.add(new QuestionDTO(
                                rs.getInt("id"),
                                rs.getString("content"),
                                opts,
                                cIndices.get(0),
                                rs.getString("question_type"),
                                cIndices,
                                rs.getInt("time_limit_seconds"),
                                rs.getString("explanation")
                        ));
                    }
                }
            }
            quiz.setQuestionCount(questions.size());
            return new QuizDetailDTO(quiz, questions);
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tải chi tiết bộ đề: " + e.getMessage(), e);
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
        String updateSql = "UPDATE quizzes SET title = ?, description = ?, time_limit_minutes = ? WHERE id = ? AND teacher_id = ?";
        String deleteQSql = "DELETE FROM questions WHERE quiz_id = ?";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement uStmt = conn.prepareStatement(updateSql)) {
                    uStmt.setString(1, title.trim());
                    uStmt.setString(2, description != null ? description.trim() : "");
                    uStmt.setInt(3, safeTime);
                    uStmt.setInt(4, quizId);
                    uStmt.setInt(5, teacherId);
                    if (uStmt.executeUpdate() == 0) {
                        throw new RemoteException("Không tìm thấy bộ đề để cập nhật.");
                    }
                }

                try (PreparedStatement dStmt = conn.prepareStatement(deleteQSql)) {
                    dStmt.setInt(1, quizId);
                    dStmt.executeUpdate();
                }

                insertQuestionsBatch(conn, quizId, questions);
                String teacherName = getUserFullName(conn, teacherId, "Giáo viên");
                conn.commit();

                log("updateQuiz(id=" + quizId + ") -> Cập nhật " + questions.size() + " câu");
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

    @Override
    public QuizDTO duplicateQuiz(int quizId, int teacherId) throws RemoteException {
        QuizDetailDTO detail = getQuizDetail(quizId, teacherId);
        QuizDTO orig = detail.getQuiz();
        String copyTitle = orig.getTitle() + " (Bản sao)";
        return createQuiz(teacherId, copyTitle, orig.getDescription(), orig.getTimeLimitMinutes(), detail.getQuestions());
    }

    @Override
    public List<QuizDTO> getQuizzesByTeacher(int teacherId) throws RemoteException {
        String sql = "SELECT q.id, q.title, q.description, u.full_name AS teacher_name, q.time_limit_minutes, " +
                "(SELECT COUNT(*) FROM questions qs WHERE qs.quiz_id = q.id) AS q_count " +
                "FROM quizzes q JOIN users u ON q.teacher_id = u.id " +
                "WHERE q.teacher_id = ? ORDER BY q.id DESC";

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
            return list;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy danh sách bộ đề: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteQuiz(int quizId, int teacherId) throws RemoteException {
        String sql = "DELETE FROM quizzes WHERE id = ? AND teacher_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, quizId);
            stmt.setInt(2, teacherId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi xóa bộ đề: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean canReadRoom(String roomPin, int userId, boolean teacher) throws RemoteException {
        return true;
    }

    @Override
    public SessionDTO openExamSession(int quizId, int teacherId) throws RemoteException {
        String quizSql = "SELECT title, time_limit_minutes FROM quizzes WHERE id = ?";
        String insertSql = "INSERT INTO exam_sessions (quiz_id, room_pin, is_active, status, shuffle_questions, shuffle_options, show_answers) " +
                "VALUES (?, ?, TRUE, 'WAITING', FALSE, FALSE, TRUE)";

        try (Connection conn = getConnection()) {
            String quizTitle;
            int timeLimit;
            try (PreparedStatement qStmt = conn.prepareStatement(quizSql)) {
                qStmt.setInt(1, quizId);
                try (ResultSet rs = qStmt.executeQuery()) {
                    if (!rs.next()) throw new RemoteException("Không tìm thấy bộ đề ID=" + quizId);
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
                        log("openExamSession(quizId=" + quizId + ") -> Mở phòng chờ PIN=" + roomPin);
                        return new SessionDTO(keys.getInt(1), roomPin, quizTitle, timeLimit, true, "WAITING", false, false, true);
                    }
                }
            }
            throw new RemoteException("Không thể tạo phòng thi.");
        } catch (SQLException e) {
            throw new RemoteException("Lỗi mở phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public SessionDTO startExamSession(String roomPin, boolean shuffleQuestions, boolean shuffleOptions, boolean showAnswers) throws RemoteException {
        String updateSql = "UPDATE exam_sessions SET status = 'PLAYING', shuffle_questions = ?, shuffle_options = ?, show_answers = ? WHERE room_pin = ? AND is_active = TRUE";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(updateSql)) {
            stmt.setBoolean(1, shuffleQuestions);
            stmt.setBoolean(2, shuffleOptions);
            stmt.setBoolean(3, showAnswers);
            stmt.setString(4, roomPin == null ? "" : roomPin.trim());
            if (stmt.executeUpdate() == 0) {
                throw new RemoteException("Không tìm thấy phòng thi đang hoạt động: " + roomPin);
            }
            log("startExamSession(PIN=" + roomPin + ") -> BẮT ĐẦU (shuffleQ=" + shuffleQuestions + ", shuffleOpt=" + shuffleOptions + ", showAns=" + showAnswers + ")");
            return getSessionByPinInternal(conn, roomPin);
        } catch (SQLException e) {
            throw new RemoteException("Lỗi bắt đầu phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean closeExamSession(String roomPin) throws RemoteException {
        String sql = "UPDATE exam_sessions SET is_active = FALSE, status = 'FINISHED' WHERE room_pin = ?";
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
    public SessionDTO joinSessionByPin(String roomPin, int studentId) throws RemoteException {
        String cleanPin = roomPin == null ? "" : roomPin.trim();
        try (Connection conn = getConnection()) {
            SessionDTO session = getSessionByPinInternal(conn, cleanPin);
            if (!session.isActive() || "FINISHED".equals(session.getStatus())) {
                throw new RemoteException("Phòng thi " + cleanPin + " đã kết thúc.");
            }

            String countSql = "SELECT COUNT(*) FROM questions qs JOIN exam_sessions s ON qs.quiz_id = s.quiz_id WHERE s.id = ?";
            int totalQ = 0;
            try (PreparedStatement cStmt = conn.prepareStatement(countSql)) {
                cStmt.setInt(1, session.getSessionId());
                try (ResultSet rs = cStmt.executeQuery()) {
                    if (rs.next()) totalQ = rs.getInt(1);
                }
            }

            String studentName = getUserFullName(conn, studentId, "Thí sinh #" + studentId);
            String partSql = "INSERT IGNORE INTO session_participants (session_id, student_id, student_name, total_questions) VALUES (?, ?, ?, ?)";
            try (PreparedStatement pStmt = conn.prepareStatement(partSql)) {
                pStmt.setInt(1, session.getSessionId());
                pStmt.setInt(2, studentId);
                pStmt.setString(3, studentName);
                pStmt.setInt(4, totalQ);
                pStmt.executeUpdate();
            }

            log("joinSessionByPin(PIN=" + cleanPin + ") -> '" + studentName + "' đã vào sảnh chờ");
            return session;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tham gia phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public SessionStatusDTO getSessionStatus(String roomPin) throws RemoteException {
        try (Connection conn = getConnection()) {
            SessionDTO session = getSessionByPinInternal(conn, roomPin);
            List<ParticipantDTO> participants = getParticipantsInternal(conn, session.getSessionId());
            return new SessionStatusDTO(session, participants);
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy trạng thái phòng: " + e.getMessage(), e);
        }
    }

    @Override
    public List<QuestionDTO> getQuestionsForStudent(String roomPin) throws RemoteException {
        String sql = "SELECT qs.id, qs.content, qs.option_a, qs.option_b, qs.option_c, qs.option_d, " +
                "qs.question_type, qs.time_limit_seconds, s.shuffle_questions " +
                "FROM questions qs " +
                "JOIN exam_sessions s ON qs.quiz_id = s.quiz_id " +
                "WHERE s.room_pin = ? AND s.is_active = TRUE ORDER BY qs.id ASC";

        List<QuestionDTO> questions = new ArrayList<>();
        boolean shuffleQ = false;
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    shuffleQ = rs.getBoolean("shuffle_questions");
                    List<String> options = Arrays.asList(
                            rs.getString("option_a"),
                            rs.getString("option_b"),
                            rs.getString("option_c"),
                            rs.getString("option_d")
                    );
                    questions.add(new QuestionDTO(
                            rs.getInt("id"),
                            rs.getString("content"),
                            options,
                            null,
                            rs.getString("question_type"),
                            null,
                            rs.getInt("time_limit_seconds"),
                            null
                    ));
                }
            }
            if (questions.isEmpty()) {
                throw new RemoteException("Phòng thi không tồn tại hoặc đã đóng.");
            }
            if (shuffleQ) {
                Collections.shuffle(questions);
            }
            log("getQuestionsForStudent(PIN=" + roomPin + ") -> " + questions.size() + " câu (shuffle=" + shuffleQ + ")");
            return questions;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tải câu hỏi: " + e.getMessage(), e);
        }
    }

    @Override
    public AnswerFeedbackDTO submitQuestionAnswer(String roomPin, int studentId, int questionId,
                                                  List<Integer> selectedIndices, int timeSpentMs, boolean isRedemption) throws RemoteException {
        String cleanPin = roomPin == null ? "" : roomPin.trim();
        Object lock = roomLocks.computeIfAbsent(cleanPin + ":" + studentId, k -> new Object());

        synchronized (lock) {
            try (Connection conn = getConnection()) {
                SessionDTO session = getSessionByPinInternal(conn, cleanPin);

                String qSql = "SELECT correct_index, correct_indices, time_limit_seconds, explanation FROM questions WHERE id = ?";
                List<Integer> correctList;
                int timeLimitSec;
                String explanation;
                try (PreparedStatement qStmt = conn.prepareStatement(qSql)) {
                    qStmt.setInt(1, questionId);
                    try (ResultSet rs = qStmt.executeQuery()) {
                        if (!rs.next()) throw new RemoteException("Không tìm thấy câu hỏi ID=" + questionId);
                        correctList = parseIndices(rs.getString("correct_indices"));
                        if (correctList.isEmpty()) correctList = List.of(rs.getInt("correct_index"));
                        timeLimitSec = Math.max(5, rs.getInt("time_limit_seconds"));
                        explanation = rs.getString("explanation");
                    }
                }

                List<Integer> cleanSelected = selectedIndices != null
                        ? selectedIndices.stream().distinct().sorted().collect(Collectors.toList())
                        : Collections.emptyList();
                boolean isCorrect = cleanSelected.equals(correctList);

                // Read current participant stats
                int currentScore = 0;
                int totalGamePoints = 0;
                int currentStreak = 0;
                int maxStreak = 0;
                int answeredCount = 0;
                String partQuery = "SELECT score, game_points, current_streak, max_streak, answered_count FROM session_participants WHERE session_id = ? AND student_id = ?";
                try (PreparedStatement pStmt = conn.prepareStatement(partQuery)) {
                    pStmt.setInt(1, session.getSessionId());
                    pStmt.setInt(2, studentId);
                    try (ResultSet rs = pStmt.executeQuery()) {
                        if (rs.next()) {
                            currentScore = rs.getInt("score");
                            totalGamePoints = rs.getInt("game_points");
                            currentStreak = rs.getInt("current_streak");
                            maxStreak = rs.getInt("max_streak");
                            answeredCount = rs.getInt("answered_count");
                        }
                    }
                }

                int pointsEarned = 0;
                if (isRedemption) {
                    if (isCorrect) {
                        pointsEarned = 300;
                        currentScore += 1;
                        totalGamePoints += pointsEarned;
                    }
                    String updateResp = "UPDATE question_responses SET selected_indices = ?, is_correct = ?, points_earned = points_earned + ?, is_redeemed = TRUE " +
                            "WHERE session_id = ? AND student_id = ? AND question_id = ?";
                    try (PreparedStatement rStmt = conn.prepareStatement(updateResp)) {
                        rStmt.setString(1, joinIndices(cleanSelected));
                        rStmt.setBoolean(2, isCorrect);
                        rStmt.setInt(3, pointsEarned);
                        rStmt.setInt(4, session.getSessionId());
                        rStmt.setInt(5, studentId);
                        rStmt.setInt(6, questionId);
                        rStmt.executeUpdate();
                    }
                } else {
                    if (isCorrect) {
                        double maxMs = timeLimitSec * 1000.0;
                        double ratio = Math.max(0.0, Math.min(1.0, 1.0 - (timeSpentMs / maxMs)));
                        int speedBonus = (int) Math.round(400.0 * ratio);
                        currentStreak += 1;
                        if (currentStreak > maxStreak) maxStreak = currentStreak;
                        int streakBonus = currentStreak >= 2 ? Math.min(300, (currentStreak - 1) * 50) : 0;
                        pointsEarned = 600 + speedBonus + streakBonus;
                        currentScore += 1;
                        totalGamePoints += pointsEarned;
                    } else {
                        currentStreak = 0;
                    }
                    answeredCount += 1;

                    String upsertResp = "INSERT INTO question_responses (session_id, student_id, question_id, selected_indices, is_correct, points_earned, response_time_ms) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?) " +
                            "ON DUPLICATE KEY UPDATE selected_indices = VALUES(selected_indices), is_correct = VALUES(is_correct), points_earned = VALUES(points_earned), response_time_ms = VALUES(response_time_ms)";
                    try (PreparedStatement rStmt = conn.prepareStatement(upsertResp)) {
                        rStmt.setInt(1, session.getSessionId());
                        rStmt.setInt(2, studentId);
                        rStmt.setInt(3, questionId);
                        rStmt.setString(4, joinIndices(cleanSelected));
                        rStmt.setBoolean(5, isCorrect);
                        rStmt.setInt(6, pointsEarned);
                        rStmt.setInt(7, Math.max(0, timeSpentMs));
                        rStmt.executeUpdate();
                    }
                }

                String updatePart = "UPDATE session_participants SET score = ?, game_points = ?, current_streak = ?, max_streak = ?, answered_count = ? " +
                        "WHERE session_id = ? AND student_id = ?";
                try (PreparedStatement upStmt = conn.prepareStatement(updatePart)) {
                    upStmt.setInt(1, currentScore);
                    upStmt.setInt(2, totalGamePoints);
                    upStmt.setInt(3, currentStreak);
                    upStmt.setInt(4, maxStreak);
                    upStmt.setInt(5, answeredCount);
                    upStmt.setInt(6, session.getSessionId());
                    upStmt.setInt(7, studentId);
                    upStmt.executeUpdate();
                }

                List<Integer> returnedCorrect = session.isShowAnswers() ? correctList : Collections.emptyList();
                String returnedExp = session.isShowAnswers() ? (explanation != null ? explanation : "") : "";

                return new AnswerFeedbackDTO(
                        isCorrect,
                        returnedCorrect,
                        returnedExp,
                        pointsEarned,
                        totalGamePoints,
                        currentStreak,
                        maxStreak,
                        currentScore
                );
            } catch (SQLException e) {
                throw new RemoteException("Lỗi lưu câu trả lời: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public ExamResultDTO submitExam(String roomPin, int studentId, Map<Integer, Integer> answers) throws RemoteException {
        String cleanPin = roomPin == null ? "" : roomPin.trim();
        Object roomLock = roomLocks.computeIfAbsent(cleanPin, k -> new Object());

        synchronized (roomLock) {
            String dupSql = "SELECT id FROM submissions WHERE session_id = ? AND student_id = ?";
            String partSql = "SELECT student_name, score, total_questions, game_points, max_streak, answered_count FROM session_participants WHERE session_id = ? AND student_id = ?";
            String insertSql = "INSERT INTO submissions (session_id, student_id, score, total_questions, grade_scale_10, game_points, max_streak) VALUES (?, ?, ?, ?, ?, ?, ?)";

            try (Connection conn = getConnection()) {
                SessionDTO session = getSessionByPinInternal(conn, cleanPin);

                try (PreparedStatement dStmt = conn.prepareStatement(dupSql)) {
                    dStmt.setInt(1, session.getSessionId());
                    dStmt.setInt(2, studentId);
                    try (ResultSet rs = dStmt.executeQuery()) {
                        if (rs.next()) {
                            throw new RemoteException("Bạn đã nộp bài trong phòng thi này rồi!");
                        }
                    }
                }

                String studentName = getUserFullName(conn, studentId, "Học sinh #" + studentId);
                int score = 0;
                int total = 0;
                int gamePoints = 0;
                int maxStreak = 0;
                int answeredCount = 0;

                try (PreparedStatement pStmt = conn.prepareStatement(partSql)) {
                    pStmt.setInt(1, session.getSessionId());
                    pStmt.setInt(2, studentId);
                    try (ResultSet rs = pStmt.executeQuery()) {
                        if (rs.next()) {
                            studentName = rs.getString("student_name");
                            score = rs.getInt("score");
                            total = rs.getInt("total_questions");
                            gamePoints = rs.getInt("game_points");
                            maxStreak = rs.getInt("max_streak");
                            answeredCount = rs.getInt("answered_count");
                        }
                    }
                }

                if (total == 0 || (answeredCount == 0 && answers != null && !answers.isEmpty())) {
                    Map<Integer, Integer> keyMap = new HashMap<>();
                    String keySql = "SELECT qs.id, qs.correct_index FROM questions qs JOIN exam_sessions s ON qs.quiz_id = s.quiz_id WHERE s.id = ?";
                    try (PreparedStatement kStmt = conn.prepareStatement(keySql)) {
                        kStmt.setInt(1, session.getSessionId());
                        try (ResultSet rs = kStmt.executeQuery()) {
                            while (rs.next()) {
                                keyMap.put(rs.getInt("id"), rs.getInt("correct_index"));
                            }
                        }
                    }
                    total = keyMap.size();
                    if (answers != null) {
                        score = 0;
                        for (Map.Entry<Integer, Integer> entry : keyMap.entrySet()) {
                            if (entry.getValue().equals(answers.get(entry.getKey()))) {
                                score++;
                            }
                        }
                        gamePoints = score * 600;
                    }
                }

                double gradeScale10 = total > 0 ? Math.round(((score * 10.0) / total) * 100.0) / 100.0 : 0.0;

                try (PreparedStatement insStmt = conn.prepareStatement(insertSql)) {
                    insStmt.setInt(1, session.getSessionId());
                    insStmt.setInt(2, studentId);
                    insStmt.setInt(3, score);
                    insStmt.setInt(4, total);
                    insStmt.setDouble(5, gradeScale10);
                    insStmt.setInt(6, gamePoints);
                    insStmt.setInt(7, maxStreak);
                    insStmt.executeUpdate();
                }

                String submittedAt = LocalTime.now().format(LOG_TIME_FMT);
                log(String.format("submitExam(PIN=%s) -> '%s' đạt %d/%d (%.2f điểm, %d gamePts, streak %d)",
                        cleanPin, studentName, score, total, gradeScale10, gamePoints, maxStreak));
                return new ExamResultDTO(studentName, score, total, gradeScale10, submittedAt, gamePoints, maxStreak);
            } catch (SQLException e) {
                throw new RemoteException("Lỗi nộp bài: " + e.getMessage(), e);
            }
        }
    }

    @Override
    public List<ExamResultDTO> getSessionLeaderboard(String roomPin) throws RemoteException {
        String sql = "SELECT p.student_name, p.score, p.total_questions, p.game_points, p.max_streak, p.joined_at " +
                "FROM session_participants p " +
                "JOIN exam_sessions s ON p.session_id = s.id " +
                "WHERE s.room_pin = ? " +
                "ORDER BY p.game_points DESC, p.score DESC, p.joined_at ASC";

        List<ExamResultDTO> results = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int score = rs.getInt("score");
                    int total = rs.getInt("total_questions");
                    double grade = total > 0 ? Math.round(((score * 10.0) / total) * 100.0) / 100.0 : 0.0;
                    Timestamp ts = rs.getTimestamp("joined_at");
                    String timeStr = ts != null ? ts.toLocalDateTime().format(RESULT_TIME_FMT) : "";
                    results.add(new ExamResultDTO(
                            rs.getString("student_name"),
                            score,
                            total,
                            grade,
                            timeStr,
                            rs.getInt("game_points"),
                            rs.getInt("max_streak")
                    ));
                }
            }
            return results;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy bảng xếp hạng: " + e.getMessage(), e);
        }
    }

    @Override
    public SessionAnalyticsDTO getSessionAnalytics(String roomPin) throws RemoteException {
        try (Connection conn = getConnection()) {
            SessionDTO session = getSessionByPinInternal(conn, roomPin);
            List<ExamResultDTO> leaderboard = getSessionLeaderboard(roomPin);

            String accSql = "SELECT COUNT(*) AS total_resp, SUM(CASE WHEN is_correct = 1 THEN 1 ELSE 0 END) AS correct_resp " +
                    "FROM question_responses WHERE session_id = ?";
            double accuracy = 0.0;
            try (PreparedStatement aStmt = conn.prepareStatement(accSql)) {
                aStmt.setInt(1, session.getSessionId());
                try (ResultSet rs = aStmt.executeQuery()) {
                    if (rs.next()) {
                        int totalResp = rs.getInt("total_resp");
                        int correctResp = rs.getInt("correct_resp");
                        if (totalResp > 0) {
                            accuracy = Math.round(((correctResp * 100.0) / totalResp) * 10.0) / 10.0;
                        }
                    }
                }
            }

            String toughSql = "SELECT q.content, COUNT(*) AS total_cnt, " +
                    "SUM(CASE WHEN r.is_correct = 0 THEN 1 ELSE 0 END) AS wrong_cnt " +
                    "FROM question_responses r JOIN questions q ON r.question_id = q.id " +
                    "WHERE r.session_id = ? GROUP BY q.id, q.content " +
                    "ORDER BY (SUM(CASE WHEN r.is_correct = 0 THEN 1 ELSE 0 END) / COUNT(*)) DESC LIMIT 1";
            String toughContent = "Chưa có dữ liệu trả lời";
            double toughWrongRate = 0.0;
            try (PreparedStatement tStmt = conn.prepareStatement(toughSql)) {
                tStmt.setInt(1, session.getSessionId());
                try (ResultSet rs = tStmt.executeQuery()) {
                    if (rs.next()) {
                        toughContent = rs.getString("content");
                        int totalCnt = rs.getInt("total_cnt");
                        int wrongCnt = rs.getInt("wrong_cnt");
                        if (totalCnt > 0) {
                            toughWrongRate = Math.round(((wrongCnt * 100.0) / totalCnt) * 10.0) / 10.0;
                        }
                    }
                }
            }

            return new SessionAnalyticsDTO(
                    session.getRoomPin(),
                    session.getQuizTitle(),
                    leaderboard.size(),
                    accuracy,
                    toughContent,
                    toughWrongRate,
                    leaderboard
            );
        } catch (SQLException e) {
            throw new RemoteException("Lỗi thống kê phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<QuestionReviewDTO> getStudentReview(String roomPin, int studentId) throws RemoteException {
        String sql = "SELECT q.id, q.content, q.option_a, q.option_b, q.option_c, q.option_d, q.question_type, " +
                  "q.correct_index, q.correct_indices, q.explanation, r.selected_indices, r.is_correct, " +
                  "(r.question_id IS NOT NULL) AS was_answered " +
                "FROM questions q " +
                "JOIN exam_sessions s ON q.quiz_id = s.quiz_id " +
                "LEFT JOIN question_responses r ON r.question_id = q.id AND r.session_id = s.id AND r.student_id = ? " +
                "WHERE s.room_pin = ? ORDER BY q.id ASC";

        List<QuestionReviewDTO> reviews = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, studentId);
            stmt.setString(2, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    List<String> opts = Arrays.asList(
                            rs.getString("option_a"),
                            rs.getString("option_b"),
                            rs.getString("option_c"),
                            rs.getString("option_d")
                    );
                    List<Integer> correctList = parseIndices(rs.getString("correct_indices"));
                    if (correctList.isEmpty()) correctList = List.of(rs.getInt("correct_index"));
                    List<Integer> selectedList = parseIndices(rs.getString("selected_indices"));
                    boolean isCorrect = rs.getBoolean("is_correct");
                    reviews.add(new QuestionReviewDTO(
                            rs.getInt("id"),
                            rs.getString("content"),
                            opts,
                            rs.getString("question_type"),
                            selectedList,
                            correctList,
                            isCorrect,
                              rs.getBoolean("was_answered"),
                            rs.getString("explanation")
                    ));
                }
            }
            return reviews;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi tải bài làm chi tiết: " + e.getMessage(), e);
        }
    }

    @Override
    public List<ExamResultDTO> getStudentHistory(int studentId) throws RemoteException {
        String sql = "SELECT q.title, s.room_pin, sub.score, sub.total_questions, sub.grade_scale_10, sub.submitted_at, sub.game_points, sub.max_streak " +
                "FROM submissions sub " +
                "JOIN exam_sessions s ON sub.session_id = s.id " +
                "JOIN quizzes q ON s.quiz_id = q.id " +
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
                            rs.getString("title"),
                            rs.getInt("score"),
                            rs.getInt("total_questions"),
                            rs.getDouble("grade_scale_10"),
                            timeStr,
                            rs.getInt("game_points"),
                            rs.getInt("max_streak"),
                            rs.getString("room_pin")
                    ));
                }
            }
            return history;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy lịch sử thi: " + e.getMessage(), e);
        }
    }

    @Override
    public List<TeacherSessionHistoryDTO> getTeacherSessionHistory(int teacherId) throws RemoteException {
        String sql = "SELECT s.id, s.room_pin, q.title, " +
                "CASE WHEN s.is_active = FALSE OR s.status = 'FINISHED' THEN 'FINISHED' ELSE s.status END AS status, " +
                "s.created_at, " +
                "COUNT(DISTINCT p.student_id) AS participant_count, " +
                "COUNT(DISTINCT sub.student_id) AS completed_count " +
                "FROM exam_sessions s " +
                "JOIN quizzes q ON q.id = s.quiz_id " +
                "LEFT JOIN session_participants p ON p.session_id = s.id " +
                "LEFT JOIN submissions sub ON sub.session_id = s.id " +
                  "WHERE q.teacher_id = ? AND (s.is_active = FALSE OR s.status = 'FINISHED') " +
                "GROUP BY s.id, s.room_pin, q.title, s.status, s.is_active, s.created_at " +
                "ORDER BY s.created_at DESC, s.id DESC";

        List<TeacherSessionHistoryDTO> history = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, teacherId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Timestamp createdAt = rs.getTimestamp("created_at");
                    String createdAtText = createdAt != null
                            ? createdAt.toLocalDateTime().format(DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy"))
                            : "";
                    history.add(new TeacherSessionHistoryDTO(
                            rs.getInt("id"),
                            rs.getString("room_pin"),
                            rs.getString("title"),
                            rs.getString("status"),
                            createdAtText,
                            rs.getInt("participant_count"),
                            rs.getInt("completed_count")
                    ));
                }
            }
            return history;
        } catch (SQLException e) {
            throw new RemoteException("Lỗi lấy lịch sử phòng thi: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean ping() throws RemoteException {
        return true;
    }

    private SessionDTO getSessionByPinInternal(Connection conn, String roomPin) throws SQLException, RemoteException {
        String sql = "SELECT s.id, s.room_pin, s.is_active, s.status, s.shuffle_questions, s.shuffle_options, s.show_answers, " +
                "q.title, q.time_limit_minutes " +
                "FROM exam_sessions s JOIN quizzes q ON s.quiz_id = q.id WHERE s.room_pin = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, roomPin == null ? "" : roomPin.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new RemoteException("Không tìm thấy phòng thi với mã PIN: " + roomPin);
                }
                return new SessionDTO(
                        rs.getInt("id"),
                        rs.getString("room_pin"),
                        rs.getString("title"),
                        rs.getInt("time_limit_minutes"),
                        rs.getBoolean("is_active"),
                        rs.getString("status"),
                        rs.getBoolean("shuffle_questions"),
                        rs.getBoolean("shuffle_options"),
                        rs.getBoolean("show_answers")
                );
            }
        }
    }

    private List<ParticipantDTO> getParticipantsInternal(Connection conn, int sessionId) throws SQLException {
        String sql = "SELECT student_id, student_name, score, total_questions, game_points, current_streak, max_streak, answered_count " +
                "FROM session_participants WHERE session_id = ? ORDER BY game_points DESC, score DESC, joined_at ASC";
        List<ParticipantDTO> list = new ArrayList<>();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, sessionId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new ParticipantDTO(
                            rs.getInt("student_id"),
                            rs.getString("student_name"),
                            rs.getInt("score"),
                            rs.getInt("total_questions"),
                            rs.getInt("game_points"),
                            rs.getInt("current_streak"),
                            rs.getInt("max_streak"),
                            rs.getInt("answered_count")
                    ));
                }
            }
        }
        return list;
    }

    private String getUserFullName(Connection conn, int userId, String fallback) throws SQLException {
        String sql = "SELECT full_name FROM users WHERE id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getString("full_name");
            }
        }
        return fallback;
    }

    private String generateUniquePin(Connection conn) throws SQLException {
        String checkSql = "SELECT id FROM exam_sessions WHERE room_pin = ?";
        for (int attempt = 0; attempt < 20; attempt++) {
            String pin = String.format("%06d", random.nextInt(1_000_000));
            try (PreparedStatement stmt = conn.prepareStatement(checkSql)) {
                stmt.setString(1, pin);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) return pin;
                }
            }
        }
        throw new SQLException("Không thể sinh mã PIN duy nhất.");
    }
}
