package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class QuestionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String content;
    private List<String> options;
    private Integer correctIndex;
    private String questionType = "SINGLE";
    private List<Integer> correctIndices;
    private int timeLimitSeconds = 30;
    private String explanation;

    public QuestionDTO() {
        this.options = new ArrayList<>();
    }

    public QuestionDTO(int id, String content, List<String> options, Integer correctIndex) {
        this(id, content, options, correctIndex, "SINGLE",
                correctIndex != null ? List.of(correctIndex) : null, 30, null);
    }

    public QuestionDTO(
            int id,
            String content,
            List<String> options,
            Integer correctIndex,
            String questionType,
            List<Integer> correctIndices,
            int timeLimitSeconds,
            String explanation) {
        this.id = id;
        this.content = content;
        this.options = options != null ? new ArrayList<>(options) : new ArrayList<>();
        this.correctIndex = correctIndex;
        this.questionType = questionType != null ? questionType : "SINGLE";
        this.correctIndices = correctIndices != null ? new ArrayList<>(correctIndices) : null;
        this.timeLimitSeconds = timeLimitSeconds > 0 ? timeLimitSeconds : 30;
        this.explanation = explanation;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options != null ? new ArrayList<>(options) : new ArrayList<>(); }

    public Integer getCorrectIndex() { return correctIndex; }
    public void setCorrectIndex(Integer correctIndex) { this.correctIndex = correctIndex; }

    public String getQuestionType() { return questionType; }
    public void setQuestionType(String questionType) { this.questionType = questionType; }

    public List<Integer> getCorrectIndices() { return correctIndices; }
    public void setCorrectIndices(List<Integer> correctIndices) { this.correctIndices = correctIndices != null ? new ArrayList<>(correctIndices) : null; }

    public int getTimeLimitSeconds() { return timeLimitSeconds; }
    public void setTimeLimitSeconds(int timeLimitSeconds) { this.timeLimitSeconds = timeLimitSeconds; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}
