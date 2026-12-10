package com.exam.rmi;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class QuizDetailDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private QuizDTO quiz;
    private List<QuestionDTO> questions;

    public QuizDetailDTO() {
        this.questions = new ArrayList<>();
    }

    public QuizDetailDTO(QuizDTO quiz, List<QuestionDTO> questions) {
        this.quiz = quiz;
        this.questions = questions != null ? new ArrayList<>(questions) : new ArrayList<>();
    }

    public QuizDTO getQuiz() {
        return quiz;
    }

    public void setQuiz(QuizDTO quiz) {
        this.quiz = quiz;
    }

    public List<QuestionDTO> getQuestions() {
        return questions;
    }

    public void setQuestions(List<QuestionDTO> questions) {
        this.questions = questions != null ? new ArrayList<>(questions) : new ArrayList<>();
    }
}

