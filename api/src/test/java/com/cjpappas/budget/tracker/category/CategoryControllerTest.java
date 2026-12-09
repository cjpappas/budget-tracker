package com.cjpappas.budget.tracker.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import com.cjpappas.budget.tracker.exceptions.BusinessRuleException;
import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(CategoryController.class)
@WithMockUser
class CategoryControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    CategoryService categoryService;

    @Test
    void listReturns200() {
        Category category = category(1L);
        given(categoryService.list()).willReturn(List.of(category));

        MvcTestResult result = mvc.get().uri("/api/v1/categories").exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.OK),
                () -> assertThat(result).bodyJson().isLenientlyEqualTo("[{ \"id\": 1, \"name\": \"Food\" }]"));
    }

    @Test
    void createReturns201WithCategory() {
        Category category = category(1L);
        given(categoryService.create("Food", CategoryKind.EXPENSE)).willReturn(category);

        MvcTestResult result = mvc.post()
                .uri("/api/v1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Food\", \"kind\": \"EXPENSE\" }")
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.CREATED),
                () -> assertThat(result).bodyJson().isLenientlyEqualTo("""
                    {
                        "id": 1,
                        "name": "Food",
                        "kind": "EXPENSE"
                    }
                """));
    }

    @Test
    void createReturns400WhenNameInvalid() {
        MvcTestResult result = mvc.post()
                .uri("/api/v1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"\", \"kind\": \"EXPENSE\" }")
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
    void createReturns400WhenKindInvalid() {
        MvcTestResult result = mvc.post()
                .uri("/api/v1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Food\", \"kind\": \"INVALID\" }")
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.BAD_REQUEST),
                () -> assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Failed to read request"));
    }

    @Test
    void createReturns409WhenNameTaken() {
        given(categoryService.create("Food", CategoryKind.EXPENSE))
                .willThrow(new BusinessRuleException("A category named 'Food' already exists"));

        MvcTestResult result = mvc.post()
                .uri("/api/v1/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Food\", \"kind\": \"EXPENSE\" }")
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.CONFLICT),
                () -> assertThat(result)
                        .bodyJson()
                        .extractingPath("$.detail")
                        .isEqualTo("A category named 'Food' already exists"));
    }

    @Test
    void updateReturns200WithUpdatedName() {
        Category category = category(1L);
        category.setName("Transport");

        given(categoryService.update(1L, "Transport", CategoryKind.EXPENSE)).willReturn(category);

        MvcTestResult result = mvc.put()
                .uri("/api/v1/categories/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Transport\", \"kind\": \"EXPENSE\" }")
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.OK),
                () -> assertThat(result).bodyJson().extractingPath("$.name").isEqualTo("Transport"));
    }

    @Test
    void updateReturns404WhenCategoryMissing() {
        given(categoryService.update(99L, "Food", CategoryKind.EXPENSE))
                .willThrow(new NotFoundException("Category", 99L));

        MvcTestResult result = mvc.put()
                .uri("/api/v1/categories/99")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Food\", \"kind\": \"EXPENSE\" }")
                .with(csrf())
                .exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void updateReturns409WhenNameTaken() {
        given(categoryService.update(1L, "Food", CategoryKind.EXPENSE))
                .willThrow(new BusinessRuleException("A category named 'Food' already exists"));

        MvcTestResult result = mvc.put()
                .uri("/api/v1/categories/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Food\", \"kind\": \"EXPENSE\" }")
                .with(csrf())
                .exchange();

        assertAll(
                () -> assertThat(result).hasStatus(HttpStatus.CONFLICT),
                () -> assertThat(result)
                        .bodyJson()
                        .extractingPath("$.detail")
                        .isEqualTo("A category named 'Food' already exists"));
    }

    @Test
    void updateReturns400WhenNameInvalid() {
        MvcTestResult result = mvc.put()
                .uri("/api/v1/categories/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"\", \"kind\": \"EXPENSE\" }")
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
    void deleteReturns204() {
        MvcTestResult result =
                mvc.delete().uri("/api/v1/categories/1").with(csrf()).exchange();

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void deleteReturns404WhenCategoryMissing() {
        willThrow(new NotFoundException("Category", 99L)).given(categoryService).delete(99L);

        MvcTestResult result =
                mvc.delete().uri("/api/v1/categories/99").with(csrf()).exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }

    private static Category category(long id) {
        Category category = new Category("Food", CategoryKind.EXPENSE);
        category.setId(id);
        return category;
    }
}
