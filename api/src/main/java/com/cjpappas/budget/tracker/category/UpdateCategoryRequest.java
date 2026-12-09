package com.cjpappas.budget.tracker.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record UpdateCategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @Nullable Long parentId,
        @NotNull CategoryKind kind) {}
