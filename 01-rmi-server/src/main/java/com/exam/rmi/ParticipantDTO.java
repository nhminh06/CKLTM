package com.exam.rmi;

import java.io.Serializable;

public class ParticipantDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int studentId;
    private String studentName;
    private int score;
    private int totalQuestions;
    private int gamePoints;
    private int currentStreak;
    private int maxStreak;
    private int answeredCount;

    public ParticipantDTO() {
    }

    public ParticipantDTO(int studentId, String studentName, int score, int totalQuestions,
                          int gamePoints, int currentStreak, int maxStreak, int answeredCount) {
        this.studentId = studentId;
        this.studentName = studentName;
        this.score = score;
        this.totalQuestions = totalQuestions;
        this.gamePoints = gamePoints;
        this.currentStreak = currentStreak;
        this.maxStreak = maxStreak;
        this.answeredCount = answeredCount;
    }

    public int getStudentId() { return studentId; }
    public void setStudentId(int studentId) { this.studentId = studentId; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }

    public int getTotalQuestions() { return totalQuestions; }
    public void setTotalQuestions(int totalQuestions) { this.totalQuestions = totalQuestions; }

    public int getGamePoints() { return gamePoints; }
    public void setGamePoints(int gamePoints) { this.gamePoints = gamePoints; }

    public int getCurrentStreak() { return currentStreak; }
    public void setCurrentStreak(int currentStreak) { this.currentStreak = currentStreak; }

    public int getMaxStreak() { return maxStreak; }
    public void setMaxStreak(int maxStreak) { this.maxStreak = maxStreak; }

    public int getAnsweredCount() { return answeredCount; }
    public void setAnsweredCount(int answeredCount) { this.answeredCount = answeredCount; }
}
