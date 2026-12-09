package com.cjpappas.budget.tracker.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.cjpappas.budget.tracker.exceptions.BusinessRuleException;
import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(GlobalExceptionHandlerTest.TestController.class)
@Import(GlobalExceptionHandlerTest.TestController.class)
@WithMockUser
class GlobalExceptionHandlerTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void notFoundReturnsProblemDetail() {
        MvcTestResult result = mvc.get().uri("/test/not-found").exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.NOT_FOUND),
                () -> assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Thing 42 not found"));
    }

    @Test
    void conflictReturnsProblemDetail() {
        MvcTestResult result = mvc.get().uri("/test/conflict").exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.CONFLICT),
                () -> assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Violated some rule"));
    }

    @Test
    void unexpectedExceptionReturnsProblemDetail() {
        MvcTestResult result = mvc.get().uri("/test/unexpected").exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR),
                () -> assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Unexpected error"),
                () -> assertThat(result).bodyText().doesNotContain("Some secret internal message"));
    }

    @Test
    void failedValidationReturnsProblemDetail() {
        final MvcTestResult result = mvc.post()
                .uri("/test/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"\"}")
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.BAD_REQUEST),
                () -> assertThat(result).hasContentType(MediaType.APPLICATION_PROBLEM_JSON),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Validation failed"),
                () -> assertThat(result)
                        .bodyJson()
                        .extractingPath("$.errors.name[0]")
                        .isEqualTo("must not be blank"));
    }

    record TestRequest(@NotBlank String name) {}

    @RestController
    static class TestController {
        @GetMapping("/test/not-found")
        void notFound() {
            throw new NotFoundException("Thing", 42);
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new BusinessRuleException("Violated some rule");
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new RuntimeException("Some secret internal message");
        }

        @PostMapping("/test/validate")
        void validate(@Valid @RequestBody TestRequest request) {}
    }
}
