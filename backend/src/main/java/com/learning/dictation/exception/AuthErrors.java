package com.learning.dictation.exception;

import com.learning.dictation.controller.AuthController;
import com.learning.dictation.dto.response.ErrorResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Error messages for the auth endpoints; runs before {@link ApiErrors}, whose messages are about answers. */
@RestControllerAdvice(assignableTypes = AuthController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthErrors {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException error) {
        FieldError field = error.getBindingResult().getFieldError();
        String message = switch (field == null ? "" : field.getField()) {
            case "email" -> "Email không hợp lệ";
            case "password" -> "Mật khẩu cần từ 8 đến 72 ký tự";
            case "displayName" -> "Tên hiển thị tối đa 60 ký tự";
            default -> "Thông tin chưa hợp lệ";
        };
        return ResponseEntity.badRequest().body(new ErrorResponse(message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException error) {
        return ResponseEntity.badRequest().body(new ErrorResponse("Thông tin chưa hợp lệ"));
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    ResponseEntity<ErrorResponse> invalid(InvalidRegistrationException error) {
        return ResponseEntity.badRequest().body(new ErrorResponse(error.getMessage()));
    }

    @ExceptionHandler(EmailAlreadyUsedException.class)
    ResponseEntity<ErrorResponse> conflict(EmailAlreadyUsedException error) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(error.getMessage()));
    }

    /** Same message for unknown e-mail, wrong password and Google-only accounts. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ErrorResponse> unauthorized(AuthenticationException error) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorResponse("Email hoặc mật khẩu không đúng"));
    }
}
