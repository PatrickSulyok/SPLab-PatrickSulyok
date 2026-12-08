package com.musiccollection.manager.service;

import com.musiccollection.manager.dto.JournalInput.*;
import com.musiccollection.manager.model.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.musiccollection.manager.service.Problem.*;

@Service
public class JournalService {
    private final CollectionStore store;
    public JournalService(CollectionStore store) { this.store = store; }

    public static boolean validScore(BigDecimal score) {
        return score == null || (score.signum() >= 0 && score.compareTo(BigDecimal.TEN) <= 0
                && score.stripTrailingZeros().scale() <= 1);
    }

    public static boolean same(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private static CollectionEntry rated(CollectionStore.Tree tree, UUID id) {
        var entry = tree.get(id);
        require(entry.kind.rated(), "Choose a song or an edition.");
        return entry;
    }

    private static void change(CollectionStore.Tree tree, CollectionEntry entry, ScoreType type,
            BigDecimal score, String reason) {
        require(validScore(score), "Scores must be from 0 to 10 in steps of 0.1.");
        BigDecimal old = type == ScoreType.PERSONAL ? entry.personal : entry.general;
        if (same(old, score)) return;
        score = score == null ? null : score.setScale(1);
        entry.history.add(new RatingChange(Instant.now(), type, old, score, reason));
        if (type == ScoreType.PERSONAL) entry.personal = score;
        else entry.general = score;
        if (score == null) CatalogService.reopen(entry.kind == Kind.EDITION ? entry : tree.parent(tree.parent(entry)));
    }

    public void rate(UUID id, Rating input) {
        store.write(tree -> {
            var entry = rated(tree, id);
            var current = input.type() == ScoreType.PERSONAL ? entry.personal : entry.general;
            unique(same(current, input.previous()) || same(current, input.value()),
                    "This score changed in another window. Refresh and try again.");
            change(tree, entry, input.type(), input.value(), input.reason());
            return null;
        });
    }

    public void review(UUID id, Review input) {
        store.write(tree -> {
            rated(tree, id).review = input.text() == null || input.text().isBlank() ? null : input.text().strip();
            return null;
        });
    }

    public void note(UUID id, Note input) {
        store.write(tree -> {
            rated(tree, id).impressions.add(new Impression(UUID.randomUUID(), input.date(), input.text().strip()));
            return null;
        });
    }

    public void favorite(UUID id, Favorite input) {
        store.write(tree -> {
            var e = tree.get(id);
            require(e.kind == Kind.ALBUM || e.kind.rated(), "Choose an album, edition or song.");
            e.favorite = input.value();
            return null;
        });
    }

    private static CollectionEntry edition(CollectionStore.Tree tree, UUID id) {
        var e = tree.get(id);
        require(e.kind == Kind.EDITION, "Choose an album edition.");
        return e;
    }

    public void status(UUID id, Status input) {
        require(input.value() != ListeningStatus.COMPLETED, "Use Finish Album to complete an edition.");
        store.write(tree -> { edition(tree, id).status = input.value(); return null; });
    }

    public void finish(UUID id, Finish input) {
        store.write(tree -> {
            var e = edition(tree, id);
            var songs = tree.children(e).stream().flatMap(d -> tree.children(d).stream()).toList();
            require(e.personal != null && e.general != null && !songs.isEmpty()
                    && songs.stream().allMatch(s -> s.personal != null && s.general != null),
                    "Rate the edition and every song in both categories before finishing.");
            if (e.firstFinished == null) e.firstFinished = input.date() == null ? LocalDate.now() : input.date();
            e.status = ListeningStatus.COMPLETED;
            return null;
        });
    }

    public void copy(UUID id, Copy input) {
        store.write(tree -> {
            var target = tree.get(id);
            var source = tree.get(input.sourceId());
            require(target != source && target.kind == Kind.SONG && source.kind == Kind.SONG,
                    "Choose another song occurrence.");
            boolean bothIds = target.musicBrainzId != null && source.musicBrainzId != null;
            boolean matches = bothIds ? target.musicBrainzId.equals(source.musicBrainzId)
                    : CatalogService.key(target.title).equals(CatalogService.key(source.title))
                    && Objects.equals(target.durationSeconds, source.durationSeconds);
            require(matches, "The selected songs do not match.");
            change(tree, target, ScoreType.PERSONAL, source.personal, "Copied from another occurrence");
            change(tree, target, ScoreType.GENERAL, source.general, "Copied from another occurrence");
            target.review = source.review;
            return null;
        });
    }
}
