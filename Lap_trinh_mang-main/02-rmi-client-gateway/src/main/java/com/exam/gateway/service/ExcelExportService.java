package com.exam.gateway.service;

import com.exam.rmi.ExamResultDTO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

@Service
public class ExcelExportService {

    public byte[] exportLeaderboard(String roomPin, List<ExamResultDTO> results) throws IOException {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("BangDiem_" + roomPin);

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.VIOLET.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers = {"Hạng", "Họ và tên", "Số câu đúng", "Tổng số câu", "Điểm hệ 10", "Thời gian nộp"};
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (ExamResultDTO item : results) {
                Row row = sheet.createRow(rowIdx);
                row.createCell(0).setCellValue(rowIdx);
                row.createCell(1).setCellValue(item.getStudentName() != null ? item.getStudentName() : "");
                row.createCell(2).setCellValue(item.getScore());
                row.createCell(3).setCellValue(item.getTotalQuestions());
                row.createCell(4).setCellValue(item.getGradeScale10());
                row.createCell(5).setCellValue(item.getSubmittedAt() != null ? item.getSubmittedAt() : "");
                rowIdx++;
            }

            int[] colWidths = {8 * 256, 28 * 256, 14 * 256, 14 * 256, 14 * 256, 20 * 256};
            for (int i = 0; i < headers.length; i++) {
                sheet.setColumnWidth(i, colWidths[i]);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }
}

