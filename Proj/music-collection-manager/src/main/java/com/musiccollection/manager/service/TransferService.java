package com.musiccollection.manager.service;

import com.musiccollection.manager.dto.*;
import com.musiccollection.manager.model.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import static com.musiccollection.manager.service.Problem.require;

@Service
public class TransferService {
    private static final String FORMAT = "music-collection-manager";
    private final CollectionStore store;
    private final ObjectMapper json;

    public TransferService(CollectionStore store, ObjectMapper json) {
        this.store = store;
        this.json = json;
    }

    public Backup backup() { return new Backup(FORMAT, 1, Instant.now(), store.view()); }

    public void restore(Backup data, boolean confirmed) {
        require(confirmed, "Confirm replacement of the current collection.");
        require(FORMAT.equals(data.format()) && data.version() == 1 && data.artists() != null
                && data.exportedAt() != null, "Choose a version 1 Music Collection Manager backup.");
        Set<UUID> ids = new HashSet<>();
        validateLevel(data.artists(), Kind.ARTIST, ids);
        store.write(tree -> {
            List.copyOf(tree.children(null)).forEach(tree::remove);
            tree.flushAndDetach();
            for (EntryView artist : data.artists()) insert(tree, null, artist);
            return null;
        });
    }

    private static void validateLevel(List<EntryView> entries, Kind expected, Set<UUID> ids) {
        Set<Integer> positions = new HashSet<>();
        for (var e : entries) {
            require(e != null && e.kind() == expected && e.id() != null && ids.add(e.id()),
                    "Invalid hierarchy or duplicate identifier.");
            require(e.position() > 0 && positions.add(e.position()) && e.createdAt() != null
                    && text(e.title(), 500), "Invalid entry name, order or creation date.");
            require(e.children() != null && e.history() != null && e.impressions() != null, "Missing backup list.");
            require(e.review() == null || e.review().length() <= 30000, "Review is too long.");
            require(JournalService.validScore(e.personal()) && JournalService.validScore(e.general()), "Invalid score.");
            require(e.musicBrainzId() == null || expected == Kind.ALBUM || expected == Kind.EDITION
                    || expected == Kind.SONG, "Unexpected MusicBrainz identifier.");
            if (!expected.rated()) require(e.personal() == null && e.general() == null && e.review() == null
                    && e.history().isEmpty() && e.impressions().isEmpty(), "Unexpected journal fields.");
            if (expected != Kind.ALBUM && !expected.rated()) require(!e.favorite(), "Invalid favorite.");
            require(e.durationSeconds() == null || (expected == Kind.SONG && e.durationSeconds() >= 0
                    && e.durationSeconds() <= 604800), "Invalid track duration.");
            if (expected == Kind.EDITION) {
                require(e.status() != null && e.releaseType() != null && (e.releaseYear() == null
                        || (e.releaseYear() >= 1 && e.releaseYear() <= 9999)), "Invalid edition metadata.");
                require(e.coverUrl() == null || e.coverUrl().length() <= 2000, "Invalid cover URL.");
                CatalogService.cover(e.coverUrl());
                require(e.firstFinished() == null || !e.firstFinished().isAfter(LocalDate.now()), "Invalid finish date.");
            } else require(e.status() == null && e.releaseType() == null && e.releaseYear() == null
                    && e.coverUrl() == null && e.firstFinished() == null, "Unexpected edition fields.");
            validateJournal(e, ids);
            if (expected == Kind.SONG) require(e.children().isEmpty(), "Songs cannot contain children.");
            else validateLevel(e.children(), Kind.values()[expected.ordinal()+1], ids);
            if (e.status() == ListeningStatus.COMPLETED) {
                var songs = e.children().stream().flatMap(d -> d.children().stream()).toList();
                require(e.firstFinished() != null && e.personal() != null && e.general() != null && !songs.isEmpty()
                        && songs.stream().allMatch(s -> s.personal() != null && s.general() != null),
                        "A completed edition must be fully rated.");
            }
        }
    }

    private static boolean text(String s, int max) {
        return s != null && !s.isBlank() && s.length() <= max;
    }

    private static void validateJournal(EntryView e, Set<UUID> ids) {
        for (var n : e.impressions()) {
            require(n != null && n.noteId() != null && ids.add(n.noteId()) && n.notedOn() != null
                    && !n.notedOn().isAfter(LocalDate.now()) && text(n.body(), 12000), "Invalid impression.");
        }
        var values = new EnumMap<ScoreType,BigDecimal>(ScoreType.class);
        for (var h : e.history()) {
            require(h != null && h.changedAt() != null && h.scoreType() != null
                    && JournalService.validScore(h.previousScore()) && JournalService.validScore(h.newScore())
                    && JournalService.same(values.get(h.scoreType()), h.previousScore())
                    && !JournalService.same(h.newScore(), h.previousScore())
                    && (h.reason() == null || h.reason().length() <= 1000), "Invalid rating history.");
            values.put(h.scoreType(), h.newScore());
        }
        require(JournalService.same(values.get(ScoreType.PERSONAL), e.personal())
                && JournalService.same(values.get(ScoreType.GENERAL), e.general()), "Scores disagree with history.");
    }

    private void insert(CollectionStore.Tree tree, CollectionEntry parent, EntryView v) {
        var e = new CollectionEntry(v.kind(), parent, v.title(), v.position());
        e.id = v.id();
        e.createdAt = v.createdAt();
        e.releaseYear = v.releaseYear();
        e.releaseType = v.releaseType();
        e.musicBrainzId = v.musicBrainzId();
        e.coverUrl = v.coverUrl();
        e.durationSeconds = v.durationSeconds();
        e.status = v.status();
        e.firstFinished = v.firstFinished();
        e.favorite = v.favorite();
        e.personal = v.personal();
        e.general = v.general();
        e.review = v.review();
        e.history.addAll(v.history());
        e.impressions.addAll(v.impressions());
        tree.insert(e);
        CatalogService.checkUnique(tree, e);
        for (var child : v.children()) insert(tree, e, child);
    }

    public String csv() {
        StringBuilder out = new StringBuilder("\uFEFF");
        row(out, "ID","Parent ID","Kind","Artist","Album","Edition","Disc","Song","Position","Year","Release type",
                "Duration seconds","Personal score","General score","Favorite","Review","Status","First finished",
                "Created","MusicBrainz ID","Cover URL","Impressions JSON","Rating history JSON");
        for (var root : store.view()) csvEntry(out, root, null, new String[5]);
        return out.toString();
    }

    private void csvEntry(StringBuilder out, EntryView e, UUID parent, String[] path) {
        String[] names = path.clone();
        names[e.kind().ordinal()] = e.title();
        row(out, e.id(), parent, e.kind(), names[0], names[1], names[2], names[3], names[4], e.position(),
                e.releaseYear(), e.releaseType(), e.durationSeconds(), e.personal(), e.general(), e.favorite(),
                e.review(), e.status(), e.firstFinished(), e.createdAt(), e.musicBrainzId(), e.coverUrl(),
                json.writeValueAsString(e.impressions()), json.writeValueAsString(e.history()));
        for (var child : e.children()) csvEntry(out, child, e.id(), names);
    }

    private static void row(StringBuilder out, Object... cells) {
        StringJoiner line = new StringJoiner(",");
        for (Object cell : cells) {
            String s = Objects.toString(cell, "");
            if (s.stripLeading().matches("(?s)^[=+@-].*") || s.startsWith("\t") || s.startsWith("\r")) s = "'" + s;
            line.add("\"" + s.replace("\"", "\"\"") + "\"");
        }
        out.append(line).append("\r\n");
    }
}
