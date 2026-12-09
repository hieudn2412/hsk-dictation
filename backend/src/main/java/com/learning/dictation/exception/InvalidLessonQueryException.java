package com.learning.dictation.exception;

public class InvalidLessonQueryException extends RuntimeException {
    public InvalidLessonQueryException() { super("Bộ lọc hoặc phân trang không hợp lệ"); }
}
