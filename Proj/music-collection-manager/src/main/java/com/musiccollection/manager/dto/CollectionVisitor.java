package com.musiccollection.manager.dto;

public interface CollectionVisitor {
    default void artist(EntryView entry) {}
    default void album(EntryView entry) {}
    default void edition(EntryView entry) {}
    default void disc(EntryView entry) {}
    default void song(EntryView entry) {}
}
