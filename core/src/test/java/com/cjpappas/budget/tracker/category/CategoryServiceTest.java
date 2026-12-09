package com.cjpappas.budget.tracker.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.cjpappas.budget.tracker.exceptions.BusinessRuleException;
import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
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
    void createThrowsNotFoundWhenParentMissing() {
        given(categoryRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.create("Groceries", CategoryKind.EXPENSE, 1L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Category 1 not found");
    }

    @Test
    void createRejectsParentThatHasAParent() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        Category groceries = category(2L, "Groceries", CategoryKind.EXPENSE, food);
        given(categoryRepository.findById(2L)).willReturn(Optional.of(groceries));

        assertThatThrownBy(() -> categoryService.create("Vegetables", CategoryKind.EXPENSE, 2L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Categories can only be nested two levels deep");

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void createRejectsDifferentKindToParent() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));

        assertThatThrownBy(() -> categoryService.create("Groceries", CategoryKind.INCOME, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Child categories must be the same kind as the parent");

        verify(categoryRepository, never()).save(any());
    }

    @Test
    void createSavesCategoryWithNoParent() {
        given(categoryRepository.save(any(Category.class))).willAnswer(invocation -> invocation.getArgument(0));

        Category created = categoryService.create("Groceries", CategoryKind.EXPENSE, null);

        assertThat(created)
                .extracting(Category::getName, Category::getKind, Category::getParent)
                .containsExactly("Groceries", CategoryKind.EXPENSE, null);
    }

    @Test
    void createSavesCategoryUnderParent() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.save(any(Category.class))).willAnswer(invocation -> invocation.getArgument(0));

        Category created = categoryService.create("Groceries", CategoryKind.EXPENSE, 1L);

        assertThat(created.getParent()).isSameAs(food);
    }

    @Test
    void updateRejectsCategoryAsItsOwnParent() {
        assertThatThrownBy(() -> categoryService.update(1L, "Food", CategoryKind.EXPENSE, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A category can't be its own parent");

        verifyNoInteractions(categoryRepository);
    }

    @Test
    void updateThrowsNotFoundWhenCategoryMissing() {
        given(categoryRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(1L, "Groceries", CategoryKind.EXPENSE, null))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Category 1 not found");
    }

    @Test
    void updateThrowsNotFoundWhenParentMissing() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.findById(2L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.update(1L, "Groceries", CategoryKind.EXPENSE, 2L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Category 2 not found");
    }

    @Test
    void updateRejectsParentThatHasAParent() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        Category groceries = category(2L, "Groceries", CategoryKind.EXPENSE, food);
        Category vegetables = category(3L, "Vegetables", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(2L)).willReturn(Optional.of(groceries));
        given(categoryRepository.findById(3L)).willReturn(Optional.of(vegetables));

        assertThatThrownBy(() -> categoryService.update(3L, "Vegetables", CategoryKind.EXPENSE, 2L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Categories can only be nested two levels deep");
    }

    @Test
    void updateRejectsDifferentKindToParent() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        Category groceries = category(2L, "Groceries", CategoryKind.EXPENSE, food);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.findById(2L)).willReturn(Optional.of(groceries));

        assertThatThrownBy(() -> categoryService.update(2L, "Groceries", CategoryKind.INCOME, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Child categories must be the same kind as the parent");
    }

    @Test
    void updateRejectsGivingParentToCategoryWithChildren() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        Category groceries = category(2L, "Groceries", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.findById(2L)).willReturn(Optional.of(groceries));
        given(categoryRepository.existsByParentId(2L)).willReturn(true);

        assertThatThrownBy(() -> categoryService.update(2L, "Groceries", CategoryKind.EXPENSE, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Can't add a category with children to a parent");
    }

    @Test
    void updateRejectsKindWhenCategoryHasChildren() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByParentId(1L)).willReturn(true);

        assertThatThrownBy(() -> categoryService.update(1L, "Food", CategoryKind.INCOME, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Can't change the kind of a category that has children");

        assertThat(food.getKind()).isEqualTo(CategoryKind.EXPENSE);
    }

    @Test
    void updateChangesKindChangeWhenCategoryHasNoChildren() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByParentId(1L)).willReturn(false);

        Category updated = categoryService.update(1L, "Food", CategoryKind.INCOME, null);

        assertThat(updated.getKind()).isEqualTo(CategoryKind.INCOME);
    }

    @Test
    void updateAppliesNameAndParent() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        Category groceries = category(2L, "Groceries", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.findById(2L)).willReturn(Optional.of(groceries));
        given(categoryRepository.existsByParentId(2L)).willReturn(false);

        Category updated = categoryService.update(2L, "Groceries", CategoryKind.EXPENSE, 1L);

        assertThat(updated.getName()).isEqualTo("Groceries");
        assertThat(updated.getParent()).isSameAs(food);
    }

    @Test
    void updateMovesChildToTopLevel() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        Category groceries = category(2L, "Food", CategoryKind.EXPENSE, food);
        given(categoryRepository.findById(2L)).willReturn(Optional.of(groceries));

        Category updated = categoryService.update(2L, "Groceries", CategoryKind.EXPENSE, null);

        assertThat(updated.getParent()).isNull();
    }

    @Test
    void deleteRejectsCategoryWithChildren() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByParentId(1L)).willReturn(true);

        assertThatThrownBy(() -> categoryService.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Can't delete a category that has children");

        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void deleteRemovesCategoryWithNoChildren() {
        Category food = category(1L, "Food", CategoryKind.EXPENSE, null);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(food));
        given(categoryRepository.existsByParentId(1L)).willReturn(false);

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

    private static Category category(Long id, String name, CategoryKind kind, @Nullable Category parent) {
        Category category = new Category(name, kind, parent);
        category.setId(id);
        return category;
    }
}
