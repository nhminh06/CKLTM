CREATE DATABASE IF NOT EXISTS rmi_wayground_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE rmi_wayground_db;

CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    role ENUM('TEACHER', 'STUDENT') NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS quizzes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    teacher_id INT NOT NULL,
    time_limit_minutes INT DEFAULT 5,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_quizzes_teacher FOREIGN KEY (teacher_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS questions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    quiz_id INT NOT NULL,
    content TEXT NOT NULL,
    option_a VARCHAR(500) NOT NULL,
    option_b VARCHAR(500) NOT NULL,
    option_c VARCHAR(500) NOT NULL,
    option_d VARCHAR(500) NOT NULL,
    correct_index INT NOT NULL DEFAULT 0,
    question_type ENUM('SINGLE', 'MULTIPLE') NOT NULL DEFAULT 'SINGLE',
    correct_indices VARCHAR(20) NOT NULL DEFAULT '0',
    time_limit_seconds INT NOT NULL DEFAULT 30,
    explanation TEXT,
    CONSTRAINT fk_questions_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exam_sessions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    quiz_id INT NOT NULL,
    room_pin VARCHAR(6) NOT NULL UNIQUE,
    is_active BOOLEAN DEFAULT TRUE,
    status ENUM('WAITING', 'PLAYING', 'FINISHED') NOT NULL DEFAULT 'WAITING',
    shuffle_questions BOOLEAN DEFAULT FALSE,
    shuffle_options BOOLEAN DEFAULT FALSE,
    show_answers BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sessions_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS session_participants (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    student_id INT NOT NULL,
    student_name VARCHAR(100) NOT NULL,
    score INT NOT NULL DEFAULT 0,
    total_questions INT NOT NULL DEFAULT 0,
    game_points INT NOT NULL DEFAULT 0,
    current_streak INT NOT NULL DEFAULT 0,
    max_streak INT NOT NULL DEFAULT 0,
    answered_count INT NOT NULL DEFAULT 0,
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_session_student (session_id, student_id),
    CONSTRAINT fk_part_session FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_part_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS question_responses (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    student_id INT NOT NULL,
    question_id INT NOT NULL,
    selected_indices VARCHAR(20),
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    points_earned INT NOT NULL DEFAULT 0,
    response_time_ms INT NOT NULL DEFAULT 0,
    is_redeemed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_resp_unique (session_id, student_id, question_id),
    CONSTRAINT fk_resp_session FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resp_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_resp_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS submissions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    student_id INT NOT NULL,
    score INT NOT NULL,
    total_questions INT NOT NULL,
    grade_scale_10 DOUBLE NOT NULL,
    game_points INT NOT NULL DEFAULT 0,
    max_streak INT NOT NULL DEFAULT 0,
    submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_submissions_session FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_submissions_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO users (id, username, password, full_name, role) VALUES
(1, 'teacher1', '123456', 'Thầy Nguyễn Văn An', 'TEACHER'),
(2, 'student1', '123456', 'Trần Minh Khoa', 'STUDENT'),
(3, 'student2', '123456', 'Lê Thu Hà', 'STUDENT');

INSERT IGNORE INTO quizzes (id, title, description, teacher_id, time_limit_minutes) VALUES
(1, 'Kiểm tra Kiến thức Mạng & Hệ thống Phân tán', 'Bộ đề trắc nghiệm tổng hợp về TCP/IP, OSI và kiến trúc phân tán.', 1, 5);

INSERT IGNORE INTO questions (id, quiz_id, content, option_a, option_b, option_c, option_d, correct_index, question_type, correct_indices, time_limit_seconds, explanation) VALUES
(1, 1, 'Trong mô hình OSI, giao thức TCP và UDP hoạt động ở tầng nào?', 'Tầng Mạng (Network Layer)', 'Tầng Liên kết dữ liệu', 'Tầng Giao vận (Transport Layer)', 'Tầng Ứng dụng', 2, 'SINGLE', '2', 30, 'TCP và UDP là hai giao thức cốt lõi của Tầng Giao vận (Transport Layer - Tầng 4 OSI).'),
(2, 1, 'Địa chỉ IPv4 nào sau đây thuộc dải địa chỉ mạng riêng (Private IP) dùng trong mạng LAN?', '8.8.8.8', '172.32.10.5', '192.168.1.25', '11.0.0.1', 2, 'SINGLE', '2', 30, 'Dải 192.168.0.0/16 là dải Private IP phổ biến cho mạng LAN nội bộ.'),
(3, 1, 'Những giao thức nào sau đây hoạt động ở Tầng Ứng dụng (Application Layer)? (Chọn nhiều đáp án)', 'HTTP', 'TCP', 'DNS', 'ARP', 0, 'MULTIPLE', '0,2', 35, 'HTTP và DNS thuộc Tầng Ứng dụng, còn TCP ở Tầng Giao vận và ARP ở tầng Liên kết/Mạng.'),
(4, 1, 'Cổng (Port) mặc định của giao thức HTTP là bao nhiêu?', '21', '80', '443', '3306', 1, 'SINGLE', '1', 25, 'HTTP dùng cổng 80, còn HTTPS dùng cổng 443.'),
(5, 1, 'Quá trình chuyển đổi đối tượng dữ liệu thành luồng byte để truyền qua mạng gọi là gì?', 'Serialization / Marshalling', 'Routing', 'Multiplexing', 'Subnetting', 0, 'SINGLE', '0', 30, 'Serialization (hoặc Marshalling) chuyển đối tượng trong bộ nhớ thành chuỗi byte để truyền tải.'),
(6, 1, 'Giao thức nào đảm bảo truyền dữ liệu tin cậy, đúng thứ tự và kiểm soát tắc nghẽn?', 'UDP', 'ICMP', 'TCP', 'ARP', 2, 'SINGLE', '2', 30, 'TCP là giao thức hướng kết nối, có cơ chế bắt tay 3 bước, ACK và truyền lại gói tin mất.'),
(7, 1, 'Thiết bị nào hoạt động chủ yếu ở Tầng Mạng (Layer 3) để định tuyến gói tin giữa các mạng khác nhau?', 'Hub', 'Repeater', 'Router', 'Switch Layer 2', 2, 'SINGLE', '2', 30, 'Router đọc địa chỉ IP (Layer 3) để tìm đường đi tốt nhất giữa các mạng.'),
(8, 1, 'Những đặc điểm nào đúng với giao thức UDP? (Chọn nhiều đáp án)', 'Không thiết lập kết nối trước', 'Tốc độ nhanh, độ trễ thấp', 'Đảm bảo 100% không mất gói', 'Phù hợp cho video call, game online', 0, 'MULTIPLE', '0,1,3', 35, 'UDP không cần bắt tay kết nối nên nhanh và độ trễ thấp, phù hợp cho stream/game nhưng không đảm bảo tin cậy.'),
(9, 1, 'Lệnh nào trên Windows dùng để kiểm tra địa chỉ IPv4 của máy tính trong mạng LAN?', 'ping', 'ipconfig', 'tracert', 'nslookup', 1, 'SINGLE', '1', 25, 'Lệnh ipconfig hiển thị cấu hình card mạng và địa chỉ IPv4 hiện tại của máy Windows.'),
(10, 1, 'Mặt nạ mạng (Subnet Mask) mặc định của lớp địa chỉ IPv4 lớp C là gì?', '255.0.0.0', '255.255.0.0', '255.255.255.0', '255.255.255.255', 2, 'SINGLE', '2', 30, 'Lớp C có 24 bit NetID nên Subnet Mask mặc định là 255.255.255.0 (/24).');
