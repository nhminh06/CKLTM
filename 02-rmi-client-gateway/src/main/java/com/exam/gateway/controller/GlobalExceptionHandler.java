package com.exam.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.rmi.RemoteException;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", ex.getMessage() != null ? ex.getMessage() : "Dữ liệu không hợp lệ"));
    }

    @ExceptionHandler(RemoteException.class)
    public ResponseEntity<Map<String, String>> handleRemoteException(RemoteException ex) {
        String message = extractCleanMessage(ex);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", message));
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleStatus(org.springframework.web.server.ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", "Bạn không có quyền thực hiện thao tác này."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleGeneralException(Exception ex) {
        String message = extractCleanMessage(ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", message));
    }

    private String extractCleanMessage(Throwable ex) {
        Throwable curr = ex;
        while (curr.getCause() != null && curr.getCause() != curr) {
            curr = curr.getCause();
        }
        String msg = curr.getMessage();
        if (msg == null || msg.isBlank()) {
            return "Lỗi xử lý từ máy chủ";
        }
        // Strip Java RMI wrapper prefix if present
        int marker = msg.lastIndexOf("RemoteException:");
        if (marker >= 0) {
            msg = msg.substring(marker + "RemoteException:".length()).trim();
        }
        return msg;
    }
}
