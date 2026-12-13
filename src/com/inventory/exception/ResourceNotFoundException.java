package com.inventory.exception;

public class ResourceNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ResourceNotFoundException(String resource, int id) {
        super(resource + " with ID " + id + " was not found");
    }
}
