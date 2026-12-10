package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class QuestionReviewDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int questionId;
    private String content;
    private List<String> options;
    private Integer chosenIndex;
    private int correctIndex;
    private boolean correct;

    public QuestionReviewDTO() {
        this.options = new ArrayList<>();
    }

    public QuestionReviewDTO(int questionId, String content, List<String> options,
                             Integer chosenIndex, int correctIndex, boolean correct) {
        this.questionId = questionId;
        this.content = content;
        this.options = options != null ? new ArrayList<>(options) : new ArrayList<>();
        this.chosenIndex = chosenIndex;
        this.correctIndex = correctIndex;
        this.correct = correct;
    }

    public int getQuestionId() {
        return questionId;
    }

    public void setQuestionId(int questionId) {
        this.questionId = questionId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(List<String> options) {
        this.options = options != null ? new ArrayList<>(options) : new ArrayList<>();
    }

    public Integer getChosenIndex() {
        return chosenIndex;
    }

    public void setChosenIndex(Integer chosenIndex) {
        this.chosenIndex = chosenIndex;
    }

    public int getCorrectIndex() {
        return correctIndex;
    }

    public void setCorrectIndex(int correctIndex) {
        this.correctIndex = correctIndex;
    }

    public boolean isCorrect() {
        return correct;
    }

    public void setCorrect(boolean correct) {
        this.correct = correct;
    }
}

