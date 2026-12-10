# Hệ Thống Thi Trắc Nghiệm Trực Tuyến Phân Tán phong cách Wayground

Kiến trúc gồm 3 module độc lập:
- `01-rmi-server/`: **Java 17 (Maven) + MySQL JDBC** – Chạy trên **Máy 1 (RMI Server)**: lưu trữ tài khoản, bộ đề, phiên thi, chấm điểm đồng bộ theo phòng và lưu kết quả vào MySQL.
- `02-rmi-client-gateway/`: **Spring Boot 3.2.5 (Java 17, Maven) + Apache POI** – Chạy trên **Máy 2 (RMI Client + REST API)**: tự động phục hồi kết nối RMI (`Naming.lookup`), quét IPv4 LAN thật, đọc file `.xlsx`/`.csv`.
- `03-exam-kotlin-app/`: **Android Kotlin Native** – Chạy trên **Điện thoại Giáo viên & Học sinh** (8 Activities, Material 3, ZXing QR Scanner, Retrofit2).

---

## PHẦN 1: Cài đặt MySQL & Cấu hình `config.properties` (Máy 1)

1. Khởi động **MySQL Server** (XAMPP / MySQL Workbench / Docker) trên Máy 1 ở cổng `3306`.
2. Bạn có thể nạp thủ công `01-rmi-server/src/main/resources/schema.sql` vào MySQL **hoặc bỏ qua** vì `DatabaseInitializer.java` sẽ tự động kiểm tra và chạy `schema.sql` khi RMI Server khởi động lần đầu.
3. Kiểm tra tài khoản MySQL trong `01-rmi-server/src/main/resources/config.properties`:
   ```properties
   server.ip=127.0.0.1
   registry.port=1099
   object.port=1100
   db.url=jdbc:mysql://localhost:3306/rmi_wayground_db?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
   db.user=root
   db.password=
   ```
   *(Tài khoản mẫu có sẵn: Giáo viên `teacher1` / `123456`; Học sinh `student1` / `123456` và `student2` / `123456`.)*

---

## PHẦN 2: Chạy test toàn bộ hệ thống trên 1 máy (`127.0.0.1`)

1. **Terminal 1 — Chạy RMI Server (`01-rmi-server`):**
   ```powershell
   cd 01-rmi-server
   mvn clean compile exec:java
   ```
2. **Terminal 2 — Chạy Spring Boot Gateway (`02-rmi-client-gateway`):**
   ```powershell
   cd 02-rmi-client-gateway
   mvn spring-boot:run
   ```
3. **Android Emulator (`03-exam-kotlin-app`):**
   - Mở `03-exam-kotlin-app` bằng **Android Studio**, chờ Gradle Sync xong và nhấn **Run**.
   - Mặc định app trỏ tới `http://10.0.2.2:8080/` (localhost của máy tính từ Emulator).

---

## PHẦN 3: Triển khai thực tế trên 2 Máy tính + Điện thoại khi báo cáo đồ án

1. **Mẹo kết nối mạng:** Phát **Mobile Hotspot** từ 1 điện thoại cho cả **Máy 1**, **Máy 2** và các điện thoại khác bắt chung mạng LAN (tránh Wi-Fi trường chặn giao tiếp nội bộ).
2. **Tắt Windows Defender Firewall** trên **cả Máy 1 và Máy 2** (hoặc mở Inbound TCP port `1099`, `1100`, `8080`).
3. **Lấy IPv4 của Máy 1:** Trên Máy 1 mở CMD chạy `ipconfig` $\rightarrow$ lấy **IPv4 Address** (ví dụ `192.168.1.15`).
4. **Sửa IP trên Máy 1:** Mở `01-rmi-server/src/main/resources/config.properties`, sửa `server.ip=192.168.1.15` rồi chạy `mvn clean compile exec:java`.
5. **Copy sang Máy 2 & sửa IP:** Copy thư mục `02-rmi-client-gateway` sang Máy 2, sửa `rmi.server.ip=192.168.1.15` trong `02-rmi-client-gateway/src/main/resources/application.properties` rồi chạy `mvn spring-boot:run`.
6. **Build `.apk` cài lên điện thoại:**
   - Mở `03-exam-kotlin-app` trong Android Studio $\rightarrow$ **Build $\rightarrow$ Build Bundle(s) / APK(s) $\rightarrow$ Build APK(s)**.
   - Cài file `.apk` lên điện thoại Giáo viên & Học sinh.
   - Ở màn hình Đăng nhập $\rightarrow$ bấm **Cấu hình IP Server / Quét QR** để nhập IP LAN của Máy 2 (hoặc Giáo viên đăng nhập, mở phòng thi để hiện mã QR, Học sinh bấm **Quét mã QR Phòng Thi** để tự nhận IP Máy 2 và vào thẳng phòng thi).
