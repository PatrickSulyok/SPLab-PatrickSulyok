package com.musiccollection.manager.controller;

import com.musiccollection.manager.dto.AlbumDraft;
import com.musiccollection.manager.service.MusicBrainzService;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/import")
public class ImportController {
    private final MusicBrainzService music;
    public ImportController(MusicBrainzService music) { this.music = music; }

    @GetMapping("/groups")
    public MusicBrainzService.Page groups(@RequestParam String artist, @RequestParam String album,
            @RequestParam(defaultValue="0") int offset) { return music.search(artist, album, offset); }

    @GetMapping("/groups/{id}/releases")
    public MusicBrainzService.Page releases(@PathVariable UUID id, @RequestParam(defaultValue="0") int offset) {
        return music.releases(id, offset);
    }

    @GetMapping("/releases/{id}")
    public AlbumDraft preview(@PathVariable UUID id) { return music.preview(id); }
}
