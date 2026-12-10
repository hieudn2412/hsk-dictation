package com.learning.dictation.exception;

public class InvalidPageException extends RuntimeException {
    public InvalidPageException() { super("Trang không hợp lệ: page ≥ 0, size từ 1 đến 50"); }
}
