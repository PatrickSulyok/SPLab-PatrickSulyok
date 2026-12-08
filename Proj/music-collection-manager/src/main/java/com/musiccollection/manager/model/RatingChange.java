package com.musiccollection.manager.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Embeddable
public record RatingChange(
        @Column(nullable = false) Instant changedAt,
        @Enumerated(EnumType.STRING) ScoreType scoreType,
        @Column(precision = 3, scale = 1) BigDecimal previousScore,
        @Column(precision = 3, scale = 1) BigDecimal newScore,
        @Column(length = 1000) String reason) {}
