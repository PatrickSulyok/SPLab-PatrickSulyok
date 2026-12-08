package com.musiccollection.manager.controller;

import com.musiccollection.manager.dto.Backup;
import com.musiccollection.manager.service.TransferService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class TransferController {
    private final TransferService transfer;
    public TransferController(TransferService transfer) { this.transfer = transfer; }

    @GetMapping("/backup")
    public ResponseEntity<Backup> backup() {
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=music-collection.json")
                .body(transfer.backup());
    }

    @PostMapping("/restore") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@RequestParam(defaultValue="false") boolean confirmed, @RequestBody Backup backup) {
        transfer.restore(backup, confirmed);
    }

    @GetMapping(value="/export.csv", produces="text/csv;charset=UTF-8")
    public ResponseEntity<String> csv() {
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=music-collection.csv")
                .body(transfer.csv());
    }
}
