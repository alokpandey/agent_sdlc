package com.example.mathapi.controller;

import com.example.mathapi.model.MathRequest;
import com.example.mathapi.model.MathResponse;
import com.example.mathapi.service.MathService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/math")
public class MathController {

    @Autowired
    private MathService mathService;

    // FIXED: Use Spring Boot configuration instead of hardcoded password
    @Value("${db.url:jdbc:mysql://localhost:3306/mathdb}")
    private String dbUrl;

    @Value("${db.username:root}")
    private String dbUsername;

    @Value("${db.password:}")
    private String dbPassword;

    /**
     * Validates the request object
     */
    private void validateRequest(MathRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
    }

    @PostMapping("/add")
    public ResponseEntity<?> add(@RequestBody MathRequest request) {
        try {
            validateRequest(request);
            double result = mathService.add(request.getOperand1(), request.getOperand2());
            return ResponseEntity.ok(new MathResponse(result, "addition"));
        } catch (IllegalArgumentException | ArithmeticException e) {
            return createErrorResponse(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return createErrorResponse("Internal server error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/subtract")
    public ResponseEntity<?> subtract(@RequestBody MathRequest request) {
        try {
            validateRequest(request);
            double result = mathService.subtract(request.getOperand1(), request.getOperand2());
            return ResponseEntity.ok(new MathResponse(result, "subtraction"));
        } catch (IllegalArgumentException | ArithmeticException e) {
            return createErrorResponse(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return createErrorResponse("Internal server error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/multiply")
    public ResponseEntity<?> multiply(@RequestBody MathRequest request) {
        try {
            validateRequest(request);
            double result = mathService.multiply(request.getOperand1(), request.getOperand2());
            return ResponseEntity.ok(new MathResponse(result, "multiplication"));
        } catch (IllegalArgumentException | ArithmeticException e) {
            return createErrorResponse(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return createErrorResponse("Internal server error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/divide")
    public ResponseEntity<?> divide(@RequestBody MathRequest request) {
        try {
            validateRequest(request);
            double result = mathService.divide(request.getOperand1(), request.getOperand2());
            return ResponseEntity.ok(new MathResponse(result, "division"));
        } catch (IllegalArgumentException | ArithmeticException e) {
            return createErrorResponse(e.getMessage(), HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            return createErrorResponse("Internal server error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // FIXED: SQL Injection prevented with PreparedStatement and resource leak fixed with try-with-resources
    @GetMapping("/history/{userId}")
    public ResponseEntity<?> getHistory(@PathVariable String userId) {
        // Use try-with-resources to automatically close Connection, PreparedStatement, and ResultSet
        try (Connection conn = DriverManager.getConnection(dbUrl, dbUsername, dbPassword);
             PreparedStatement pstmt = conn.prepareStatement("SELECT * FROM calculations WHERE user_id = ?")) {

            // Use parameterized query to prevent SQL injection
            pstmt.setString(1, userId);

            try (ResultSet rs = pstmt.executeQuery()) {
                Map<String, String> response = new HashMap<>();
                response.put("message", "History retrieved for user: " + userId);
                return ResponseEntity.ok(response);
            }
        } catch (Exception e) {
            return createErrorResponse("Database error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // FIXED: Command injection prevented by using Java file operations instead of Runtime.exec
    @GetMapping("/export/{filename}")
    public ResponseEntity<?> exportResults(@PathVariable String filename) {
        try {
            // Validate filename to prevent path traversal attacks
            if (filename == null || filename.isEmpty()) {
                return createErrorResponse("Filename cannot be empty", HttpStatus.BAD_REQUEST);
            }

            // Remove any directory traversal attempts and dangerous characters
            String sanitizedFilename = filename.replaceAll("[^a-zA-Z0-9_-]", "");

            if (sanitizedFilename.isEmpty()) {
                return createErrorResponse("Invalid filename", HttpStatus.BAD_REQUEST);
            }

            // Use Java NIO for safe file operations instead of Runtime.exec
            Path logPath = Paths.get("/var/log/math", sanitizedFilename + ".log");

            // Ensure the resolved path is still within the allowed directory
            Path logDir = Paths.get("/var/log/math").toRealPath();
            if (!logPath.toRealPath().startsWith(logDir)) {
                return createErrorResponse("Access denied", HttpStatus.FORBIDDEN);
            }

            // Check if file exists
            if (!Files.exists(logPath)) {
                return createErrorResponse("Log file not found", HttpStatus.NOT_FOUND);
            }

            Map<String, String> response = new HashMap<>();
            response.put("message", "Export completed for: " + sanitizedFilename);
            return ResponseEntity.ok(response);
        } catch (IOException e) {
            return createErrorResponse("Export error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (Exception e) {
            return createErrorResponse("Export error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Creates a standardized error response
     */
    private ResponseEntity<Map<String, String>> createErrorResponse(String message, HttpStatus status) {
        Map<String, String> error = new HashMap<>();
        error.put("error", message);
        error.put("status", String.valueOf(status.value()));
        return ResponseEntity.status(status).body(error);
    }
}

