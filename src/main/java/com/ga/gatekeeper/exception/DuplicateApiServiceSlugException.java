package com.ga.gatekeeper.exception;

public class DuplicateApiServiceSlugException extends RuntimeException {

    public DuplicateApiServiceSlugException(String slug) {
        super("API service slug already exists: " + slug);
    }
}
