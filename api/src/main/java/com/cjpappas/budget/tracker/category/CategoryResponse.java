package com.cjpappas.budget.tracker.category;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

@Schema(requiredProperties = {"id", "name", "kind"})
public record CategoryResponse(
        Long id, String name, CategoryKind kind, @Nullable Long parentId) {
    public static CategoryResponse from(Category category) {
        Category parent = category.getParent();
        return new CategoryResponse(
                category.getId(), category.getName(), category.getKind(), parent == null ? null : parent.getId());
    }
}
