package com.musiccollection.manager.dto;

import com.musiccollection.manager.model.ReleaseType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;

public record AlbumDraft(@NotBlank @Size(max=500) String artist, @NotBlank @Size(max=500) String album,
        @NotBlank @Size(max=500) String edition, @Min(1) @Max(9999) Integer year,
        @NotNull ReleaseType releaseType, UUID groupId, UUID releaseId, @Size(max=2000) String coverUrl,
        @NotEmpty @Size(max=100) List<@NotNull @Valid DiscDraft> discs) {

    public record DiscDraft(@Size(max=500) String title,
            @NotEmpty @Size(max=1000) List<@NotNull @Valid TrackDraft> tracks) {}

    public record TrackDraft(@NotBlank @Size(max=500) String title,
            @Min(0) @Max(604800) Integer durationSeconds, UUID recordingId) {}
}
