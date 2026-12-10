package com.learning.dictation.exception;

import com.learning.dictation.dto.response.ErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler({LessonNotFoundException.class, AudioNotFoundException.class})
    ResponseEntity<ErrorResponse> notFound(RuntimeException error) {
        return ResponseEntity.status(404).body(new ErrorResponse(error.getMessage()));
    }

    @ExceptionHandler({InvalidLessonQueryException.class, InvalidAnswerException.class, InvalidPageException.class})
    ResponseEntity<ErrorResponse> badRequest(RuntimeException error) {
        return ResponseEntity.badRequest().body(new ErrorResponse(error.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> status(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(new ErrorResponse(error.getReason() == null ? "Yêu cầu không hợp lệ" : error.getReason()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException error) {
        return ResponseEntity.badRequest().body(new ErrorResponse("Câu trả lời cần từ 1 đến 256 ký tự"));
    }
}
