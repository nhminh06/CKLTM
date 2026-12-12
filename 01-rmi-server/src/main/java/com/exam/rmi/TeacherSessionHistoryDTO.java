package com.exam.rmi;

import java.io.Serializable;

public class TeacherSessionHistoryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int sessionId;
    private String roomPin;
    private String quizTitle;
    private String status;
    private String createdAt;
    private int participantCount;
    private int completedCount;

    public TeacherSessionHistoryDTO() {
    }

    public TeacherSessionHistoryDTO(int sessionId, String roomPin, String quizTitle, String status,
                                   String createdAt, int participantCount, int completedCount) {
        this.sessionId = sessionId;
        this.roomPin = roomPin;
        this.quizTitle = quizTitle;
        this.status = status;
        this.createdAt = createdAt;
        this.participantCount = participantCount;
        this.completedCount = completedCount;
    }

    public int getSessionId() { return sessionId; }
    public void setSessionId(int sessionId) { this.sessionId = sessionId; }
    public String getRoomPin() { return roomPin; }
    public void setRoomPin(String roomPin) { this.roomPin = roomPin; }
    public String getQuizTitle() { return quizTitle; }
    public void setQuizTitle(String quizTitle) { this.quizTitle = quizTitle; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public int getParticipantCount() { return participantCount; }
    public void setParticipantCount(int participantCount) { this.participantCount = participantCount; }
    public int getCompletedCount() { return completedCount; }
    public void setCompletedCount(int completedCount) { this.completedCount = completedCount; }
}
