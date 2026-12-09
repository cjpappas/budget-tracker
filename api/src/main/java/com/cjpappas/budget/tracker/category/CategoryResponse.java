package com.cjpappas.budget.tracker.category;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(requiredProperties = {"id", "name", "kind"})
public record CategoryResponse(Long id, String name, CategoryKind kind) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getKind());
    }
}
