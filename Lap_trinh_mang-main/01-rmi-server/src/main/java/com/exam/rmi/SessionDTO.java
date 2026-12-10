package com.exam.rmi;

import java.io.Serializable;

public class SessionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int sessionId;
    private String roomPin;
    private String quizTitle;
    private int timeLimitMinutes;
    private boolean active;

    public SessionDTO() {
    }

    public SessionDTO(int sessionId, String roomPin, String quizTitle, int timeLimitMinutes, boolean active) {
        this.sessionId = sessionId;
        this.roomPin = roomPin;
        this.quizTitle = quizTitle;
        this.timeLimitMinutes = timeLimitMinutes;
        this.active = active;
    }

    public int getSessionId() {
        return sessionId;
    }

    public void setSessionId(int sessionId) {
        this.sessionId = sessionId;
    }

    public String getRoomPin() {
        return roomPin;
    }

    public void setRoomPin(String roomPin) {
        this.roomPin = roomPin;
    }

    public String getQuizTitle() {
        return quizTitle;
    }

    public void setQuizTitle(String quizTitle) {
        this.quizTitle = quizTitle;
    }

    public int getTimeLimitMinutes() {
        return timeLimitMinutes;
    }

    public void setTimeLimitMinutes(int timeLimitMinutes) {
        this.timeLimitMinutes = timeLimitMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
