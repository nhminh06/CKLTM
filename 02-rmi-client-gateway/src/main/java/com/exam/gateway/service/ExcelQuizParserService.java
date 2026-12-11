package com.exam.gateway.service;

import com.exam.rmi.ExamResultDTO;
import com.exam.rmi.QuestionDTO;
import com.exam.rmi.SessionAnalyticsDTO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Handles 8-column NodeQuiz Excel/CSV import with row-level validation,
 * template generation, and post-game .xlsx report export.
 *
 * Columns:
 * 0: Nội dung câu hỏi | 1: Đáp án A | 2: Đáp án B | 3: Đáp án C | 4: Đáp án D
 * 5: Đáp án đúng (A/B/C/D, 1/2/3/4, or A,C) | 6: Thời gian (giây) | 7: Giải thích
 */
@Service
public class ExcelQuizParserService {

    public List<QuestionDTO> parse(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File tải lên bị trống.");
        }
        String fileName = file.getOriginalFilename() != null
                ? file.getOriginalFilename().toLowerCase(Locale.ROOT)
                : "";

        List<String[]> rows;
        if (fileName.endsWith(".csv")) {
            rows = readCsvRows(file.getInputStream());
        } else if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) {
            rows = readExcelRows(file.getInputStream());
        } else {
            throw new IllegalArgumentException("Chỉ hỗ trợ định dạng file .xlsx, .xls hoặc .csv");
        }

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("File không có dữ liệu câu hỏi nào.");
        }

        List<QuestionDTO> questions = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2; // 1-based accounting for header row
            String[] cols = rows.get(i);
            String content = safeCol(cols, 0);
            String optA = safeCol(cols, 1);
            String optB = safeCol(cols, 2);
            String optC = safeCol(cols, 3);
            String optD = safeCol(cols, 4);
            String correctRaw = safeCol(cols, 5);
            String timeRaw = safeCol(cols, 6);
            String explanation = safeCol(cols, 7);

            if (content.isEmpty() && optA.isEmpty() && optB.isEmpty() && optC.isEmpty() && optD.isEmpty()) {
                continue;
            }

            if (content.isEmpty()) errors.add("Dòng " + rowNum + ": Thiếu nội dung câu hỏi.");
            if (optA.isEmpty()) errors.add("Dòng " + rowNum + ": Thiếu đáp án A.");
            if (optB.isEmpty()) errors.add("Dòng " + rowNum + ": Thiếu đáp án B.");
            if (optC.isEmpty()) errors.add("Dòng " + rowNum + ": Thiếu đáp án C.");
            if (optD.isEmpty()) errors.add("Dòng " + rowNum + ": Thiếu đáp án D.");

            List<Integer> correctIndices = parseCorrectIndices(correctRaw);
            if (correctIndices == null || correctIndices.isEmpty()) {
                errors.add("Dòng " + rowNum + ": Đáp án đúng '" + correctRaw + "' không hợp lệ (chỉ nhận A, B, C, D hoặc nhiều đáp án như A,C).");
            }

            int timeSec = 30;
            if (!timeRaw.isEmpty()) {
                try {
                    timeSec = Integer.parseInt(timeRaw);
                    if (timeSec < 5 || timeSec > 300) {
                        errors.add("Dòng " + rowNum + ": Thời gian phải từ 5 đến 300 giây.");
                    }
                } catch (NumberFormatException ex) {
                    errors.add("Dòng " + rowNum + ": Thời gian '" + timeRaw + "' phải là số nguyên.");
                }
            }

            if (errors.isEmpty() && correctIndices != null) {
                String qType = correctIndices.size() > 1 ? "MULTIPLE" : "SINGLE";
                questions.add(new QuestionDTO(
                        0,
                        content,
                        Arrays.asList(optA, optB, optC, optD),
                        correctIndices.get(0),
                        qType,
                        correctIndices,
                        timeSec,
                        explanation
                ));
            }
        }

        if (!errors.isEmpty()) {
            int limit = Math.min(errors.size(), 5);
            throw new IllegalArgumentException(String.join("\n", errors.subList(0, limit)));
        }

        if (questions.isEmpty()) {
            throw new IllegalArgumentException("Không đọc được câu hỏi hợp lệ nào từ file.");
        }
        return questions;
    }

    public byte[] generateTemplateWorkbook() throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Mau_De_NodeQuiz");

            String[] headers = {
                    "Nội dung câu hỏi", "Đáp án A", "Đáp án B", "Đáp án C", "Đáp án D",
                    "Đáp án đúng", "Thời gian (giây)", "Giải thích"
            };
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) {
                headerRow.createCell(c).setCellValue(headers[c]);
            }

            Row sample1 = sheet.createRow(1);
            sample1.createCell(0).setCellValue("Thủ đô của Việt Nam là gì?");
            sample1.createCell(1).setCellValue("TP. Hồ Chí Minh");
            sample1.createCell(2).setCellValue("Hà Nội");
            sample1.createCell(3).setCellValue("Đà Nẵng");
            sample1.createCell(4).setCellValue("Huế");
            sample1.createCell(5).setCellValue("B");
            sample1.createCell(6).setCellValue(30);
            sample1.createCell(7).setCellValue("Hà Nội là thủ đô của nước Cộng hòa Xã hội Chủ nghĩa Việt Nam.");

            Row sample2 = sheet.createRow(2);
            sample2.createCell(0).setCellValue("Những số nào sau đây là số nguyên tố? (Chọn nhiều)");
            sample2.createCell(1).setCellValue("2");
            sample2.createCell(2).setCellValue("4");
            sample2.createCell(3).setCellValue("5");
            sample2.createCell(4).setCellValue("9");
            sample2.createCell(5).setCellValue("A,C");
            sample2.createCell(6).setCellValue(35);
            sample2.createCell(7).setCellValue("2 và 5 là số nguyên tố; 4 và 9 là hợp số.");

            for (int c = 0; c < headers.length; c++) {
                sheet.autoSizeColumn(c);
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    public byte[] generateResultsWorkbook(SessionAnalyticsDTO analytics) throws IOException {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet summary = wb.createSheet("Tong_Quan");
            Row r0 = summary.createRow(0);
            r0.createCell(0).setCellValue("Tên bài thi");
            r0.createCell(1).setCellValue(analytics.getQuizTitle());

            Row r1 = summary.createRow(1);
            r1.createCell(0).setCellValue("Mã phòng");
            r1.createCell(1).setCellValue(analytics.getRoomPin());

            Row r2 = summary.createRow(2);
            r2.createCell(0).setCellValue("Sĩ số tham gia");
            r2.createCell(1).setCellValue(analytics.getTotalParticipants());

            Row r3 = summary.createRow(3);
            r3.createCell(0).setCellValue("Tỷ lệ chính xác chung (%)");
            r3.createCell(1).setCellValue(analytics.getClassAccuracyPercent());

            Row r4 = summary.createRow(4);
            r4.createCell(0).setCellValue("Câu hỏi khó nhất");
            r4.createCell(1).setCellValue(analytics.getToughQuestionContent() + " (Sai " + analytics.getToughQuestionWrongRate() + "%)");
            summary.autoSizeColumn(0);
            summary.autoSizeColumn(1);

            Sheet board = wb.createSheet("Bang_Diem");
            String[] cols = {"Hạng", "Họ tên thí sinh", "Số câu đúng", "Tổng câu", "Điểm hệ 10", "Điểm Game", "Streak tối đa", "Thời gian"};
            Row h = board.createRow(0);
            for (int c = 0; c < cols.length; c++) {
                h.createCell(c).setCellValue(cols[c]);
            }

            List<ExamResultDTO> list = analytics.getLeaderboard();
            for (int i = 0; i < list.size(); i++) {
                ExamResultDTO item = list.get(i);
                Row row = board.createRow(i + 1);
                row.createCell(0).setCellValue(i + 1);
                row.createCell(1).setCellValue(item.getStudentName());
                row.createCell(2).setCellValue(item.getScore());
                row.createCell(3).setCellValue(item.getTotalQuestions());
                row.createCell(4).setCellValue(item.getGradeScale10());
                row.createCell(5).setCellValue(item.getGamePoints());
                row.createCell(6).setCellValue(item.getMaxStreak());
                row.createCell(7).setCellValue(item.getSubmittedAt());
            }
            for (int c = 0; c < cols.length; c++) {
                board.autoSizeColumn(c);
            }

            wb.write(out);
            return out.toByteArray();
        }
    }

    private List<String[]> readExcelRows(InputStream in) throws IOException {
        List<String[]> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            boolean firstRow = true;
            for (Row row : sheet) {
                if (firstRow) {
                    firstRow = false;
                    continue;
                }
                String[] cols = new String[8];
                for (int c = 0; c < 8; c++) {
                    Cell cell = row.getCell(c);
                    cols[c] = cell == null ? "" : formatter.formatCellValue(cell).trim();
                }
                rows.add(cols);
            }
        }
        return rows;
    }

    private List<String[]> readCsvRows(InputStream in) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            boolean firstRow = true;
            while ((line = reader.readLine()) != null) {
                if (firstRow) {
                    firstRow = false;
                    continue;
                }
                if (line.trim().isEmpty()) continue;
                List<String> tokens = splitCsvLine(line);
                String[] cols = new String[8];
                for (int c = 0; c < 8; c++) {
                    cols[c] = c < tokens.size() ? tokens.get(c).trim() : "";
                }
                rows.add(cols);
            }
        }
        return rows;
    }

    private List<Integer> parseCorrectIndices(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String[] parts = raw.trim().toUpperCase(Locale.ROOT).split("[,;\\s]+");
        Set<Integer> set = new TreeSet<>();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            switch (p) {
                case "A":
                case "1":
                    set.add(0);
                    break;
                case "B":
                case "2":
                    set.add(1);
                    break;
                case "C":
                case "3":
                    set.add(2);
                    break;
                case "D":
                case "4":
                    set.add(3);
                    break;
                default:
                    return null;
            }
        }
        return set.isEmpty() ? null : new ArrayList<>(set);
    }

    private String safeCol(String[] cols, int idx) {
        return idx < cols.length && cols[idx] != null ? cols[idx].trim() : "";
    }

    private List<String> splitCsvLine(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) {
                tokens.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        tokens.add(current.toString());
        return tokens;
    }
}
