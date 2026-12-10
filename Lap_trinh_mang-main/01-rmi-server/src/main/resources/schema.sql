CREATE DATABASE IF NOT EXISTS rmi_wayground_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE rmi_wayground_db;

CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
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
    correct_index INT NOT NULL,
    CONSTRAINT fk_questions_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exam_sessions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    quiz_id INT NOT NULL,
    room_pin VARCHAR(6) NOT NULL UNIQUE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sessions_quiz FOREIGN KEY (quiz_id) REFERENCES quizzes(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS submissions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    student_id INT NOT NULL,
    score INT NOT NULL,
    total_questions INT NOT NULL,
    grade_scale_10 DOUBLE NOT NULL,
    submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_submissions_session FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_submissions_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS session_participants (
    id INT AUTO_INCREMENT PRIMARY KEY,
    session_id INT NOT NULL,
    student_id INT NOT NULL,
    status ENUM('IN_PROGRESS', 'SUBMITTED') NOT NULL DEFAULT 'IN_PROGRESS',
    joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_session_student (session_id, student_id),
    CONSTRAINT fk_participants_session FOREIGN KEY (session_id) REFERENCES exam_sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_participants_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS submission_answers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    submission_id INT NOT NULL,
    question_id INT NOT NULL,
    chosen_index INT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_sub_answers_submission FOREIGN KEY (submission_id) REFERENCES submissions(id) ON DELETE CASCADE,
    CONSTRAINT fk_sub_answers_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO users (id, username, password, full_name, role) VALUES
(1, 'teacher1', '123456', 'Thầy Nguyễn Văn An', 'TEACHER'),
(2, 'student1', '123456', 'Trần Minh Khoa', 'STUDENT'),
(3, 'student2', '123456', 'Lê Thu Hà', 'STUDENT');

INSERT IGNORE INTO quizzes (id, title, description, teacher_id, time_limit_minutes) VALUES
(1, 'Kiểm tra Mạng Máy Tính & Java RMI', 'Bộ đề ôn tập kiến thức Lập trình mạng phân tán với Java RMI và giao thức TCP/IP.', 1, 5);

INSERT IGNORE INTO questions (id, quiz_id, content, option_a, option_b, option_c, option_d, correct_index) VALUES
(1, 1, 'Trong kiến trúc Java RMI, thành phần nào đóng vai trò đại diện (proxy) ở phía Client để đóng gói tham số và gửi yêu cầu qua mạng?', 'Skeleton', 'Stub', 'RMI Registry', 'SocketFactory', 1),
(2, 1, 'Trong mô hình OSI, giao thức TCP và UDP hoạt động ở tầng nào?', 'Tầng Mạng (Network Layer)', 'Tầng Liên kết dữ liệu (Data Link Layer)', 'Tầng Giao vận (Transport Layer)', 'Tầng Ứng dụng (Application Layer)', 2),
(3, 1, 'Để một đối tượng dữ liệu (DTO) có thể truyền qua lời gọi phương thức từ xa trong Java RMI, lớp đó bắt buộc phải implement interface nào?', 'java.rmi.Remote', 'java.lang.Cloneable', 'java.io.Serializable', 'java.lang.Comparable', 2),
(4, 1, 'Cổng mặc định của dịch vụ RMI Registry trong Java là bao nhiêu?', '8080', '1099', '3306', '443', 1),
(5, 1, 'Thuộc tính hệ thống nào cần thiết lập trước khi khởi tạo RMI Registry để tránh lỗi Stub trả về địa chỉ 127.0.0.1 khi triển khai trên 2 máy qua LAN?', 'java.net.preferIPv4Stack', 'java.rmi.server.hostname', 'java.rmi.server.codebase', 'sun.rmi.transport.tcp.responseTimeout', 1),
(6, 1, 'Quá trình chuyển đổi dữ liệu đối tượng thành luồng byte để truyền qua mạng trong RPC/RMI được gọi là gì?', 'Marshalling / Serialization', 'Routing', 'Multiplexing', 'Subnetting', 0),
(7, 1, 'Trong Java RMI, mọi phương thức khai báo trong interface kế thừa java.rmi.Remote đều bắt buộc phải khai báo ném ra ngoại lệ nào?', 'IOException', 'NotBoundException', 'RemoteException', 'ClassNotFoundException', 2),
(8, 1, 'Địa chỉ IPv4 nào sau đây thuộc dải địa chỉ mạng riêng (Private IP) dùng trong mạng LAN?', '8.8.8.8', '172.32.10.5', '192.168.1.25', '11.0.0.1', 2),
(9, 1, 'Mục đích của việc truyền tham số objectPort cố định vào hàm tạo super(objectPort) của lớp kế thừa UnicastRemoteObject là gì?', 'Tăng tốc độ mã hóa SSL', 'Cố định cổng giao tiếp của đối tượng từ xa giúp dễ mở Firewall', 'Tự động cân bằng tải giữa nhiều Server', 'Nén dữ liệu JSON trước khi gửi', 1),
(10, 1, 'Vì sao khi hai máy giao tiếp qua Java RMI cần đảm bảo serialVersionUID và cấu trúc package của lớp DTO giống hệt nhau ở cả Server và Client?', 'Để trình biên dịch không báo lỗi cú pháp SQL', 'Để tránh lỗi InvalidClassException khi giải tuần tự hóa (Deserialization)', 'Để giảm kích thước gói tin UDP', 'Để Android có thể chạy trực tiếp mã byte Java RMI', 1);
