package com.exam.rmi;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;

public interface ExamRmiService extends Remote {

    UserDTO register(String username, String password, String fullName, String role) throws RemoteException;

    UserDTO login(String username, String password) throws RemoteException;

    QuizDTO createQuiz(int teacherId, String title, String description, int timeLimit, List<QuestionDTO> questions) throws RemoteException;

    QuizDetailDTO getQuizDetail(int quizId, int teacherId) throws RemoteException;

    QuizDTO updateQuiz(int quizId, int teacherId, String title, String description, int timeLimit, List<QuestionDTO> questions) throws RemoteException;

    List<QuizDTO> getQuizzesByTeacher(int teacherId) throws RemoteException;

    boolean deleteQuiz(int quizId, int teacherId) throws RemoteException;

    SessionDTO openExamSession(int quizId) throws RemoteException;

    boolean closeExamSession(String roomPin) throws RemoteException;

    SessionDTO joinSessionByPin(String roomPin) throws RemoteException;

    List<QuestionDTO> getQuestionsForStudent(String roomPin, int studentId) throws RemoteException;

    ExamResultDTO submitExam(String roomPin, int studentId, Map<Integer, Integer> answers) throws RemoteException;

    List<ExamResultDTO> getSessionLeaderboard(String roomPin) throws RemoteException;

    List<ParticipantDTO> getSessionParticipants(String roomPin) throws RemoteException;

    List<QuestionReviewDTO> getSubmissionReview(int submissionId, int studentId) throws RemoteException;

    List<ExamResultDTO> getStudentHistory(int studentId) throws RemoteException;

    boolean ping() throws RemoteException;
}
