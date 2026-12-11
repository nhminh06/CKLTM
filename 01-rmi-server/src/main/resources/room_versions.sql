CREATE TABLE IF NOT EXISTS archived_quizzes (
    quiz_id INT PRIMARY KEY,
    FOREIGN KEY (quiz_id) REFERENCES quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS room_versions (
    session_id INT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    minutes INT NOT NULL,
    FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS room_questions (
    session_id INT NOT NULL,
    id INT NOT NULL,
    content TEXT NOT NULL,
    option_a VARCHAR(500) NOT NULL,
    option_b VARCHAR(500) NOT NULL,
    option_c VARCHAR(500) NOT NULL,
    option_d VARCHAR(500) NOT NULL,
    correct_index INT NOT NULL,
    PRIMARY KEY (session_id, id),
    FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS room_answers (
    submission_id INT NOT NULL,
    question_id INT NOT NULL,
    chosen_index INT,
    is_correct BOOLEAN NOT NULL,
    PRIMARY KEY (submission_id, question_id),
    FOREIGN KEY (submission_id) REFERENCES submissions(id) ON DELETE CASCADE
) ENGINE=InnoDB;

START TRANSACTION;
INSERT INTO room_questions
SELECT s.id, q.id, q.content, q.option_a, q.option_b, q.option_c, q.option_d, q.correct_index
FROM exam_sessions s JOIN questions q ON q.quiz_id = s.quiz_id
LEFT JOIN room_versions v ON v.session_id = s.id WHERE v.session_id IS NULL;
INSERT IGNORE INTO room_versions
SELECT s.id, q.title, q.time_limit_minutes FROM exam_sessions s JOIN quizzes q ON q.id = s.quiz_id;
INSERT IGNORE INTO room_answers
SELECT submission_id, question_id, chosen_index, is_correct FROM submission_answers;
COMMIT;
