package com.exam.rmi;

import java.io.Serializable;

public class QuizDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String title;
    private String description;
    private String teacherName;
    private int timeLimitMinutes;
    private int questionCount;

    public QuizDTO() {
    }

    public QuizDTO(int id, String title, String description, String teacherName, int timeLimitMinutes, int questionCount) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.teacherName = teacherName;
        this.timeLimitMinutes = timeLimitMinutes;
        this.questionCount = questionCount;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        this.teacherName = teacherName;
    }

    public int getTimeLimitMinutes() {
        return timeLimitMinutes;
    }

    public void setTimeLimitMinutes(int timeLimitMinutes) {
        this.timeLimitMinutes = timeLimitMinutes;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
    }
}
