package com.musiccollection.manager.service;

import com.musiccollection.manager.dto.*;
import com.musiccollection.manager.model.*;
import java.net.URI;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.musiccollection.manager.service.Problem.*;

@Service
public class CatalogService {
    private final CollectionStore store;

    public CatalogService(CollectionStore store) {
        this.store = store;
    }

    public static String key(String value) {
        return value.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public static String cover(String value) {
        if (value == null || value.isBlank()) return null;
        URI uri;
        try {
            uri = URI.create(value.strip());
        } catch (IllegalArgumentException ex) {
            throw new Problem(org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid cover URL.");
        }
        require("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                && uri.getUserInfo() == null, "Use an HTTPS cover image URL.");
        return uri.toString();
    }

    public UUID add(AlbumDraft draft) {
        return store.write(tree -> {
            CollectionEntry artist = tree.children(null).stream()
                    .filter(e -> key(e.title).equals(key(draft.artist()))).findFirst()
                    .orElseGet(() -> tree.add(Kind.ARTIST, null, draft.artist()));
            CollectionEntry album = tree.children(artist).stream()
                    .filter(e -> draft.groupId() != null && draft.groupId().equals(e.musicBrainzId))
                    .findFirst().orElse(null);
            if (album == null) {
                album = tree.children(artist).stream().filter(e -> key(e.title).equals(key(draft.album()))
                        && (draft.groupId() == null || e.musicBrainzId == null)).findFirst()
                        .orElseGet(() -> tree.add(Kind.ALBUM, artist, draft.album()));
            }
            if (album.musicBrainzId == null) album.musicBrainzId = draft.groupId();
            CollectionEntry edition = tree.add(Kind.EDITION, album, draft.edition());
            edition.musicBrainzId = draft.releaseId();
            edition.releaseType = draft.releaseType();
            edition.releaseYear = draft.year();
            edition.coverUrl = cover(draft.coverUrl());
            checkUnique(tree, edition);
            for (var discDraft : draft.discs()) {
                String title = discDraft.title();
                if (title == null || title.isBlank()) title = "Disc " + (tree.children(edition).size() + 1);
                CollectionEntry disc = tree.add(Kind.DISC, edition, title);
                for (var track : discDraft.tracks()) {
                    CollectionEntry song = tree.add(Kind.SONG, disc, track.title());
                    song.durationSeconds = track.durationSeconds();
                    song.musicBrainzId = track.recordingId();
                }
            }
            return edition.id;
        });
    }

    public static void checkUnique(CollectionStore.Tree tree, CollectionEntry entry) {
        if (entry.kind == Kind.EDITION && entry.musicBrainzId != null) {
            unique(tree.all().stream().noneMatch(e -> e != entry && e.kind == Kind.EDITION
                    && entry.musicBrainzId.equals(e.musicBrainzId)), "This MusicBrainz edition already exists.");
        }
        if (entry.kind == Kind.DISC || entry.kind == Kind.SONG) return;
        for (CollectionEntry other : tree.children(tree.parent(entry))) {
            if (other == entry) continue;
            if (entry.kind == Kind.ALBUM && entry.musicBrainzId != null) {
                unique(!entry.musicBrainzId.equals(other.musicBrainzId), "This album group already exists for the artist.");
            }
            if (!key(entry.title).equals(key(other.title))) continue;
            if (entry.kind == Kind.EDITION && !Objects.equals(entry.releaseYear, other.releaseYear)) continue;
            if (entry.kind != Kind.ARTIST && entry.musicBrainzId != null && other.musicBrainzId != null
                    && !entry.musicBrainzId.equals(other.musicBrainzId)) continue;
            unique(false, "An item with these identifying details already exists.");
        }
    }

    public void edit(UUID id, EditMetadata edit) {
        store.write(tree -> {
            var entry = tree.get(id);
            entry.title = edit.title().strip();
            if (entry.kind == Kind.EDITION) {
                require(edit.releaseType() != null, "Choose a release type.");
                entry.releaseYear = edit.year();
                entry.releaseType = edit.releaseType();
                entry.coverUrl = cover(edit.coverUrl());
            }
            if (entry.kind == Kind.SONG) entry.durationSeconds = edit.durationSeconds();
            checkUnique(tree, entry);
            return null;
        });
    }

    public UUID append(UUID parentId, EditMetadata edit) {
        return store.write(tree -> {
            var parent = tree.get(parentId);
            require(parent.kind == Kind.EDITION || parent.kind == Kind.DISC, "Choose an edition or disc.");
            var child = tree.add(parent.kind == Kind.DISC ? Kind.SONG : Kind.DISC, parent, edit.title());
            if (child.kind == Kind.SONG) {
                child.durationSeconds = edit.durationSeconds();
                reopen(tree.parent(parent));
            }
            return child.id;
        });
    }

    public static void reopen(CollectionEntry edition) {
        if (edition.status == ListeningStatus.COMPLETED) edition.status = ListeningStatus.LISTENING;
    }

    public void delete(UUID id, boolean confirmed) {
        require(confirmed, "Confirm permanent deletion.");
        store.write(tree -> {
            var entry = tree.get(id);
            var edition = switch (entry.kind) {
                case SONG -> tree.parent(tree.parent(entry));
                case DISC -> tree.parent(entry);
                default -> null;
            };
            tree.remove(entry);
            if (edition != null && tree.children(edition).stream().allMatch(d -> tree.children(d).isEmpty()))
                reopen(edition);
            return null;
        });
    }
}
