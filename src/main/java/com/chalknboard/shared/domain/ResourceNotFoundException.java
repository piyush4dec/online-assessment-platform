package com.chalknboard.shared.domain;

/** Entity absent, or present but belonging to another tenant (both reported identically). */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + " not found: " + id);
    }
}
