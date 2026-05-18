package com.example.mathapi.controller;

import com.example.mathapi.model.MathRequest;
import com.example.mathapi.model.MathResponse;
import com.example.mathapi.service.MathService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    // FIXED: Moved to environment variables/application properties
    @Value("${db.url:jdbc:mysql://localhost:3306/mathdb}")
    private String dbUrl;

    @Value("${db.username:root}")
    private String dbUsername;

    @Value("${db.password:}")
    private String dbPassword;

    @Value("${export.log.directory:/var/log/math}")
    private String exportLogDirectory;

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
        // Use try-with-resources to automatically close Connection, PreparedStatement, and ResultSet
        try (Connection conn = DriverManager.getConnection(dbUrl, dbUsername, dbPassword);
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

    // FIXED: Command Injection prevented by validating input and using Java File APIs
    @GetMapping("/export/{filename}")
    public ResponseEntity<?> exportResults(@PathVariable String filename) {
        try {
            // Validate filename to prevent path traversal and command injection
            if (filename == null || filename.trim().isEmpty()) {
                return createErrorResponse("Filename cannot be empty", HttpStatus.BAD_REQUEST);
            }

            // Remove any path separators and special characters to prevent directory traversal
            String sanitizedFilename = filename.replaceAll("[^a-zA-Z0-9_-]", "");

            if (sanitizedFilename.isEmpty() || !sanitizedFilename.equals(filename)) {
                return createErrorResponse("Invalid filename. Only alphanumeric characters, hyphens, and underscores are allowed", HttpStatus.BAD_REQUEST);
            }

            // Use Java File APIs instead of executing OS commands
            Path logFilePath = Paths.get(exportLogDirectory, sanitizedFilename + ".log");

            // Verify the file is within the allowed directory (prevent path traversal)
            Path normalizedPath = logFilePath.normalize();
            if (!normalizedPath.startsWith(Paths.get(exportLogDirectory).normalize())) {
                return createErrorResponse("Access denied: Invalid file path", HttpStatus.FORBIDDEN);
            }

            // Check if file exists
            if (!Files.exists(normalizedPath)) {
                return createErrorResponse("Log file not found: " + sanitizedFilename, HttpStatus.NOT_FOUND);
            }

            // Read file using Java APIs instead of executing shell commands
            String content = Files.readString(normalizedPath);

            Map<String, String> response = new HashMap<>();
            response.put("message", "Export completed for: " + sanitizedFilename);
            response.put("contentLength", String.valueOf(content.length()));
            return ResponseEntity.ok(response);
        } catch (IOException e) {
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

