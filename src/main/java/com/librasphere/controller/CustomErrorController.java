package com.librasphere.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDateTime;
import java.util.Map;

@Controller
public class CustomErrorController implements ErrorController {

    @RequestMapping("/error")
    public Object handleError(HttpServletRequest request) {
        Object statusAttr = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int statusCode = statusAttr != null ? Integer.parseInt(statusAttr.toString()) : 500;
        String origUri = String.valueOf(request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI));

        if (origUri.startsWith("/api/")) {
            HttpStatus status = HttpStatus.resolve(statusCode);
            return ResponseEntity.status(statusCode)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "timestamp", LocalDateTime.now().toString(),
                            "status", statusCode,
                            "error", status != null ? status.getReasonPhrase() : "Error",
                            "message", statusCode == 404 ? "API endpoint not found." : "Request failed.",
                            "path", origUri
                    ));
        }

        if (statusCode == 403) {
            return "forward:/access-denied.html";
        }
        if (statusCode == 404) {
            return "forward:/404.html";
        }
        return "forward:/404.html";
    }
}
