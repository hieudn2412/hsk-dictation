package com.learning.dictation.exception;

public class EmailAlreadyUsedException extends RuntimeException {
    public EmailAlreadyUsedException() { super("Email này đã được đăng ký"); }
}
