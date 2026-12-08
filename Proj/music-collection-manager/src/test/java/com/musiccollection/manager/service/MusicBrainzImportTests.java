package com.musiccollection.manager.service;

import com.musiccollection.manager.model.ReleaseType;
import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class MusicBrainzImportTests {
    @Test
    void searchesPagesAndMapsTheChosenRelease() throws Exception {
        UUID group = UUID.randomUUID(), release = UUID.randomUUID(), recording = UUID.randomUUID();
        var paths = new CopyOnWriteArrayList<String>();
        var headers = new CopyOnWriteArrayList<String>();
        var times = new CopyOnWriteArrayList<Long>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            paths.add(exchange.getRequestURI().toString());
            headers.add(exchange.getRequestHeaders().getFirst("User-Agent"));
            times.add(System.nanoTime());
            String body;
            if (path.equals("/release-group")) body = """
                    {"count":1,"release-groups":[{"id":"%s","title":"Work","first-release-date":"1999",
                    "artist-credit":[{"name":"A","joinphrase":" & "},{"name":"B"}]}]}
                    """.formatted(group);
            else if (path.equals("/release")) body = """
                    {"release-count":1,"releases":[{"id":"%s","title":"Work","country":"GB","media":[{"format":"CD"}]}]}
                    """.formatted(release);
            else body = """
                    {"id":"%s","title":"Work","country":"GB","date":"2002-06","artist-credit":[{"name":"A"}],
                    "release-group":{"id":"%s","title":"Work","primary-type":"Album","secondary-types":["Live"]},
                    "media":[{"format":"CD","title":"Set one","tracks":[{"title":"Intro","length":120500,
                    "recording":{"id":"%s","title":"Alternate title"}}]},
                    {"title":"Set two","tracks":[{"title":"Outro"}]}]}
                    """.formatted(release,group,recording);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,bytes.length);
            try (var stream = exchange.getResponseBody()) { stream.write(bytes); }
        });
        server.start();
        try {
            var service = new MusicBrainzService(JsonMapper.builder().build(),"http://127.0.0.1:" + server.getAddress().getPort() + "/");
            var groups = service.search("A & B","Work",0);
            assertEquals(group,groups.choices().getFirst().id());
            assertTrue(groups.choices().getFirst().details().contains("A & B"));
            assertEquals(release,service.releases(group,0).choices().getFirst().id());
            var draft = service.preview(release);
            assertEquals(draft,service.preview(release));
            assertEquals(3,paths.size());
            assertTrue(headers.stream().allMatch(h -> h.contains("MusicCollectionManager/") && h.contains("github.com")));
            assertTrue(times.get(2)-times.get(1) >= 900_000_000L);
            assertEquals(ReleaseType.LIVE_ALBUM,draft.releaseType());
            assertEquals(2002,draft.year().intValue());
            assertEquals(2,draft.discs().size());
            assertEquals(121,draft.discs().getFirst().tracks().getFirst().durationSeconds().intValue());
            assertEquals(recording,draft.discs().getFirst().tracks().getFirst().recordingId());
            assertNull(draft.discs().getLast().tracks().getFirst().durationSeconds());
            assertTrue(draft.coverUrl().contains(release.toString()));
        } finally {
            server.stop(0);
        }
    }
}
