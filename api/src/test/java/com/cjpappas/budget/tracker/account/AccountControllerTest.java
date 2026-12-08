package com.cjpappas.budget.tracker.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(AccountController.class)
@WithMockUser
class AccountControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    AccountService accountService;

    private static Account newAccount(long id) {
        Account account = new Account("Everyday", AccountType.SPENDING, "AUD", 10_000);
        account.setId(id);
        return account;
    }

    @Test
    void listReturns200WithPagination() {
        Account account = newAccount(1L);
        given(accountService.list(any())).willReturn(new PageImpl<>(List.of(account)));

        MvcTestResult result = mvc.get().uri("/api/v1/accounts").exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.OK),
                () -> assertThat(result).bodyJson().isLenientlyEqualTo("""
                {
                    "content": [
                        { "id": 1, "name": "Everyday" }
                    ],
                    "page": {
                        "totalElements": 1,
                        "totalPages": 1
                    }
                }
            """));
    }

    @Test
    void getReturns200WithAccount() {
        Account account = newAccount(1L);
        given(accountService.get(1L)).willReturn(account);
        given(accountService.balanceOf(account)).willReturn(10_000L);

        MvcTestResult result = mvc.get().uri("/api/v1/accounts/1").exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.OK),
                () -> assertThat(result).bodyJson().isLenientlyEqualTo("""
                    {
                        "id": 1,
                        "name": "Everyday",
                        "type": "SPENDING",
                        "currency": "AUD",
                        "openingBalanceCents": 10000,
                        "balanceCents": 10000
                    }
                """));
    }

    @Test
    void getReturns404WhenAccountMissing() {
        given(accountService.get(99L)).willThrow(new NotFoundException("Account", 99L));

        MvcTestResult result = mvc.get().uri("/api/v1/accounts/99").exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void createReturns201WithLocation() {
        Account account = newAccount(1L);
        given(accountService.create("Everyday", AccountType.SPENDING, "AUD", 10_000L))
                .willReturn(account);

        MvcTestResult result = mvc.post()
                .uri("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Everyday", "type": "SPENDING", "currency": "AUD", "openingBalanceCents": 10000 }
                """)
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.CREATED),
                () -> assertThat(result).hasHeader("Location", "http://localhost/api/v1/accounts/1"));
    }

    @Test
    void createReturns400WhenNameInvalid() {
        MvcTestResult result = mvc.post()
                .uri("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "", "type": "SPENDING", "currency": "AUD", "openingBalanceCents": 10000 }
                """)
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.BAD_REQUEST),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Validation failed"),
                () -> assertThat(result)
                        .bodyJson()
                        .extractingPath("$.errors.name[0]")
                        .isEqualTo("must not be blank"));
    }

    @Test
    void createReturns400WhenTypeInvalid() {
        MvcTestResult result = mvc.post()
                .uri("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Everyday", "type": "INVALID", "currency": "AUD", "openingBalanceCents": 10000 }
                """)
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.BAD_REQUEST),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Failed to read request"));
    }

    @Test
    void createReturns400WhenCurrencyInvalid() {
        MvcTestResult result = mvc.post()
                .uri("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Everyday", "type": "SPENDING", "currency": "aud", "openingBalanceCents": 10000 }
                """)
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.BAD_REQUEST),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Validation failed"),
                () -> assertThat(result)
                        .bodyJson()
                        .extractingPath("$.errors.currency[0]")
                        .isEqualTo("must be a 3-letter ISO currency code"));
    }

    @Test
    void createReturns400WhenOpeningBalanceCentsMissing() {
        MvcTestResult result = mvc.post()
                .uri("/api/v1/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Everyday", "type": "SPENDING", "currency": "AUD" }
                """)
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.BAD_REQUEST),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Validation failed"),
                () -> assertThat(result)
                        .bodyJson()
                        .extractingPath("$.errors.openingBalanceCents[0]")
                        .isEqualTo("must not be null"));
    }

    @Test
    void updateReturns200WithUpdatedName() {
        Account account = newAccount(1L);
        account.setName("Not Everyday");

        given(accountService.update(1L, "Not Everyday", AccountType.SPENDING, "AUD", 10_000L))
                .willReturn(account);

        MvcTestResult result = mvc.put()
                .uri("/api/v1/accounts/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Not Everyday", "type": "SPENDING", "currency": "AUD", "openingBalanceCents": 10000 }
                """)
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.OK),
                () -> assertThat(result).bodyJson().extractingPath("$.name").isEqualTo("Not Everyday"));
    }

    @Test
    void updateReturns404WhenAccountMissing() {
        given(accountService.update(99L, "Not Everyday", AccountType.SPENDING, "AUD", 10_000L))
                .willThrow(new NotFoundException("Account", 99L));

        MvcTestResult result = mvc.put()
                .uri("/api/v1/accounts/99")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Not Everyday", "type": "SPENDING", "currency": "AUD", "openingBalanceCents": 10000 }
                """)
                .with(csrf())
                .exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteReturns204() {
        MvcTestResult result =
                mvc.delete().uri("/api/v1/accounts/1").with(csrf()).exchange();

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void deleteReturns404WhenAccountMissing() {
        willThrow(new NotFoundException("Account", 99L)).given(accountService).delete(99L);

        MvcTestResult result =
                mvc.delete().uri("/api/v1/accounts/99").with(csrf()).exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }
}
