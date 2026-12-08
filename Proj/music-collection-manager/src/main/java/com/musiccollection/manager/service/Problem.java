package com.musiccollection.manager.service;

import org.springframework.http.HttpStatus;

public class Problem extends RuntimeException {
    public final HttpStatus status;

    public Problem(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static void require(boolean valid, String message) {
        if (!valid) throw new Problem(HttpStatus.BAD_REQUEST, message);
    }

    public static void unique(boolean valid, String message) {
        if (!valid) throw new Problem(HttpStatus.CONFLICT, message);
    }
}
