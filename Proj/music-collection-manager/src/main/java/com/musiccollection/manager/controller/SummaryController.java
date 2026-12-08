package com.musiccollection.manager.controller;

import com.musiccollection.manager.service.*;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class SummaryController {
    private final CollectionStore store;
    public SummaryController(CollectionStore store) { this.store = store; }

    @GetMapping("/api/summary")
    public Statistics.Summary summary(@RequestParam(required=false) UUID artist,
            @RequestParam(required=false) Integer year, @RequestParam(required=false) Integer decade,
            @RequestParam(defaultValue="false") boolean favorite, @RequestParam(defaultValue="false") boolean reviewed) {
        return Statistics.calculate(store.view(), artist, year, decade, favorite, reviewed);
    }
}
