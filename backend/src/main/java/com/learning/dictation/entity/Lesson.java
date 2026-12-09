package com.learning.dictation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Lesson {
    @Id
    private String id;
    @Column(nullable = false, length = 512)
    private String transcript;
    @Column(nullable = false, length = 1024)
    private String pinyin;
    private String audioFile;
    private String audioSha256;
    private String lengthBand;
    private int characterCount;
    private double durationSeconds;
    private String reviewStatus;
    private String speakerId;
    @Column(nullable = false)
    private int hskLevel;
    @Column(nullable = false)
    private String hskVersion;
}
