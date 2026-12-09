package com.learning.dictation.exception;

public class LessonNotFoundException extends RuntimeException {
    public LessonNotFoundException() { super("Không tìm thấy bài"); }
}
