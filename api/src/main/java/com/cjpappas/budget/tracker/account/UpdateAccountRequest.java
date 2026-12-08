package com.cjpappas.budget.tracker.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateAccountRequest(
        @NotBlank @Size(max = 100) String name,

        @NotNull AccountType type,

        @NotNull @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter ISO currency code")
        String currency,

        @NotNull Long openingBalanceCents) {}
