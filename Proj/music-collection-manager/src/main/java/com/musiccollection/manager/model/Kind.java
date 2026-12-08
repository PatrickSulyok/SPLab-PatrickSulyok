package com.musiccollection.manager.model;

public enum Kind {
    ARTIST, ALBUM, EDITION, DISC, SONG;

    public boolean rated() {
        return this == EDITION || this == SONG;
    }

    public boolean accepts(Kind child) {
        return ordinal() + 1 == child.ordinal();
    }
}
