package com.learning.dictation.service;

import com.learning.dictation.dto.response.AnswerResponse;
import com.learning.dictation.dto.response.CatalogResponse;
import com.learning.dictation.dto.response.LessonPageResponse;
import com.learning.dictation.dto.response.LessonResponse;
import java.io.IOException;

public interface LessonService {
    CatalogResponse catalog();
    LessonPageResponse browse(int page, int size, String band, String hskLevel);
    LessonResponse detail(String id);
    AnswerResponse answer(String id);
    AudioSource audio(String id) throws IOException;
}
