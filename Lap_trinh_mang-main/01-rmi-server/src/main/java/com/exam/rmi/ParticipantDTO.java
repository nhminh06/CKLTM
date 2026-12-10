package com.exam.rmi;

import java.io.Serializable;

public class ParticipantDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int studentId;
    private String studentName;
    private String status;
    private String joinedAt;

    public ParticipantDTO() {
    }

    public ParticipantDTO(int studentId, String studentName, String status, String joinedAt) {
        this.studentId = studentId;
        this.studentName = studentName;
        this.status = status;
        this.joinedAt = joinedAt;
    }

    public int getStudentId() {
        return studentId;
    }

    public void setStudentId(int studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(String joinedAt) {
        this.joinedAt = joinedAt;
    }
}

