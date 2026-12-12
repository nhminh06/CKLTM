package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class QuestionReviewDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int questionId;
    private String content;
    private List<String> options;
    private String questionType;
    private List<Integer> selectedIndices;
    private List<Integer> correctIndices;
    private boolean correct;
    private boolean answered;
    private String explanation;

    public QuestionReviewDTO() {
        this.options = new ArrayList<>();
        this.selectedIndices = new ArrayList<>();
        this.correctIndices = new ArrayList<>();
    }

    public QuestionReviewDTO(int questionId, String content, List<String> options, String questionType,
                             List<Integer> selectedIndices, List<Integer> correctIndices, boolean correct, String explanation) {
        this(questionId, content, options, questionType, selectedIndices, correctIndices, correct,
                selectedIndices != null && !selectedIndices.isEmpty(), explanation);
    }

    public QuestionReviewDTO(int questionId, String content, List<String> options, String questionType,
                             List<Integer> selectedIndices, List<Integer> correctIndices, boolean correct,
                             boolean answered, String explanation) {
        this.questionId = questionId;
        this.content = content;
        this.options = options != null ? new ArrayList<>(options) : new ArrayList<>();
        this.questionType = questionType;
        this.selectedIndices = selectedIndices != null ? new ArrayList<>(selectedIndices) : new ArrayList<>();
        this.correctIndices = correctIndices != null ? new ArrayList<>(correctIndices) : new ArrayList<>();
        this.correct = correct;
        this.answered = answered;
        this.explanation = explanation;
    }

    public int getQuestionId() { return questionId; }
    public void setQuestionId(int questionId) { this.questionId = questionId; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options != null ? new ArrayList<>(options) : new ArrayList<>(); }

    public String getQuestionType() { return questionType; }
    public void setQuestionType(String questionType) { this.questionType = questionType; }

    public List<Integer> getSelectedIndices() { return selectedIndices; }
    public void setSelectedIndices(List<Integer> selectedIndices) { this.selectedIndices = selectedIndices != null ? new ArrayList<>(selectedIndices) : new ArrayList<>(); }

    public List<Integer> getCorrectIndices() { return correctIndices; }
    public void setCorrectIndices(List<Integer> correctIndices) { this.correctIndices = correctIndices != null ? new ArrayList<>(correctIndices) : new ArrayList<>(); }

    public boolean isCorrect() { return correct; }
    public void setCorrect(boolean correct) { this.correct = correct; }

    public boolean isAnswered() { return answered; }
    public void setAnswered(boolean answered) { this.answered = answered; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}
