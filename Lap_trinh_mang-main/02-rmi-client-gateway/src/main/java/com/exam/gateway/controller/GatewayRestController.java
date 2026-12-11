package com.exam.gateway.controller;

import com.exam.gateway.security.JwtAuthFilter;
import com.exam.gateway.security.JwtTokenService;
import com.exam.gateway.service.ExcelExportService;
import com.exam.gateway.service.ExcelQuizParserService;
import com.exam.gateway.service.RmiClientManager;
import com.exam.gateway.util.NetworkUtils;
import com.exam.rmi.ExamResultDTO;
import com.exam.rmi.ParticipantDTO;
import com.exam.rmi.QuestionDTO;
import com.exam.rmi.QuestionReviewDTO;
import com.exam.rmi.QuizDTO;
import com.exam.rmi.QuizDetailDTO;
import com.exam.rmi.SessionDTO;
import com.exam.rmi.UserDTO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.rmi.RemoteException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class GatewayRestController {

    private final HttpServletRequest request;
    private final RmiClientManager rmiClient;
    private final ExcelQuizParserService excelParser;
    private final ExcelExportService excelExportService;
    private final JwtTokenService jwtTokenService;

    public GatewayRestController(
            RmiClientManager rmiClient,
            ExcelQuizParserService excelParser,
            ExcelExportService excelExportService,
            JwtTokenService jwtTokenService, HttpServletRequest request) {
        this.request = request;
        this.rmiClient = rmiClient;
        this.excelParser = excelParser;
        this.excelExportService = excelExportService;
        this.jwtTokenService = jwtTokenService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "lanIp", NetworkUtils.getLocalLanIpAddress(),
                "rmiServerIp", rmiClient.getRmiServerIp(),
                "rmiConnected", rmiClient.ping()
        ));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<UserDTO> login(@RequestBody AuthRequest req) throws RemoteException {
        UserDTO user = rmiClient.execute(s -> s.login(req.username(), req.password()));
        user.setToken(jwtTokenService.generateToken(user));
        return ResponseEntity.ok(user);
    }

    @PostMapping("/auth/register")
    public ResponseEntity<UserDTO> register(@RequestBody RegisterRequest req) throws RemoteException {
        UserDTO user = rmiClient.execute(s -> s.register(req.username(), req.password(), req.fullName(), req.role()));
        user.setToken(jwtTokenService.generateToken(user));
        return ResponseEntity.ok(user);
    }

    @PostMapping("/quizzes")
    public ResponseEntity<QuizDTO> createQuiz(@RequestBody CreateQuizRequest req) throws RemoteException {
        QuizDTO quiz = rmiClient.execute(s -> s.createQuiz(
                userId("TEACHER"),
                req.title(),
                req.description(),
                req.timeLimitMinutes(),
                req.questions()
        ));
        return ResponseEntity.ok(quiz);
    }

    @GetMapping("/quizzes/{quizId}")
    public ResponseEntity<QuizDetailDTO> getQuizDetail(
            @PathVariable("quizId") int quizId,
            @RequestParam(value = "teacherId", required = false) Integer teacherId) throws RemoteException {
        int resolvedTeacherId = userId("TEACHER");
        return ResponseEntity.ok(rmiClient.execute(s -> s.getQuizDetail(quizId, resolvedTeacherId)));
    }

    @PutMapping("/quizzes/{quizId}")
    public ResponseEntity<QuizDTO> updateQuiz(
            @PathVariable("quizId") int quizId,
            @RequestBody CreateQuizRequest req) throws RemoteException {
        int resolvedTeacherId = userId("TEACHER");
        QuizDTO quiz = rmiClient.execute(s -> s.updateQuiz(
                quizId,
                resolvedTeacherId,
                req.title(),
                req.description(),
                req.timeLimitMinutes(),
                req.questions()
        ));
        return ResponseEntity.ok(quiz);
    }

    @PostMapping("/quizzes/import-excel")
    public ResponseEntity<QuizDTO> importExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam("teacherId") int teacherId,
            @RequestParam("title") String title,
            @RequestParam(value = "description", defaultValue = "") String description,
            @RequestParam(value = "timeLimit", defaultValue = "5") int timeLimit) throws IOException {
        List<QuestionDTO> questions = excelParser.parse(file);
        QuizDTO quiz = rmiClient.execute(s -> s.createQuiz(userId("TEACHER"), title, description, timeLimit, questions));
        return ResponseEntity.ok(quiz);
    }

    @GetMapping("/quizzes/teacher/{teacherId}")
    public ResponseEntity<List<QuizDTO>> getQuizzesByTeacher(@PathVariable("teacherId") int teacherId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getQuizzesByTeacher(userId("TEACHER"))));
    }

    @DeleteMapping("/quizzes/{quizId}")
    public ResponseEntity<Map<String, Boolean>> deleteQuiz(
            @PathVariable("quizId") int quizId,
            @RequestParam("teacherId") int teacherId) throws RemoteException {
        boolean deleted = rmiClient.execute(s -> s.deleteQuiz(quizId, userId("TEACHER")));
        return ResponseEntity.ok(Map.of("deleted", deleted));
    }

    @PostMapping("/sessions/open/{quizId}")
    public ResponseEntity<SessionDTO> openSession(@PathVariable("quizId") int quizId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.openExamSession(quizId, userId("TEACHER"))));
    }

    @PostMapping("/sessions/close/{roomPin}")
    public ResponseEntity<Map<String, Boolean>> closeSession(@PathVariable("roomPin") String roomPin) throws RemoteException {
        requireRoom(roomPin, true);
        boolean closed = rmiClient.execute(s -> s.closeExamSession(roomPin));
        return ResponseEntity.ok(Map.of("closed", closed));
    }

    @GetMapping("/sessions/join/{roomPin}")
    public ResponseEntity<SessionDTO> joinSession(@PathVariable("roomPin") String roomPin) throws RemoteException {
        userId("STUDENT");
        return ResponseEntity.ok(rmiClient.execute(s -> s.joinSessionByPin(roomPin)));
    }

    @GetMapping("/sessions/{roomPin}/questions")
    public ResponseEntity<List<QuestionDTO>> getQuestions(
            @PathVariable("roomPin") String roomPin,
            @RequestParam(value = "studentId", required = false) Integer studentId) throws RemoteException {
        int resolvedStudentId = userId("STUDENT");
        return ResponseEntity.ok(rmiClient.execute(s -> s.getQuestionsForStudent(roomPin, resolvedStudentId)));
    }

    @PostMapping("/sessions/{roomPin}/submit")
    public ResponseEntity<ExamResultDTO> submitExam(
            @PathVariable("roomPin") String roomPin,
            @RequestBody SubmitRequest req) throws RemoteException {
        int resolvedStudentId = userId("STUDENT");
        Map<Integer, Integer> answers = req.answers() != null ? req.answers() : Collections.emptyMap();
        return ResponseEntity.ok(rmiClient.execute(s -> s.submitExam(roomPin, resolvedStudentId, answers)));
    }

    @GetMapping("/sessions/{roomPin}/leaderboard")
    public ResponseEntity<List<ExamResultDTO>> getLeaderboard(@PathVariable("roomPin") String roomPin) throws RemoteException {
        requireRoom(roomPin, false);
        return ResponseEntity.ok(rmiClient.execute(s -> s.getSessionLeaderboard(roomPin)));
    }

    @GetMapping("/sessions/{roomPin}/participants")
    public ResponseEntity<List<ParticipantDTO>> getParticipants(@PathVariable("roomPin") String roomPin) throws RemoteException {
        requireRoom(roomPin, true);
        return ResponseEntity.ok(rmiClient.execute(s -> s.getSessionParticipants(roomPin)));
    }

    @GetMapping("/sessions/{roomPin}/export")
    public ResponseEntity<byte[]> exportLeaderboard(@PathVariable("roomPin") String roomPin) throws IOException {
        requireRoom(roomPin, true);
        List<ExamResultDTO> results = rmiClient.execute(s -> s.getSessionLeaderboard(roomPin));
        byte[] xlsxBytes = excelExportService.exportLeaderboard(roomPin, results);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("BangDiem_" + roomPin + ".xlsx")
                .build());
        return ResponseEntity.ok().headers(headers).body(xlsxBytes);
    }

    @GetMapping("/submissions/{submissionId}/review")
    public ResponseEntity<List<QuestionReviewDTO>> getSubmissionReview(
            @PathVariable("submissionId") int submissionId,
            @RequestParam(value = "studentId", required = false) Integer studentId) throws RemoteException {
        int resolvedStudentId = userId("STUDENT");
        return ResponseEntity.ok(rmiClient.execute(s -> s.getSubmissionReview(submissionId, resolvedStudentId)));
    }

    @GetMapping("/students/{studentId}/history")
    public ResponseEntity<List<ExamResultDTO>> getHistory(@PathVariable("studentId") int studentId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getStudentHistory(userId("STUDENT"))));
    }

    private int userId(String role) {
        Object id = request.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        if (!(id instanceof Integer) || !role.equals(request.getAttribute(JwtAuthFilter.ATTR_USER_ROLE))) {
            throw forbidden();
        }
        return (Integer) id;
    }

    private void requireRoom(String pin, boolean teacherOnly) throws RemoteException {
        boolean teacher = teacherOnly || "TEACHER".equals(request.getAttribute(JwtAuthFilter.ATTR_USER_ROLE));
        int id = userId(teacher ? "TEACHER" : "STUDENT");
        if (!rmiClient.execute(s -> s.canReadRoom(pin, id, teacher))) throw forbidden();
    }

    private org.springframework.web.server.ResponseStatusException forbidden() {
        return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
    }

    public record AuthRequest(String username, String password) {
    }

    public record RegisterRequest(String username, String password, String fullName, String role) {
    }

    public record CreateQuizRequest(int teacherId, String title, String description, int timeLimitMinutes, List<QuestionDTO> questions) {
    }

    public record SubmitRequest(int studentId, Map<Integer, Integer> answers) {
    }
}
