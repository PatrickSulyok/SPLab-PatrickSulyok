package com.musiccollection.manager.controller;

import com.musiccollection.manager.dto.JournalInput.*;
import com.musiccollection.manager.service.JournalService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/entries/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public class JournalController {
    private final JournalService journal;
    public JournalController(JournalService journal) { this.journal = journal; }

    @PatchMapping("/rating")
    public void rate(@PathVariable UUID id, @Valid @RequestBody Rating body) { journal.rate(id, body); }

    @PutMapping("/review")
    public void review(@PathVariable UUID id, @Valid @RequestBody Review body) { journal.review(id, body); }

    @PostMapping("/impressions")
    public void note(@PathVariable UUID id, @Valid @RequestBody Note body) { journal.note(id, body); }

    @PutMapping("/favorite")
    public void favorite(@PathVariable UUID id, @Valid @RequestBody Favorite body) { journal.favorite(id, body); }

    @PutMapping("/status")
    public void status(@PathVariable UUID id, @Valid @RequestBody Status body) { journal.status(id, body); }

    @PostMapping("/finish")
    public void finish(@PathVariable UUID id, @Valid @RequestBody Finish body) { journal.finish(id, body); }

    @PostMapping("/copy")
    public void copy(@PathVariable UUID id, @Valid @RequestBody Copy body) { journal.copy(id, body); }
}
