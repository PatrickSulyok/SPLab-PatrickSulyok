package com.musiccollection.manager.service;

import com.musiccollection.manager.dto.EntryView;
import com.musiccollection.manager.model.*;
import com.musiccollection.manager.repository.EntryRepository;
import jakarta.persistence.EntityManager;
import java.util.*;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CollectionStore {
    private final EntryRepository repository;
    private final EntityManager em;
    private final TransactionTemplate transaction;

    public CollectionStore(EntryRepository repository, EntityManager em, TransactionTemplate transaction) {
        this.repository = repository;
        this.em = em;
        this.transaction = transaction;
    }

    public synchronized <T> T write(Function<Tree, T> operation) {
        return transaction.execute(status -> operation.apply(new Tree(repository.findAll(), em)));
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<EntryView> view() {
        return new Tree(repository.findAll(), em).view();
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public EntryView view(UUID id) {
        Tree tree = new Tree(repository.findAll(), em);
        return tree.view(tree.get(id));
    }

    public static class Tree {
        private final Map<UUID, CollectionEntry> entries = new LinkedHashMap<>();
        private final Map<UUID, List<CollectionEntry>> branches = new HashMap<>();
        private final EntityManager em;

        Tree(List<CollectionEntry> rows, EntityManager em) {
            this.em = em;
            rows.forEach(row -> index(org.hibernate.Hibernate.unproxy(row, CollectionEntry.class)));
            branches.values().forEach(list -> list.sort(Comparator.comparingInt(e -> e.position)));
        }

        private void index(CollectionEntry entry) {
            entries.put(entry.id, entry);
            UUID parent = entry.parent == null ? null : entry.parent.getId();
            branches.computeIfAbsent(parent, key -> new ArrayList<>()).add(entry);
        }

        public CollectionEntry get(UUID id) {
            CollectionEntry entry = entries.get(id);
            if (entry == null) throw new Problem(HttpStatus.NOT_FOUND, "This item is no longer in the collection.");
            return entry;
        }

        public List<CollectionEntry> children(CollectionEntry parent) {
            return branches.getOrDefault(parent == null ? null : parent.getId(), List.of());
        }

        public CollectionEntry parent(CollectionEntry e) {
            return e.parent == null ? null : get(e.parent.getId());
        }

        public Collection<CollectionEntry> all() {
            return entries.values();
        }

        public CollectionEntry add(Kind kind, CollectionEntry parent, String title) {
            int position = children(parent).stream().mapToInt(e -> e.position).max().orElse(0) + 1;
            return insert(new CollectionEntry(kind, parent, title.strip(), position));
        }

        public CollectionEntry insert(CollectionEntry entry) {
            em.persist(entry);
            index(entry);
            return entry;
        }

        public void remove(CollectionEntry entry) {
            List.copyOf(children(entry)).forEach(this::remove);
            children(parent(entry)).remove(entry);
            branches.remove(entry.id);
            entries.remove(entry.id);
            em.remove(entry);
        }

        public void flushAndDetach() {
            em.flush();
            em.clear();
        }

        public List<EntryView> view() {
            return children(null).stream().map(this::view).toList();
        }

        private EntryView view(CollectionEntry entry) {
            return EntryView.from(entry, children(entry).stream().map(this::view).toList());
        }
    }
}
