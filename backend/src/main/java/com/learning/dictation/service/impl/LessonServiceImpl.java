package com.learning.dictation.service.impl;

import com.learning.dictation.config.DatasetSettings;
import com.learning.dictation.dto.response.AnswerResponse;
import com.learning.dictation.dto.response.BandCountResponse;
import com.learning.dictation.dto.response.CatalogResponse;
import com.learning.dictation.dto.response.HskLevelResponse;
import com.learning.dictation.dto.response.LessonPageResponse;
import com.learning.dictation.dto.response.LessonResponse;
import com.learning.dictation.entity.Lesson;
import com.learning.dictation.exception.AudioNotFoundException;
import com.learning.dictation.exception.InvalidLessonQueryException;
import com.learning.dictation.mapper.LessonMapper;
import com.learning.dictation.repository.LessonRepository;
import com.learning.dictation.service.AudioSource;
import com.learning.dictation.service.LessonLookup;
import com.learning.dictation.service.LessonService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LessonServiceImpl implements LessonService {
    private final LessonRepository lessons;
    private final LessonLookup lookup;
    private final LessonMapper mapper;
    private final DatasetSettings settings;
    private static final List<String> BANDS = List.of("short", "medium", "long");

    @Override
    public CatalogResponse catalog() {
        LessonRepository.CatalogCounts counts = lessons.countCatalog(settings.isIncludePending());
        List<HskLevelResponse> levels = List.of(new HskLevelResponse(1, counts.getLevel1()), new HskLevelResponse(2, counts.getLevel2()));
        return new CatalogResponse(counts.getTotal(), settings.isIncludePending(), settings.getSourceName(),
                settings.getSourceLicense(), settings.getSourceUrl(), settings.getSourceAttribution(), "3.0", levels,
                "project_transcription", bandCounts());
    }

    /** Every level × band pair, including zero counts, so clients can disable empty filters. */
    private List<BandCountResponse> bandCounts() {
        List<LessonRepository.BandCount> rows = lessons.countBands(settings.isIncludePending());
        List<BandCountResponse> result = new ArrayList<>();
        for (int level : new int[]{1, 2}) {
            for (String band : BANDS) {
                long total = rows.stream()
                        .filter(row -> row.getHskLevel() != null && row.getHskLevel() == level && band.equals(row.getBand()))
                        .mapToLong(LessonRepository.BandCount::getTotal).sum();
                result.add(new BandCountResponse(level, band, total));
            }
        }
        return result;
    }

    @Override
    public LessonPageResponse browse(int page, int size, String band, String hskLevel) {
        if (page < 0 || size < 1 || size > 50 || (band != null && !BANDS.contains(band))
                || (hskLevel != null && !List.of("1", "2").contains(hskLevel))) {
            throw new InvalidLessonQueryException();
        }
        Page<Lesson> result = lessons.browse(band, hskLevel == null ? null : Integer.valueOf(hskLevel),
                settings.isIncludePending(), PageRequest.of(page, size, Sort.by("id")));
        return new LessonPageResponse(result.map(mapper::toResponse).getContent(), result.getTotalElements(), result.getTotalPages(), page);
    }

    @Override
    public LessonResponse detail(String id) { return mapper.toResponse(lookup.findVisible(id)); }

    @Override
    public AnswerResponse answer(String id) { return mapper.toAnswerResponse(lookup.findVisible(id)); }

    @Override
    public AudioSource audio(String id) throws IOException {
        Lesson lesson = lookup.findVisible(id);
        Path directory = settings.getDirectory();
        Path file = directory.resolve(lesson.getAudioFile()).normalize();
        if (!file.startsWith(directory) || !Files.isRegularFile(file)
                || !file.toRealPath().startsWith(directory.toRealPath())) {
            throw new AudioNotFoundException();
        }
        return new AudioSource(file, lesson.getAudioSha256());
    }
}
