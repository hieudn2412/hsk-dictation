package com.learning.dictation.controller;

import com.learning.dictation.dto.request.SubmissionRequest;
import com.learning.dictation.dto.response.AnswerResponse;
import com.learning.dictation.dto.response.AttemptPageResponse;
import com.learning.dictation.dto.response.CatalogResponse;
import com.learning.dictation.dto.response.LessonPageResponse;
import com.learning.dictation.dto.response.LessonResponse;
import com.learning.dictation.dto.response.SubmissionResponse;
import com.learning.dictation.service.AttemptService;
import com.learning.dictation.service.AudioSource;
import com.learning.dictation.service.LessonService;
import com.learning.dictation.web.PracticeOwners;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ApiController {
    private final LessonService lessons;
    private final AttemptService attempts;

    @GetMapping("/catalog")
    public ResponseEntity<CatalogResponse> catalog() {
        return ResponseEntity.ok(lessons.catalog());
    }

    @GetMapping("/lessons")
    public ResponseEntity<LessonPageResponse> browse(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size, @RequestParam(required = false) String band,
            @RequestParam(required = false) String hskLevel) {
        return ResponseEntity.ok(lessons.browse(page, size, band, hskLevel));
    }

    @GetMapping("/lessons/{id}")
    public ResponseEntity<LessonResponse> detail(@PathVariable String id) {
        return ResponseEntity.ok(lessons.detail(id));
    }

    @GetMapping("/lessons/{id}/answer")
    public ResponseEntity<AnswerResponse> answer(@PathVariable String id) {
        return ResponseEntity.ok(lessons.answer(id));
    }

    @GetMapping("/lessons/{id}/audio")
    public ResponseEntity<Resource> audio(@PathVariable String id) throws IOException {
        AudioSource source = lessons.audio(id);
        // Keep Resource responses so Spring continues to support byte ranges and seeking.
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("audio/wav"))
                .eTag("\"" + source.sha256() + "\"").body(new FileSystemResource(source.path()));
    }

    @PostMapping("/lessons/{id}/attempts")
    public ResponseEntity<SubmissionResponse> submit(@PathVariable String id, @Valid @RequestBody SubmissionRequest submission,
            HttpSession session, Authentication authentication) {
        return ResponseEntity.ok(attempts.submit(id, submission.getAnswer(), PracticeOwners.resolve(session, authentication)));
    }

    @GetMapping("/attempts")
    public ResponseEntity<AttemptPageResponse> history(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size, HttpSession session, Authentication authentication) {
        return ResponseEntity.ok(attempts.history(PracticeOwners.resolve(session, authentication), page, size));
    }
}
