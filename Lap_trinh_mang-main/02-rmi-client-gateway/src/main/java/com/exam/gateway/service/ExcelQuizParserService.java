package com.exam.gateway.service;

import com.exam.rmi.QuestionDTO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Parses .xlsx and .csv quiz files in Wayground format:
 * Col 0: Question | Col 1: A | Col 2: B | Col 3: C | Col 4: D | Col 5: Correct (A/B/C/D or 1/2/3/4).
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

        List<QuestionDTO> questions;
        if (fileName.endsWith(".csv")) {
            questions = parseCsv(file.getInputStream());
        } else if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) {
            questions = parseExcel(file.getInputStream());
        } else {
            throw new IllegalArgumentException("Chỉ hỗ trợ định dạng file .xlsx, .xls hoặc .csv");
        }

        if (questions.isEmpty()) {
            throw new IllegalArgumentException("Không đọc được câu hỏi hợp lệ nào từ file.");
        }
        return questions;
    }

    private List<QuestionDTO> parseExcel(InputStream inputStream) throws IOException {
        List<QuestionDTO> result = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();

        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            boolean firstRow = true;

            for (Row row : sheet) {
                if (firstRow) {
                    firstRow = false;
                    continue;
                }
                String content = getCellText(row.getCell(0), formatter);
                String optA = getCellText(row.getCell(1), formatter);
                String optB = getCellText(row.getCell(2), formatter);
                String optC = getCellText(row.getCell(3), formatter);
                String optD = getCellText(row.getCell(4), formatter);
                String correctRaw = getCellText(row.getCell(5), formatter);

                if (content.isEmpty() && optA.isEmpty() && optB.isEmpty() && optC.isEmpty() && optD.isEmpty() && correctRaw.isEmpty()) {
                    continue;
                }
                if (content.isEmpty() || optA.isEmpty() || optB.isEmpty() || optC.isEmpty() || optD.isEmpty()) {
                    throw new IllegalArgumentException("Dòng " + (row.getRowNum() + 1) + ": thiếu câu hỏi hoặc lựa chọn.");
                }
                int correctIndex = parseCorrectIndex(correctRaw, row.getRowNum() + 1);
                result.add(new QuestionDTO(0, content, Arrays.asList(optA, optB, optC, optD), correctIndex));
            }
        }
        return result;
    }

    private List<QuestionDTO> parseCsv(InputStream inputStream) throws IOException {
        List<QuestionDTO> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            boolean firstRow = true;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (firstRow) {
                    firstRow = false;
                    continue;
                }
                if (line.trim().isEmpty()) {
                    continue;
                }
                List<String> cols = splitCsvLine(line);
                if (cols.size() < 6) {
                    throw new IllegalArgumentException("Dòng " + lineNumber + ": thiếu cột đáp án.");
                }
                String content = cols.get(0).trim();
                String optA = cols.get(1).trim();
                String optB = cols.get(2).trim();
                String optC = cols.get(3).trim();
                String optD = cols.get(4).trim();
                String correctRaw = cols.get(5).trim();

                if (content.isEmpty() || optA.isEmpty() || optB.isEmpty() || optC.isEmpty() || optD.isEmpty()) {
                    throw new IllegalArgumentException("Dòng " + lineNumber + ": thiếu câu hỏi hoặc lựa chọn.");
                }
                int correctIndex = parseCorrectIndex(correctRaw, lineNumber);
                result.add(new QuestionDTO(0, content, Arrays.asList(optA, optB, optC, optD), correctIndex));
            }
        }
        return result;
    }

    private String getCellText(Cell cell, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private int parseCorrectIndex(String raw, int row) {
        String val = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        switch (val) {
            case "A":
            case "1":
                return 0;
            case "B":
            case "2":
                return 1;
            case "C":
            case "3":
                return 2;
            case "D":
            case "4":
                return 3;
            default:
                throw new IllegalArgumentException("Dòng " + row + ": đáp án [" + raw + "] không hợp lệ. Hãy nhập A–D hoặc 1–4.");
        }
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
