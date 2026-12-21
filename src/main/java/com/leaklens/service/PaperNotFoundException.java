package com.leaklens.service;

/** Raised when a paper id is not registered; mapped to HTTP 404. */
public class PaperNotFoundException extends RuntimeException {

    public PaperNotFoundException(String paperId) {
        super("no registered paper with id " + paperId);
    }
}
