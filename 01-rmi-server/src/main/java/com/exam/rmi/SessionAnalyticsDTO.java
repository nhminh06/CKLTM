package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class SessionAnalyticsDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String roomPin;
    private String quizTitle;
    private int totalParticipants;
    private double classAccuracyPercent;
    private String toughQuestionContent;
    private double toughQuestionWrongRate;
    private List<ExamResultDTO> leaderboard;

    public SessionAnalyticsDTO() {
        this.leaderboard = new ArrayList<>();
    }

    public SessionAnalyticsDTO(String roomPin, String quizTitle, int totalParticipants,
                               double classAccuracyPercent, String toughQuestionContent,
                               double toughQuestionWrongRate, List<ExamResultDTO> leaderboard) {
        this.roomPin = roomPin;
        this.quizTitle = quizTitle;
        this.totalParticipants = totalParticipants;
        this.classAccuracyPercent = classAccuracyPercent;
        this.toughQuestionContent = toughQuestionContent;
        this.toughQuestionWrongRate = toughQuestionWrongRate;
        this.leaderboard = leaderboard != null ? new ArrayList<>(leaderboard) : new ArrayList<>();
    }

    public String getRoomPin() { return roomPin; }
    public void setRoomPin(String roomPin) { this.roomPin = roomPin; }

    public String getQuizTitle() { return quizTitle; }
    public void setQuizTitle(String quizTitle) { this.quizTitle = quizTitle; }

    public int getTotalParticipants() { return totalParticipants; }
    public void setTotalParticipants(int totalParticipants) { this.totalParticipants = totalParticipants; }

    public double getClassAccuracyPercent() { return classAccuracyPercent; }
    public void setClassAccuracyPercent(double classAccuracyPercent) { this.classAccuracyPercent = classAccuracyPercent; }

    public String getToughQuestionContent() { return toughQuestionContent; }
    public void setToughQuestionContent(String toughQuestionContent) { this.toughQuestionContent = toughQuestionContent; }

    public double getToughQuestionWrongRate() { return toughQuestionWrongRate; }
    public void setToughQuestionWrongRate(double toughQuestionWrongRate) { this.toughQuestionWrongRate = toughQuestionWrongRate; }

    public List<ExamResultDTO> getLeaderboard() { return leaderboard; }
    public void setLeaderboard(List<ExamResultDTO> leaderboard) { this.leaderboard = leaderboard != null ? new ArrayList<>(leaderboard) : new ArrayList<>(); }
}
