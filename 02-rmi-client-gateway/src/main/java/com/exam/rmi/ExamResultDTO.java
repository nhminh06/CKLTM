package com.exam.rmi;

import java.io.Serializable;

public class ExamResultDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String studentName;
    private int score;
    private int totalQuestions;
    private double gradeScale10;
    private String submittedAt;
    private int gamePoints;
    private int maxStreak;
    private String roomPin;

    public ExamResultDTO() {
    }

    public ExamResultDTO(String studentName, int score, int totalQuestions, double gradeScale10, String submittedAt) {
        this(studentName, score, totalQuestions, gradeScale10, submittedAt, 0, 0);
    }

    public ExamResultDTO(String studentName, int score, int totalQuestions, double gradeScale10,
                         String submittedAt, int gamePoints, int maxStreak) {
        this(studentName, score, totalQuestions, gradeScale10, submittedAt, gamePoints, maxStreak, null);
    }

    public ExamResultDTO(String studentName, int score, int totalQuestions, double gradeScale10,
                         String submittedAt, int gamePoints, int maxStreak, String roomPin) {
        this.studentName = studentName;
        this.score = score;
        this.totalQuestions = totalQuestions;
        this.gradeScale10 = gradeScale10;
        this.submittedAt = submittedAt;
        this.gamePoints = gamePoints;
        this.maxStreak = maxStreak;
        this.roomPin = roomPin;
    }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }

    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }

    public double getGradeScale10() { return gradeScale10; }
    public void setGradeScale10(double gradeScale10) { this.gradeScale10 = gradeScale10; }

    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }

    public int getGamePoints() { return gamePoints; }
    public void setGamePoints(int gamePoints) { this.gamePoints = gamePoints; }

    public int getMaxStreak() { return maxStreak; }
    public void setMaxStreak(int maxStreak) { this.maxStreak = maxStreak; }

    public String getRoomPin() { return roomPin; }
    public void setRoomPin(String roomPin) { this.roomPin = roomPin; }
}
