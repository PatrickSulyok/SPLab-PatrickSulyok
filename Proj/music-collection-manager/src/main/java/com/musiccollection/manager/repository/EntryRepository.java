package com.musiccollection.manager.repository;

import com.musiccollection.manager.model.CollectionEntry;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntryRepository extends JpaRepository<CollectionEntry, UUID> {}
