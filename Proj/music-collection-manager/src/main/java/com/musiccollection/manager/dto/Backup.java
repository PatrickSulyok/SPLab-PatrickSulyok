package com.musiccollection.manager.dto;

import java.time.Instant;
import java.util.List;

public record Backup(String format, int version, Instant exportedAt, List<EntryView> artists) {}
