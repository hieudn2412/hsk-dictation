package com.learning.dictation.exception;

public class InvalidAnswerException extends RuntimeException {
    public InvalidAnswerException() { super("Hãy nhập ít nhất một chữ"); }
}
