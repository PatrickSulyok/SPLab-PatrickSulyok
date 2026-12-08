package com.musiccollection.manager.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Embeddable
public record Impression(UUID noteId, LocalDate notedOn, @Column(length = 12000) String body) {}
