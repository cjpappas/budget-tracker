package com.cjpappas.budget.tracker.account;

import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;

    @Transactional(readOnly = true)
    public Page<Account> list(Pageable pageable) {
        return accountRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Account get(Long id) {
        return accountRepository.findById(id).orElseThrow(() -> new NotFoundException("Account", id));
    }

    @Transactional
    public Account create(String name, AccountType type, String currency, Long openingBalanceCents) {
        return accountRepository.save(new Account(name, type, currency, openingBalanceCents));
    }

    @Transactional
    public Account update(Long id, String name, AccountType type, String currency, long openingBalanceCents) {
        Account account = get(id);
        account.setName(name);
        account.setType(type);
        account.setCurrency(currency);
        account.setOpeningBalanceCents(openingBalanceCents);
        return account;
    }

    @Transactional
    public void delete(Long id) {
        Account account = get(id);
        accountRepository.delete(account);
    }

    @Transactional(readOnly = true)
    public long balanceOf(Account account) {
        return account.getOpeningBalanceCents();
    }
}
