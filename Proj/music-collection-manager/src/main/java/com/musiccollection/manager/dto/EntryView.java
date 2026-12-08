package com.musiccollection.manager.dto;

import com.musiccollection.manager.model.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public record EntryView(UUID id, Kind kind, String title, int position, Integer releaseYear,
        ReleaseType releaseType, UUID musicBrainzId, String coverUrl, Integer durationSeconds,
        Instant createdAt, ListeningStatus status, LocalDate firstFinished, boolean favorite,
        BigDecimal personal, BigDecimal general, String review, List<RatingChange> history,
        List<Impression> impressions, List<EntryView> children) {

    public static EntryView from(CollectionEntry e, List<EntryView> children) {
        return new EntryView(e.id, e.kind, e.title, e.position, e.releaseYear, e.releaseType,
                e.musicBrainzId, e.coverUrl, e.durationSeconds, e.createdAt, e.status, e.firstFinished,
                e.favorite, e.personal, e.general, e.review, List.copyOf(e.history),
                List.copyOf(e.impressions), children);
    }

    public void accept(CollectionVisitor visitor) {
        switch (kind) {
            case ARTIST -> visitor.artist(this);
            case ALBUM -> visitor.album(this);
            case EDITION -> visitor.edition(this);
            case DISC -> visitor.disc(this);
            case SONG -> visitor.song(this);
        }
        children.forEach(child -> child.accept(visitor));
    }
}
