package com.musiccollection.manager.controller;

import com.musiccollection.manager.dto.*;
import com.musiccollection.manager.service.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalog;
    private final CollectionStore store;

    public CatalogController(CatalogService catalog, CollectionStore store) {
        this.catalog = catalog;
        this.store = store;
    }

    @GetMapping("/collection")
    public List<EntryView> collection() { return store.view(); }

    @GetMapping("/entries/{id}")
    public EntryView entry(@PathVariable UUID id) { return store.view(id); }

    @PostMapping("/editions") @ResponseStatus(HttpStatus.CREATED)
    public UUID add(@Valid @RequestBody AlbumDraft draft) { return catalog.add(draft); }

    @PutMapping("/entries/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void edit(@PathVariable UUID id, @Valid @RequestBody EditMetadata edit) { catalog.edit(id, edit); }

    @PostMapping("/entries/{id}/children") @ResponseStatus(HttpStatus.CREATED)
    public UUID append(@PathVariable UUID id, @Valid @RequestBody EditMetadata edit) {
        return catalog.append(id, edit);
    }

    @DeleteMapping("/entries/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @RequestParam(defaultValue="false") boolean confirmed) {
        catalog.delete(id, confirmed);
    }
}
