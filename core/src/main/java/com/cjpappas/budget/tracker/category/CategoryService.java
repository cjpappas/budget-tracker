package com.cjpappas.budget.tracker.category;

import com.cjpappas.budget.tracker.exceptions.BusinessRuleException;
import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public List<Category> list() {
        return List.copyOf(categoryRepository.findAll(Sort.by("name")));
    }

    @Transactional
    public Category create(String name, CategoryKind kind, @Nullable Long parentId) {
        Category parent = parentId == null ? null : get(parentId);

        if (parent != null) {
            requireNoParent(parent);
            requireSameKindAsParent(parent, kind);
        }

        return categoryRepository.save(new Category(name, kind, parent));
    }

    @Transactional
    public Category update(Long id, String name, CategoryKind kind, @Nullable Long parentId) {
        if (id.equals(parentId)) {
            throw new BusinessRuleException("A category can't be its own parent");
        }

        Category category = get(id);
        Category parent = parentId == null ? null : get(parentId);

        if (parent != null) {
            requireNoParent(parent);
            requireSameKindAsParent(parent, kind);
            requireNoChildren(category, "Can't add a category with children to a parent");
        }

        if (category.getKind() != kind) {
            requireNoChildren(category, "Can't change the kind of a category that has children");
        }

        category.setName(name);
        category.setParent(parent);
        category.setKind(kind);

        return category;
    }

    @Transactional
    public void delete(Long id) {
        Category category = get(id);

        requireNoChildren(category, "Can't delete a category that has children");

        categoryRepository.delete(category);
    }

    private Category get(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> new NotFoundException("Category", id));
    }

    private void requireNoParent(Category category) {
        if (category.getParent() != null) {
            throw new BusinessRuleException("Categories can only be nested two levels deep");
        }
    }

    private void requireSameKindAsParent(Category parent, CategoryKind kind) {
        if (parent.getKind() != kind) {
            throw new BusinessRuleException("Child categories must be the same kind as the parent");
        }
    }

    private void requireNoChildren(Category category, String message) {
        if (categoryRepository.existsByParentId(category.getId())) {
            throw new BusinessRuleException(message);
        }
    }
}
