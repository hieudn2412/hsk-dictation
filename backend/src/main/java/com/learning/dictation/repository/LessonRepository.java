package com.learning.dictation.repository;

import com.learning.dictation.entity.Lesson;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LessonRepository extends JpaRepository<Lesson, String> {
    interface CatalogCounts {
        long getTotal();
        long getLevel1();
        long getLevel2();
    }

    @Query("select count(l) as total, "
            + "coalesce(sum(case when l.hskLevel = 1 then 1 else 0 end), 0) as level1, "
            + "coalesce(sum(case when l.hskLevel = 2 then 1 else 0 end), 0) as level2 "
            + "from Lesson l where (:includePending = true or l.reviewStatus = 'approved')")
    CatalogCounts countCatalog(boolean includePending);

    interface BandCount {
        Integer getHskLevel();
        String getBand();
        long getTotal();
    }

    @Query("select l.hskLevel as hskLevel, l.lengthBand as band, count(l) as total from Lesson l "
            + "where (:includePending = true or l.reviewStatus = 'approved') group by l.hskLevel, l.lengthBand")
    List<BandCount> countBands(boolean includePending);

    @Query("select l from Lesson l where (:band is null or l.lengthBand = :band) "
            + "and (:hskLevel is null or l.hskLevel = :hskLevel) "
            + "and (:includePending = true or l.reviewStatus = 'approved')")
    Page<Lesson> browse(String band, Integer hskLevel, boolean includePending, Pageable pageable);
}
