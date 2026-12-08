package com.musiccollection.manager.service;

import com.fasterxml.jackson.annotation.*;
import com.musiccollection.manager.dto.AlbumDraft;
import com.musiccollection.manager.model.ReleaseType;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import static com.musiccollection.manager.service.Problem.require;

@Service
public class MusicBrainzService {
    private static final String API = "https://musicbrainz.org/ws/2/";
    private static final String AGENT = "MusicCollectionManager/1.0 (https://github.com/PatrickSulyok/SPLab-PatrickSulyok)";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
    private final Map<String, Cached> cache = new LinkedHashMap<>();
    private final ObjectMapper json;
    private final String baseUrl;
    private long nextRequest;

    @org.springframework.beans.factory.annotation.Autowired
    public MusicBrainzService(ObjectMapper json) { this(json, API); }

    MusicBrainzService(ObjectMapper json, String baseUrl) {
        this.json = json;
        this.baseUrl = baseUrl;
    }

    private record Cached(long at, String body) {}

    private synchronized String fetch(String path) {
        Cached saved = cache.get(path);
        if (saved != null && System.currentTimeMillis() - saved.at < 900000) return saved.body;
        try {
            long remaining = nextRequest - System.nanoTime();
            if (remaining > 1_100_000_000L) throw unavailable();
            if (remaining > 0) Thread.sleep(Duration.ofNanos(remaining));
            nextRequest = System.nanoTime() + 1_100_000_000L;
            var request = HttpRequest.newBuilder(URI.create(baseUrl + path + "&fmt=json"))
                    .timeout(Duration.ofSeconds(12)).header("User-Agent", AGENT)
                    .header("Accept", "application/json").GET().build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429 || response.statusCode() == 503) {
                int delay = response.headers().firstValue("Retry-After").flatMap(value -> {
                    try { return Optional.of(Integer.parseInt(value)); }
                    catch (NumberFormatException ignored) { return Optional.empty(); }
                }).orElse(10);
                nextRequest = System.nanoTime() + Duration.ofSeconds(Math.max(1, delay)).toNanos();
            }
            if (response.statusCode() != 200) throw unavailable();
            if (cache.size() >= 80) cache.remove(cache.keySet().iterator().next());
            cache.put(path, new Cached(System.currentTimeMillis(), response.body()));
            return response.body();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (java.io.IOException ex) {
            throw unavailable();
        }
    }

    private static Problem unavailable() {
        return new Problem(HttpStatus.SERVICE_UNAVAILABLE, "MusicBrainz is unavailable. Try again later or add the album manually.");
    }

    private <T> T read(String path, Class<T> type) {
        try { return json.readValue(fetch(path), type); }
        catch (tools.jackson.core.JacksonException ex) { throw unavailable(); }
    }

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Credit(String name, String joinphrase) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Group(UUID id, String title, @JsonProperty("first-release-date") String date,
            @JsonProperty("artist-credit") List<Credit> credits, @JsonProperty("primary-type") String primary,
            @JsonProperty("secondary-types") List<String> secondary) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Groups(@JsonProperty("release-groups") List<Group> groups, int count) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Recording(UUID id, String title, Long length) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Track(String title, Long length, Recording recording) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Medium(String title, String format, List<Track> tracks) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Release(UUID id, String title, String date, String country, String disambiguation,
            String barcode, @JsonProperty("artist-credit") List<Credit> credits,
            @JsonProperty("release-group") Group group, List<Medium> media) {}

    @JsonIgnoreProperties(ignoreUnknown=true)
    public record Releases(List<Release> releases, @JsonProperty("release-count") int count) {}

    public record Choice(UUID id, String title, String details) {}
    public record Page(List<Choice> choices, int total, int offset) {}

    private static String term(String value) {
        require(value != null && !value.isBlank() && value.length() <= 300, "Enter an artist and album title (up to 300 characters).");
        return "\"" + value.strip().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String artist(List<Credit> credits) {
        if (credits == null) return "";
        StringBuilder text = new StringBuilder();
        for (Credit c : credits) text.append(Objects.toString(c.name, "")).append(Objects.toString(c.joinphrase, ""));
        return text.toString().strip();
    }

    public Page search(String artistName, String album, int offset) {
        require(offset >= 0, "Invalid offset.");
        String query = "artist:" + term(artistName) + " AND releasegroup:" + term(album);
        var page = read("release-group?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&limit=25&offset=" + offset, Groups.class);
        return new Page(page.groups.stream().map(g -> new Choice(g.id, g.title,
                details(artist(g.credits), g.date, g.primary))).toList(), page.count, offset);
    }

    private static String details(String... values) {
        return Arrays.stream(values).filter(v -> v != null && !v.isBlank()).collect(java.util.stream.Collectors.joining(" · "));
    }

    private static String editionName(Release r) {
        String format = r.media == null ? "" : r.media.stream().map(Medium::format)
                .filter(Objects::nonNull).distinct().collect(java.util.stream.Collectors.joining(" + "));
        String label = details(r.disambiguation, format, r.country, r.date);
        return label.isBlank() ? "Standard edition" : label;
    }

    public Page releases(UUID group, int offset) {
        require(offset >= 0, "Invalid offset.");
        var page = read("release?release-group=" + group + "&inc=media&limit=25&offset=" + offset, Releases.class);
        return new Page(page.releases.stream().map(r -> new Choice(r.id, editionName(r),
                details(r.title, r.barcode, r.id.toString()))).toList(), page.count, offset);
    }

    private static ReleaseType type(Group group) {
        if (group == null) return ReleaseType.STUDIO_ALBUM;
        var secondary = group.secondary == null ? List.of() : group.secondary;
        if (secondary.contains("Live")) return ReleaseType.LIVE_ALBUM;
        if (secondary.contains("Compilation")) return ReleaseType.COMPILATION;
        return switch (Objects.toString(group.primary, "")) {
            case "EP" -> ReleaseType.EP;
            case "Single" -> ReleaseType.SINGLE;
            default -> ReleaseType.STUDIO_ALBUM;
        };
    }

    public AlbumDraft preview(UUID id) {
        var r = read("release/" + id + "?inc=artist-credits+release-groups+recordings+media", Release.class);
        List<AlbumDraft.DiscDraft> discs = new ArrayList<>();
        for (Medium medium : r.media == null ? List.<Medium>of() : r.media) {
            var tracks = new ArrayList<AlbumDraft.TrackDraft>();
            for (Track track : medium.tracks == null ? List.<Track>of() : medium.tracks) {
                Recording recording = track.recording;
                Long length = track.length != null ? track.length : recording == null ? null : recording.length;
                String title = track.title != null ? track.title : recording == null ? "" : recording.title;
                tracks.add(new AlbumDraft.TrackDraft(title, length == null ? null : (int)Math.round(length / 1000.0),
                        recording == null ? null : recording.id));
            }
            discs.add(new AlbumDraft.DiscDraft(medium.title, tracks));
        }
        Integer year = r.date != null && r.date.matches("[0-9]{4}.*") ? Integer.valueOf(r.date.substring(0, 4)) : null;
        return new AlbumDraft(artist(r.credits), r.group == null ? r.title : r.group.title, editionName(r),
                year, type(r.group), r.group == null ? null : r.group.id, id,
                "https://coverartarchive.org/release/" + id + "/front-500", discs);
    }
}
