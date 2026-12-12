package com.exam.gateway.controller;

import com.exam.gateway.service.ExcelQuizParserService;
import com.exam.gateway.service.RmiClientManager;
import com.exam.gateway.util.NetworkUtils;
import com.exam.rmi.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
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

    private final RmiClientManager rmiClient;
    private final ExcelQuizParserService excelParser;

    public GatewayRestController(RmiClientManager rmiClient, ExcelQuizParserService excelParser) {
        this.rmiClient = rmiClient;
        this.excelParser = excelParser;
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
        return ResponseEntity.ok(rmiClient.execute(s -> s.login(req.username(), req.password())));
    }

    @PostMapping("/auth/register")
    public ResponseEntity<UserDTO> register(@RequestBody RegisterRequest req) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.register(req.username(), req.password(), req.fullName(), req.role())));
    }

    @GetMapping("/quizzes/template")
    public ResponseEntity<byte[]> downloadTemplate() throws IOException {
        byte[] bytes = excelParser.generateTemplateWorkbook();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=NodeQuiz_Template.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @PostMapping("/quizzes")
    public ResponseEntity<QuizDTO> createQuiz(@RequestBody CreateQuizRequest req) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.createQuiz(
                req.teacherId(), req.title(), req.description(), req.timeLimitMinutes(), req.questions()
        )));
    }

    @GetMapping("/quizzes/{quizId}")
    public ResponseEntity<QuizDetailDTO> getQuizDetail(
            @PathVariable int quizId,
            @RequestParam int teacherId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getQuizDetail(quizId, teacherId)));
    }

    @PutMapping("/quizzes/{quizId}")
    public ResponseEntity<QuizDTO> updateQuiz(
            @PathVariable int quizId,
            @RequestBody CreateQuizRequest req) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.updateQuiz(
                quizId, req.teacherId(), req.title(), req.description(), req.timeLimitMinutes(), req.questions()
        )));
    }

    @PostMapping("/quizzes/{quizId}/duplicate")
    public ResponseEntity<QuizDTO> duplicateQuiz(
            @PathVariable int quizId,
            @RequestParam int teacherId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.duplicateQuiz(quizId, teacherId)));
    }

    @PostMapping("/quizzes/import-excel")
    public ResponseEntity<QuizDTO> importExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam("teacherId") int teacherId,
            @RequestParam("title") String title,
            @RequestParam(value = "description", defaultValue = "") String description,
            @RequestParam(value = "timeLimit", defaultValue = "5") int timeLimit) throws IOException {
        List<QuestionDTO> questions = excelParser.parse(file);
        return ResponseEntity.ok(rmiClient.execute(s -> s.createQuiz(teacherId, title, description, timeLimit, questions)));
    }

    @GetMapping("/quizzes/teacher/{teacherId}")
    public ResponseEntity<List<QuizDTO>> getQuizzesByTeacher(@PathVariable int teacherId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getQuizzesByTeacher(teacherId)));
    }

    @DeleteMapping("/quizzes/{quizId}")
    public ResponseEntity<Map<String, Boolean>> deleteQuiz(
            @PathVariable int quizId,
            @RequestParam int teacherId) throws RemoteException {
        return ResponseEntity.ok(Map.of("deleted", rmiClient.execute(s -> s.deleteQuiz(quizId, teacherId))));
    }

    @PostMapping("/sessions/open/{quizId}")
    public ResponseEntity<SessionDTO> openSession(@PathVariable int quizId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.openExamSession(quizId, 0)));
    }

    @PostMapping("/sessions/{roomPin}/start")
    public ResponseEntity<SessionDTO> startSession(
            @PathVariable String roomPin,
            @RequestBody StartSessionRequest req) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.startExamSession(
                roomPin, req.shuffleQuestions(), req.shuffleOptions(), req.showAnswers()
        )));
    }

    @PostMapping("/sessions/close/{roomPin}")
    public ResponseEntity<Map<String, Boolean>> closeSession(@PathVariable String roomPin) throws RemoteException {
        return ResponseEntity.ok(Map.of("closed", rmiClient.execute(s -> s.closeExamSession(roomPin))));
    }

    @GetMapping("/sessions/join/{roomPin}")
    public ResponseEntity<SessionDTO> joinSession(
            @PathVariable String roomPin,
            @RequestParam(value = "studentId", defaultValue = "0") int studentId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.joinSessionByPin(roomPin, studentId)));
    }

    @GetMapping("/sessions/{roomPin}/status")
    public ResponseEntity<SessionStatusDTO> getSessionStatus(@PathVariable String roomPin) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getSessionStatus(roomPin)));
    }

    @GetMapping("/sessions/{roomPin}/questions")
    public ResponseEntity<List<QuestionDTO>> getQuestions(@PathVariable String roomPin) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getQuestionsForStudent(roomPin)));
    }

    @PostMapping("/sessions/{roomPin}/answer")
    public ResponseEntity<AnswerFeedbackDTO> submitAnswer(
            @PathVariable String roomPin,
            @RequestBody SubmitAnswerRequest req) throws RemoteException {
        List<Integer> selected = req.selectedIndices() != null ? req.selectedIndices() : Collections.emptyList();
        return ResponseEntity.ok(rmiClient.execute(s -> s.submitQuestionAnswer(
                roomPin, req.studentId(), req.questionId(), selected, req.timeSpentMs(), req.isRedemption()
        )));
    }

    @PostMapping("/sessions/{roomPin}/submit")
    public ResponseEntity<ExamResultDTO> submitExam(
            @PathVariable String roomPin,
            @RequestBody SubmitRequest req) throws RemoteException {
        Map<Integer, Integer> answers = req.answers() != null ? req.answers() : Collections.emptyMap();
        return ResponseEntity.ok(rmiClient.execute(s -> s.submitExam(roomPin, req.studentId(), answers)));
    }

    @GetMapping("/sessions/{roomPin}/leaderboard")
    public ResponseEntity<List<ExamResultDTO>> getLeaderboard(@PathVariable String roomPin) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getSessionLeaderboard(roomPin)));
    }

    @GetMapping("/sessions/{roomPin}/analytics")
    public ResponseEntity<SessionAnalyticsDTO> getAnalytics(@PathVariable String roomPin) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getSessionAnalytics(roomPin)));
    }

    @GetMapping("/sessions/{roomPin}/review/{studentId}")
    public ResponseEntity<List<QuestionReviewDTO>> getReview(
            @PathVariable String roomPin,
            @PathVariable int studentId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getStudentReview(roomPin, studentId)));
    }

    @GetMapping("/sessions/{roomPin}/export-excel")
    public ResponseEntity<byte[]> exportExcel(@PathVariable String roomPin) throws IOException {
        SessionAnalyticsDTO analytics = rmiClient.execute(s -> s.getSessionAnalytics(roomPin));
        byte[] bytes = excelParser.generateResultsWorkbook(analytics);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=NodeQuiz_KetQua_" + roomPin + ".xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @GetMapping("/students/{studentId}/history")
    public ResponseEntity<List<ExamResultDTO>> getHistory(@PathVariable int studentId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getStudentHistory(studentId)));
    }

    @GetMapping("/teachers/{teacherId}/sessions/history")
    public ResponseEntity<List<TeacherSessionHistoryDTO>> getTeacherSessionHistory(@PathVariable int teacherId) throws RemoteException {
        return ResponseEntity.ok(rmiClient.execute(s -> s.getTeacherSessionHistory(teacherId)));
    }

    public record AuthRequest(String username, String password) {}
    public record RegisterRequest(String username, String password, String fullName, String role) {}
    public record CreateQuizRequest(int teacherId, String title, String description, int timeLimitMinutes, List<QuestionDTO> questions) {}
    public record StartSessionRequest(boolean shuffleQuestions, boolean shuffleOptions, boolean showAnswers) {}
    public record SubmitAnswerRequest(int studentId, int questionId, List<Integer> selectedIndices, int timeSpentMs, boolean isRedemption) {}
    public record SubmitRequest(int studentId, Map<Integer, Integer> answers) {}
}
