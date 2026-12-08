package com.musiccollection.manager.dto;

import com.musiccollection.manager.model.ReleaseType;
import jakarta.validation.constraints.*;

public record EditMetadata(@NotBlank @Size(max=500) String title,
        @Min(1) @Max(9999) Integer year, ReleaseType releaseType,
        @Size(max=2000) String coverUrl, @Min(0) @Max(604800) Integer durationSeconds) {}
