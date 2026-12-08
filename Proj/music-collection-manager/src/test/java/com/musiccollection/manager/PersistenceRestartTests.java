package com.musiccollection.manager;

import com.musiccollection.manager.dto.*;
import com.musiccollection.manager.model.*;
import com.musiccollection.manager.service.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

class PersistenceRestartTests {
    @TempDir Path directory;

    private ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(MusicCollectionManagerApplication.class)
                .web(WebApplicationType.NONE).run("--spring.datasource.url=jdbc:h2:file:" + directory.resolve("collection"),
                        "--spring.jpa.hibernate.ddl-auto=update", "--spring.h2.console.enabled=false");
    }

    @Test
    void journalSurvivesACompleteApplicationRestart() {
        UUID id;
        List<EntryView> expected;
        try (var first = start()) {
            var draft = new AlbumDraft("Temporary artist", "Temporary album", "Original", 1999,
                    ReleaseType.STUDIO_ALBUM, null, null, null,
                    List.of(new AlbumDraft.DiscDraft(null, List.of(new AlbumDraft.TrackDraft("Song", 90, null)))));
            id = first.getBean(CatalogService.class).add(draft);
            first.getBean(JournalService.class).rate(id, new JournalInput.Rating(ScoreType.GENERAL,
                    new BigDecimal("8.5"), null, "First listen"));
            expected = first.getBean(CollectionStore.class).view();
        }
        try (var second = start()) {
            var actual = second.getBean(CollectionStore.class).view();
            assertEquals(expected, actual);
            var edition = actual.getFirst().children().getFirst().children().getFirst();
            assertEquals(id, edition.id());
            assertEquals(1, edition.history().size());
        }
    }
}
