package com.musiccollection.manager.controller;

import com.musiccollection.manager.service.Problem;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ErrorHandler {
    @ExceptionHandler(Problem.class)
    public ResponseEntity<Map<String,String>> domain(Problem problem) {
        return ResponseEntity.status(problem.status).body(Map.of("message", problem.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String,String> validation(MethodArgumentNotValidException ex) {
        var field = ex.getBindingResult().getFieldErrors().getFirst();
        return Map.of("message", field.getField() + " " + field.getDefaultMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String,String> malformed() {
        return Map.of("message", "The request contains invalid or unrecognized values.");
    }
}
