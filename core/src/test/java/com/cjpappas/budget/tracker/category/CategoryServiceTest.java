package com.cjpappas.budget.tracker.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.cjpappas.budget.tracker.exceptions.BusinessRuleException;
import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryService categoryService;

    @Test
    void createRejectsDuplicateName() {
        given(categoryRepository.existsByNameIgnoreCase("Food")).willReturn(true);

        assertThatThrownBy(() -> categoryService.create("Food", CategoryKind.EXPENSE))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A category named 'Food' already exists");

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void createSavesCategory() {
        given(categoryRepository.existsByNameIgnoreCase("Food")).willReturn(false);
        given(categoryRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        Category created = categoryService.create("Food", CategoryKind.EXPENSE);

        assertThat(created)
                .extracting(Category::getName, Category::getKind)
                .containsExactly("Food", CategoryKind.EXPENSE);
    }

    @Test
    void createStripsWhitespaceFromName() {
        given(categoryRepository.existsByNameIgnoreCase("Food")).willReturn(false);
        given(categoryRepository.save(any())).willAnswer(inv -> inv.getArgument(0));

        Category created = categoryService.create("  Food ", CategoryKind.EXPENSE);

        assertThat(created.getName()).isEqualTo("Food");
    }

    @Test
    void updateThrowsNotFoundWhenCategoryMissing() {
        given(categoryRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(1L, "Food", CategoryKind.EXPENSE))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Category 1 not found");
    }

    @Test
    void updateRejectsDuplicateName() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByNameIgnoreCaseAndIdNot("Groceries", 1L))
                .willReturn(true);

        assertThatThrownBy(() -> categoryService.update(1L, "Groceries", CategoryKind.EXPENSE))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A category named 'Groceries' already exists");

        assertThat(food.getName()).isEqualTo("Food");
    }

    @Test
    void updateAllowsKeepingSameName() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByNameIgnoreCaseAndIdNot("Food", 1L)).willReturn(false);

        Category updated = categoryService.update(1L, "Food", CategoryKind.INCOME);

        assertThat(updated.getKind()).isEqualTo(CategoryKind.INCOME);
    }

    @Test
    void updateAppliesNameAndKind() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByNameIgnoreCaseAndIdNot("Transport", 1L))
                .willReturn(false);

        Category updated = categoryService.update(1L, "Transport", CategoryKind.INCOME);

        assertThat(updated)
                .extracting(Category::getName, Category::getKind)
                .containsExactly("Transport", CategoryKind.INCOME);
    }

    @Test
    void updateStripsWhitespaceFromName() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByNameIgnoreCaseAndIdNot("Transport", 1L))
                .willReturn(false);

        Category updated = categoryService.update(1L, "  Transport  ", CategoryKind.INCOME);

        assertThat(updated.getName()).isEqualTo("Transport");
    }

    @Test
    void deleteRemovesCategory() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));

        categoryService.delete(1L);

        verify(categoryRepository).delete(food);
    }

    @Test
    void deleteThrowsNotFoundWhenCategoryMissing() {
        given(categoryRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Category 1 not found");
    }

    private static Category category(Long id, String name, CategoryKind kind) {
        Category category = new Category(name, kind);
        category.setId(id);
        return category;
    }
}
