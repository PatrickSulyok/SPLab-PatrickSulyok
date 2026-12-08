package com.musiccollection.manager.service;

import com.musiccollection.manager.dto.*;
import com.musiccollection.manager.model.ListeningStatus;
import java.math.*;
import java.util.*;

public class Statistics implements CollectionVisitor {
    public record Ranked(UUID id, String title, String context, BigDecimal score) {}
    public record Summary(int artists, int albums, int editions, int songs, int ratedSongs,
            int finishedAlbums, int finishedEditions, long durationSeconds, int unknownDurations,
            Double songPersonal, Double songGeneral, Double editionPersonal, Double editionGeneral,
            Map<String,List<Integer>> distribution, Map<String,Integer> additions,
            Map<String,List<Ranked>> rankings) {}

    private final Set<UUID> artists = new HashSet<>(), albums = new HashSet<>(), finishedAlbums = new HashSet<>();
    private final Map<String,List<Ranked>> ratings = new LinkedHashMap<>();
    private final Map<String,Integer> additions = new TreeMap<>();
    private EntryView artist, album, edition;
    private int editions, songs, ratedSongs, finishedEditions, unknownDurations;
    private long seconds;

    public Statistics() {
        for (String key : List.of("songPersonal", "songGeneral", "editionPersonal", "editionGeneral"))
            ratings.put(key, new ArrayList<>());
    }

    public static Summary calculate(List<EntryView> roots, UUID artistId, Integer year, Integer decade,
            boolean favorite, boolean reviewed) {
        Statistics stats = new Statistics();
        boolean scoped = year != null || decade != null || favorite || reviewed;
        for (var artist : roots) {
            if (artistId != null && !artist.id().equals(artistId)) continue;
            if (!scoped) { artist.accept(stats); continue; }
            for (var album : artist.children()) {
                for (var edition : album.children()) {
                    if (year != null && !year.equals(edition.releaseYear())) continue;
                    if (decade != null && (edition.releaseYear() == null || edition.releaseYear() / 10 * 10 != decade)) continue;
                    if (favorite && !edition.favorite() && !album.favorite()) continue;
                    if (reviewed && (edition.review() == null || edition.review().isBlank())) continue;
                    stats.artist(artist);
                    stats.album(album);
                    edition.accept(stats);
                }
            }
        }
        return stats.summary();
    }

    @Override public void artist(EntryView e) { artist = e; artists.add(e.id()); }
    @Override public void album(EntryView e) { album = e; albums.add(e.id()); }

    @Override public void edition(EntryView e) {
        edition = e;
        editions++;
        if (e.status() == ListeningStatus.COMPLETED) {
            finishedEditions++;
            finishedAlbums.add(album.id());
        }
        additions.merge(e.createdAt().toString().substring(0, 7), 1, Integer::sum);
        record("edition", e, album.title(), artist.title() + " · " + e.title());
    }

    @Override public void song(EntryView e) {
        songs++;
        if (e.durationSeconds() == null) unknownDurations++;
        else seconds += e.durationSeconds();
        if (e.personal() != null && e.general() != null) ratedSongs++;
        record("song", e, e.title(), artist.title() + " · " + album.title() + " · " + edition.title());
    }

    private void record(String prefix, EntryView e, String title, String context) {
        if (e.personal() != null) ratings.get(prefix + "Personal").add(new Ranked(e.id(), title, context, e.personal()));
        if (e.general() != null) ratings.get(prefix + "General").add(new Ranked(e.id(), title, context, e.general()));
    }

    private Double average(String key) {
        var entries = ratings.get(key);
        if (entries.isEmpty()) return null;
        BigDecimal sum = entries.stream().map(Ranked::score).reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(entries.size()), 2, RoundingMode.HALF_UP).doubleValue();
    }

    private Summary summary() {
        Map<String,List<Integer>> distribution = new LinkedHashMap<>();
        Map<String,List<Ranked>> rankings = new LinkedHashMap<>();
        ratings.forEach((key, scores) -> {
            List<Integer> bins = new ArrayList<>(Collections.nCopies(11, 0));
            for (var score : scores) bins.set(score.score.intValue(), bins.get(score.score.intValue()) + 1);
            distribution.put(key, bins);
            rankings.put(key, scores.stream().sorted(Comparator.comparing(Ranked::score).reversed()
                    .thenComparing(Ranked::title).thenComparing(Ranked::id)).limit(10).toList());
        });
        return new Summary(artists.size(), albums.size(), editions, songs, ratedSongs, finishedAlbums.size(),
                finishedEditions, seconds, unknownDurations, average("songPersonal"), average("songGeneral"),
                average("editionPersonal"), average("editionGeneral"), distribution, additions, rankings);
    }
}
