package com.musiccollection.manager;

import com.musiccollection.manager.dto.*;
import com.musiccollection.manager.model.*;
import com.musiccollection.manager.service.Statistics;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CollectionWorkflowTests {
    @Value("${local.server.port}") int port;
    @Autowired ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();

    private String call(String method, String path, Object body, int expected) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/" + path))
                .header("Content-Type","application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        var result = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, result.statusCode(), result.body());
        return result.body();
    }

    private Backup backup() throws Exception {
        return json.readValue(call("GET", "backup", null, 200), Backup.class);
    }

    private void rate(UUID id, String type, String value, String previous, int status) throws Exception {
        Map<String,Object> input = new HashMap<>();
        input.put("type", type);
        input.put("value", value == null ? null : new BigDecimal(value));
        input.put("previous", previous == null ? null : new BigDecimal(previous));
        input.put("reason", "Listening notes");
        call("PATCH", "entries/" + id + "/rating", input, status);
    }

    @Test
    void collectionRoundTripAndRollback() throws Exception {
        UUID recording = UUID.randomUUID();
        var draft = new AlbumDraft("Workflow artist", "Original title", "First edition", 2001,
                ReleaseType.STUDIO_ALBUM, null, null, null, List.of(
                    new AlbumDraft.DiscDraft("Disc A", List.of(new AlbumDraft.TrackDraft("Song", 125, recording))),
                    new AlbumDraft.DiscDraft("Disc B", List.of(new AlbumDraft.TrackDraft("Reprise", null, null)))));
        UUID edition = json.readValue(call("POST", "editions", draft, 201), UUID.class);
        call("POST", "editions", draft, 409);
        var artist = backup().artists().getFirst();
        var ed = artist.children().getFirst().children().getFirst();
        UUID song = ed.children().getFirst().children().getFirst().id();
        UUID reprise = ed.children().getLast().children().getFirst().id();
        String path = "entries/" + edition;
        call("POST", path + "/finish", Map.of(), 400);
        rate(song, "PERSONAL", "10.1", null, 400);
        rate(song, "PERSONAL", "7.05", null, 400);
        rate(song, "PERSONAL", "0", null, 204);
        rate(song, "PERSONAL", "0.0", "0", 204);
        rate(song, "GENERAL", "9", null, 204);
        rate(reprise, "PERSONAL", "8", null, 204);
        rate(reprise, "GENERAL", "7", null, 204);
        rate(edition, "PERSONAL", "9.5", null, 204);
        rate(edition, "GENERAL", "9.2", null, 204);
        call("PUT", path + "/review", Map.of("text", "Quote, \"line\"\nsecond"), 204);
        call("POST", path + "/impressions", Map.of("date","2020-01-03","text","Second impression"), 204);
        call("PUT", path + "/favorite", Map.of("value",true), 204);
        call("POST", path + "/finish", Map.of("date","2020-01-02"), 204);
        rate(edition, "PERSONAL", null, "9.5", 204);
        rate(edition, "PERSONAL", "9.1", null, 204);
        call("POST", path + "/finish", Map.of(), 204);
        var summary = json.readValue(call("GET","summary?favorite=true&year=2001",null,200), Statistics.Summary.class);
        assertEquals(2, summary.ratedSongs());
        assertEquals(4.0, summary.songPersonal().doubleValue());
        assertEquals(9.1, summary.editionPersonal().doubleValue());
        assertEquals(1, summary.finishedAlbums());
        assertEquals(125, summary.durationSeconds());
        assertEquals(1, summary.unknownDurations());
        var saved = backup();
        var savedEdition = saved.artists().getFirst().children().getFirst().children().getFirst();
        assertEquals("2020-01-02", savedEdition.firstFinished().toString());
        assertEquals(2, savedEdition.children().getFirst().children().getFirst().history().size());
        assertEquals(1, savedEdition.impressions().size());
        call("POST","restore",saved,400);
        call("DELETE","entries/"+artist.id(),null,400);
        call("DELETE","entries/"+artist.id()+"?confirmed=true",null,204);
        assertTrue(backup().artists().isEmpty());
        call("POST","restore?confirmed=true",saved,204);
        assertEquals(saved.artists(),backup().artists());
        String invalid = json.writeValueAsString(saved).replace("2020-01-02","2999-01-02");
        call("POST","restore?confirmed=true",json.readValue(invalid,Backup.class),400);
        assertEquals(saved.artists(),backup().artists());
        var duplicate = new AlbumDraft("Second artist", "Other title", "Second edition", 2010,
                ReleaseType.EP, null, UUID.randomUUID(), null, List.of(
                new AlbumDraft.DiscDraft(null,List.of(new AlbumDraft.TrackDraft("Song",125,recording)))));
        call("POST","editions",duplicate,201);
        call("POST","editions",duplicate,409);
        var second = backup().artists().stream().filter(a -> a.title().equals("Second artist")).findFirst().orElseThrow();
        var secondSong = second.children().getFirst().children().getFirst().children().getFirst().children().getFirst();
        call("POST","entries/"+secondSong.id()+"/copy",Map.of("sourceId",song),204);
        rate(secondSong.id(),"PERSONAL","6","0",204);
        var before = backup();
        String collision = json.writeValueAsString(before).replace("Second artist","Workflow artist");
        call("POST","restore?confirmed=true",json.readValue(collision,Backup.class),409);
        assertEquals(before.artists(),backup().artists());
        String csv = call("GET","export.csv",null,200);
        assertTrue(csv.contains("\"Quote, \"\"line\"\"\nsecond\""));
        assertTrue(csv.contains(recording.toString()));
    }
}
