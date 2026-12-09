package com.learning.dictation.exception;

public class AudioNotFoundException extends RuntimeException {
    public AudioNotFoundException() { super("Không tìm thấy audio"); }
}
