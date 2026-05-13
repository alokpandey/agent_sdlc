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
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/math")
public class MathController {

    @Autowired
    private MathService mathService;

    // FIXED: Using environment variable instead of hardcoded password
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

    // FIXED: SQL Injection prevented using PreparedStatement
    // FIXED: Resource leak prevented using try-with-resources
    @GetMapping("/history/{userId}")
    public ResponseEntity<?> getHistory(@PathVariable String userId) {
        // Use try-with-resources to ensure proper resource cleanup
        try (Connection conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/mathdb",
                "root",
                dbPassword);
             PreparedStatement stmt = conn.prepareStatement("SELECT * FROM calculations WHERE user_id = ?")) {

            // Use parameterized query to prevent SQL injection
            stmt.setString(1, userId);

            try (ResultSet rs = stmt.executeQuery()) {
                Map<String, String> response = new HashMap<>();
                response.put("message", "History retrieved for user: " + userId);
                return ResponseEntity.ok(response);
            }
        } catch (Exception e) {
            return createErrorResponse("Database error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    // FIXED: Command Injection prevented by validating input and using safe file operations
    @GetMapping("/export/{filename}")
    public ResponseEntity<?> exportResults(@PathVariable String filename) {
        try {
            // Validate filename to prevent directory traversal and command injection
            // Only allow alphanumeric characters, hyphens, and underscores
            if (!Pattern.matches("^[a-zA-Z0-9_-]+$", filename)) {
                return createErrorResponse("Invalid filename format", HttpStatus.BAD_REQUEST);
            }

            // Use safe file operations instead of Runtime.exec
            Path logPath = Paths.get("/var/log/math", filename + ".log");

            // Prevent directory traversal by checking the resolved path
            Path basePath = Paths.get("/var/log/math").toAbsolutePath().normalize();
            Path resolvedPath = logPath.toAbsolutePath().normalize();

            if (!resolvedPath.startsWith(basePath)) {
                return createErrorResponse("Invalid file path", HttpStatus.BAD_REQUEST);
            }

            // Check if file exists
            File logFile = resolvedPath.toFile();
            if (!logFile.exists() || !logFile.isFile()) {
                return createErrorResponse("Log file not found", HttpStatus.NOT_FOUND);
            }

            // Read file safely using Java NIO (instead of executing shell commands)
            String content = Files.readString(resolvedPath);

            Map<String, String> response = new HashMap<>();
            response.put("message", "Export completed for: " + filename);
            response.put("fileSize", String.valueOf(logFile.length()));
            return ResponseEntity.ok(response);
        } catch (IOException e) {
            return createErrorResponse("File read error: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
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

