package com.musiccollection.manager.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

@Entity
@Table(name = "collection_entry", indexes = @Index(name = "idx_entry_parent", columnList = "parent_id"))
public class CollectionEntry {
    @Id public UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Kind kind;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "parent_id") public CollectionEntry parent;
    @Column(nullable = false, length = 500) public String title;
    @Column(name = "sort_position", nullable = false) public int position;
    public Integer releaseYear;
    @Enumerated(EnumType.STRING) public ReleaseType releaseType;
    public UUID musicBrainzId;
    @Column(length = 2000) public String coverUrl;
    public Integer durationSeconds;
    @Column(nullable = false) public Instant createdAt;
    @Enumerated(EnumType.STRING) public ListeningStatus status;
    public LocalDate firstFinished;
    public boolean favorite;
    @Column(precision = 3, scale = 1) public BigDecimal personal;
    @Column(precision = 3, scale = 1) public BigDecimal general;
    @Column(length = 30000) public String review;
    @ElementCollection @CollectionTable(name = "rating_change", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "change_index") @Fetch(FetchMode.SUBSELECT)
    public List<RatingChange> history = new ArrayList<>();
    @ElementCollection @CollectionTable(name = "listening_impression", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "note_index") @Fetch(FetchMode.SUBSELECT)
    public List<Impression> impressions = new ArrayList<>();

    protected CollectionEntry() {}

    public CollectionEntry(Kind kind, CollectionEntry parent, String title, int position) {
        this.id = UUID.randomUUID();
        this.kind = kind;
        this.parent = parent;
        this.title = title;
        this.position = position;
        this.createdAt = Instant.now();
        if (kind == Kind.EDITION) status = ListeningStatus.WANT_TO_LISTEN;
    }

    public UUID getId() {
        return id;
    }
}
