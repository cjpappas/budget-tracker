package com.cjpappas.budget.tracker.category;

import com.cjpappas.budget.tracker.exceptions.BusinessRuleException;
import com.cjpappas.budget.tracker.exceptions.NotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
    public Category create(String name, CategoryKind kind) {
        String trimmed = name.strip();
        requireUniqueName(trimmed);

        return categoryRepository.save(new Category(trimmed, kind));
    }

    @Transactional
    public Category update(Long id, String name, CategoryKind kind) {
        Category category = get(id);

        String trimmed = name.strip();
        requireUniqueName(trimmed, id);

        category.setName(trimmed);
        category.setKind(kind);

        return category;
    }

    @Transactional
    public void delete(Long id) {
        Category category = get(id);

        categoryRepository.delete(category);
    }

    private Category get(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> new NotFoundException("Category", id));
    }

    private void requireUniqueName(String name) {
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessRuleException("A category named '%s' already exists".formatted(name));
        }
    }

    private void requireUniqueName(String name, Long id) {
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessRuleException("A category named '%s' already exists".formatted(name));
        }
    }
}
