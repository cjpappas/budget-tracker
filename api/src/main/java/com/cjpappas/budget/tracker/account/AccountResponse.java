package com.cjpappas.budget.tracker.account;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(requiredProperties = {"id", "name", "type", "currency", "openingBalanceCents", "balanceCents"})
public record AccountResponse(
        Long id, String name, AccountType type, String currency, long openingBalanceCents, long balanceCents) {
    public static AccountResponse from(Account account, long balanceCents) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getType(),
                account.getCurrency(),
                account.getOpeningBalanceCents(),
                balanceCents);
    }
}
