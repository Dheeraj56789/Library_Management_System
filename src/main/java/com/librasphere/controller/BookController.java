package com.librasphere.controller;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.CatalogService;
import com.librasphere.service.FileStorageService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/books")
@Tag(name = "Books", description = "Book catalog search, CRUD, cover image upload, and physical copies")
public class BookController {

    private final CatalogService catalogService;
    private final FileStorageService fileStorageService;

    public BookController(CatalogService catalogService, FileStorageService fileStorageService) {
        this.catalogService = catalogService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    public PagedResponse<CatalogDtos.BookResponse> searchBooks(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Integer publicationYear,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @RequestParam(defaultValue = "newest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        boolean allowArchived = includeArchived && SecurityUtils.isStaff(SecurityUtils.getCurrentUserOrNull());
        return catalogService.searchBooks(search, categoryId, publicationYear, availableOnly, allowArchived, sort, page, size);
    }

    @GetMapping("/{id}")
    public CatalogDtos.BookResponse getBook(@PathVariable Long id) {
        return catalogService.getBookDetails(id);
    }

    @GetMapping("/{id}/similar")
    public List<CatalogDtos.BookResponse> getSimilar(@PathVariable Long id,
                                                     @RequestParam(defaultValue = "4") int limit) {
        return catalogService.getSimilarBooks(id, Math.min(limit, 12));
    }

    @GetMapping("/{id}/copies")
    public List<CatalogDtos.BookCopyDto> getBookCopies(@PathVariable Long id) {
        return catalogService.getCopiesByBook(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public ResponseEntity<CatalogDtos.BookResponse> createBook(@Valid @RequestBody CatalogDtos.BookRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createBook(request, SecurityUtils.requireCurrentUser()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public CatalogDtos.BookResponse updateBook(@PathVariable Long id,
                                               @Valid @RequestBody CatalogDtos.BookRequest request) {
        return catalogService.updateBook(id, request, SecurityUtils.requireCurrentUser());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public ResponseEntity<Void> deleteOrArchiveBook(@PathVariable Long id,
                                                    @RequestParam(defaultValue = "false") boolean hardDelete) {
        catalogService.deleteOrArchiveBook(id, hardDelete, SecurityUtils.requireCurrentUser());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/unarchive")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public CatalogDtos.BookResponse unarchiveBook(@PathVariable Long id) {
        return catalogService.unarchiveBook(id, SecurityUtils.requireCurrentUser());
    }

    @PostMapping("/{id}/copies")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public ResponseEntity<List<CatalogDtos.BookCopyDto>> addCopies(@PathVariable Long id,
                                                                   @Valid @RequestBody CatalogDtos.AddCopiesRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.addCopies(id, request, SecurityUtils.requireCurrentUser()));
    }

    @PostMapping(value = "/covers/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public ResponseEntity<Map<String, String>> uploadCover(@RequestParam("file") MultipartFile file) {
        String url = fileStorageService.storeCoverImage(file);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("coverImageUrl", url));
    }
}
