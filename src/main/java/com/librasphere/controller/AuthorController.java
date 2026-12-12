package com.librasphere.controller;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.CatalogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/authors")
@Tag(name = "Authors", description = "Author catalog lookup and management")
public class AuthorController {

    private final CatalogService catalogService;

    public AuthorController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public PagedResponse<CatalogDtos.AuthorDto> listAuthors(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return catalogService.searchAuthors(search, PageRequest.of(page, size, Sort.by("name")));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public ResponseEntity<CatalogDtos.AuthorDto> createAuthor(@Valid @RequestBody CatalogDtos.AuthorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createAuthor(request, SecurityUtils.requireCurrentUser()));
    }
}
