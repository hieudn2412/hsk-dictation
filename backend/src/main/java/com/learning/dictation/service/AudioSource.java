package com.learning.dictation.service;

import java.nio.file.Path;

public record AudioSource(Path path, String sha256) {}
