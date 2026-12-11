package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class QuestionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private long remainingMillis;
    public long getRemainingMillis() { return remainingMillis; }
    public void setRemainingMillis(long value) { remainingMillis = value; }

    private int id;
    private String content;
    private List<String> options;
    private Integer correctIndex;

    public QuestionDTO() {
        this.options = new ArrayList<>();
    }

    public QuestionDTO(int id, String content, List<String> options, Integer correctIndex) {
        this.id = id;
        this.content = content;
        this.options = options != null ? new ArrayList<>(options) : new ArrayList<>();
        this.correctIndex = correctIndex;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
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

    public Integer getCorrectIndex() {
        return correctIndex;
    }

    public void setCorrectIndex(Integer correctIndex) {
        this.correctIndex = correctIndex;
    }
}
