package com.librasphere.controller;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.CatalogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Copies & Publishers", description = "Physical book copy inventory and publisher lookup")
public class CopyController {

    private final CatalogService catalogService;

    public CopyController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/copies")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public PagedResponse<CatalogDtos.BookCopyDto> searchCopies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CopyStatus status,
            @RequestParam(required = false) Long bookId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return catalogService.searchCopies(search, status, bookId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @PatchMapping("/copies/{copyId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public CatalogDtos.BookCopyDto updateCopyStatus(@PathVariable Long copyId,
                                                    @Valid @RequestBody CatalogDtos.UpdateCopyStatusRequest request) {
        return catalogService.updateCopyStatus(copyId, request, SecurityUtils.requireCurrentUser());
    }

    @GetMapping("/publishers")
    public List<CatalogDtos.PublisherDto> listPublishers() {
        return catalogService.getAllPublishers();
    }
}
