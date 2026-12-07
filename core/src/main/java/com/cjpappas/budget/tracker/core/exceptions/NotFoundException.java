package com.cjpappas.budget.tracker.core.exceptions;

public class NotFoundException extends RuntimeException {
    public NotFoundException(String resource, Object id) {
        super("%s %s not found".formatted(resource, id));
    }
}
