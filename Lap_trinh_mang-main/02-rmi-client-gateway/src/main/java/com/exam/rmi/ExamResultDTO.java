package com.exam.rmi;

import java.io.Serializable;

public class ExamResultDTO implements Serializable {
    private static final long serialVersionUID = 2L;

    private int submissionId;
    private String studentName;
    private int score;
    private int totalQuestions;
    private double gradeScale10;
    private String submittedAt;

    public ExamResultDTO() {
    }

    public ExamResultDTO(String studentName, int score, int totalQuestions, double gradeScale10, String submittedAt) {
        this(0, studentName, score, totalQuestions, gradeScale10, submittedAt);
    }

    public ExamResultDTO(int submissionId, String studentName, int score, int totalQuestions, double gradeScale10, String submittedAt) {
        this.submissionId = submissionId;
        this.studentName = studentName;
        this.score = score;
        this.totalQuestions = totalQuestions;
        this.gradeScale10 = gradeScale10;
        this.submittedAt = submittedAt;
    }

    public int getSubmissionId() {
        return submissionId;
    }

    public void setSubmissionId(int submissionId) {
        this.submissionId = submissionId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public int getTotalQuestions() {
        return totalQuestions;
    }

    public void setTotalQuestions(int totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    public double getGradeScale10() {
        return gradeScale10;
    }

    public void setGradeScale10(double gradeScale10) {
        this.gradeScale10 = gradeScale10;
    }

    public String getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(String submittedAt) {
        this.submittedAt = submittedAt;
    }
}
