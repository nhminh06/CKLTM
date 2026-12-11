package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class AnswerFeedbackDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private boolean correct;
    private List<Integer> correctIndices;
    private String explanation;
    private int pointsEarned;
    private int totalGamePoints;
    private int currentStreak;
    private int maxStreak;
    private int currentScore;

    public AnswerFeedbackDTO() {
        this.correctIndices = new ArrayList<>();
    }

    public AnswerFeedbackDTO(boolean correct, List<Integer> correctIndices, String explanation,
                             int pointsEarned, int totalGamePoints, int currentStreak, int maxStreak, int currentScore) {
        this.correct = correct;
        this.correctIndices = correctIndices != null ? new ArrayList<>(correctIndices) : new ArrayList<>();
        this.explanation = explanation;
        this.pointsEarned = pointsEarned;
        this.totalGamePoints = totalGamePoints;
        this.currentStreak = currentStreak;
        this.maxStreak = maxStreak;
        this.currentScore = currentScore;
    }

    public boolean isCorrect() { return correct; }
    public void setCorrect(boolean correct) { this.correct = correct; }

    public List<Integer> getCorrectIndices() { return correctIndices; }
    public void setCorrectIndices(List<Integer> correctIndices) { this.correctIndices = correctIndices != null ? new ArrayList<>(correctIndices) : new ArrayList<>(); }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public int getPointsEarned() { return pointsEarned; }
    public void setPointsEarned(int pointsEarned) { this.pointsEarned = pointsEarned; }

    public int getTotalGamePoints() { return totalGamePoints; }
    public void setTotalGamePoints(int totalGamePoints) { this.totalGamePoints = totalGamePoints; }

    public int getCurrentStreak() { return currentStreak; }
    public void setCurrentStreak(int currentStreak) { this.currentStreak = currentStreak; }

    public int getMaxStreak() { return maxStreak; }
    public void setMaxStreak(int maxStreak) { this.maxStreak = maxStreak; }

    public int getCurrentScore() { return currentScore; }
    public void setCurrentScore(int currentScore) { this.currentScore = currentScore; }
}
