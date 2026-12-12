package com.librasphere.controller;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.CatalogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "Categories", description = "Book category management")
public class CategoryController {

    private final CatalogService catalogService;

    public CategoryController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<CatalogDtos.CategoryDto> listCategories() {
        return catalogService.getAllCategories();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.CategoryDto> createCategory(@Valid @RequestBody CatalogDtos.CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createCategory(request, SecurityUtils.requireCurrentUser()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogDtos.CategoryDto updateCategory(@PathVariable Long id,
                                                  @Valid @RequestBody CatalogDtos.CategoryRequest request) {
        return catalogService.updateCategory(id, request, SecurityUtils.requireCurrentUser());
    }
}
