package com.exam.rmi;

import java.io.Serializable;

public class SessionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int sessionId;
    private String roomPin;
    private String quizTitle;
    private int timeLimitMinutes;
    private boolean active;
    private String status = "WAITING";
    private boolean shuffleQuestions;
    private boolean shuffleOptions;
    private boolean showAnswers = true;

    public SessionDTO() {
    }

    public SessionDTO(int sessionId, String roomPin, String quizTitle, int timeLimitMinutes, boolean active,
                      String status, boolean shuffleQuestions, boolean shuffleOptions, boolean showAnswers) {
        this.sessionId = sessionId;
        this.roomPin = roomPin;
        this.quizTitle = quizTitle;
        this.timeLimitMinutes = timeLimitMinutes;
        this.active = active;
        this.status = status != null ? status : "WAITING";
        this.shuffleQuestions = shuffleQuestions;
        this.shuffleOptions = shuffleOptions;
        this.showAnswers = showAnswers;
    }

    public int getSessionId() { return sessionId; }
    public void setSessionId(int sessionId) { this.sessionId = sessionId; }

    public String getRoomPin() { return roomPin; }
    public void setRoomPin(String roomPin) { this.roomPin = roomPin; }

    public String getQuizTitle() { return quizTitle; }
    public void setQuizTitle(String quizTitle) { this.quizTitle = quizTitle; }

    public int getTimeLimitMinutes() { return timeLimitMinutes; }
    public void setTimeLimitMinutes(int timeLimitMinutes) { this.timeLimitMinutes = timeLimitMinutes; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isShuffleQuestions() { return shuffleQuestions; }
    public void setShuffleQuestions(boolean shuffleQuestions) { this.shuffleQuestions = shuffleQuestions; }

    public boolean isShuffleOptions() { return shuffleOptions; }
    public void setShuffleOptions(boolean shuffleOptions) { this.shuffleOptions = shuffleOptions; }

    public boolean isShowAnswers() { return showAnswers; }
    public void setShowAnswers(boolean showAnswers) { this.showAnswers = showAnswers; }
}
