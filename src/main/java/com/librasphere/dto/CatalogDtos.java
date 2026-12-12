package com.librasphere.dto;

import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.validation.ValidIsbn;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record AuthorDto(Long id, String name, String biography, String nationality) {}

    public record AuthorRequest(
            @NotBlank @Size(max = 150) String name,
            String biography,
            @Size(max = 80) String nationality
    ) {}

    public record PublisherDto(Long id, String name, String website, String address, String contactEmail) {}

    public record PublisherRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 255) String website,
            @Size(max = 255) String address,
            @Email @Size(max = 150) String contactEmail
    ) {}

    public record CategoryDto(Long id, String name, String slug, String description, String colorCode, long bookCount) {}

    public record CategoryRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @Size(max = 20) String colorCode
    ) {}

    public record BookCopyDto(
            Long id,
            Long bookId,
            String bookTitle,
            String bookIsbn,
            String copyCode,
            String barcode,
            CopyStatus status,
            String shelfLocation,
            String conditionNotes,
            LocalDate acquiredAt
    ) {}

    public record AddCopiesRequest(
            @NotNull @Min(1) @Max(50) Integer quantity,
            @Size(max = 80) String shelfLocation,
            @Size(max = 255) String conditionNotes,
            LocalDate acquiredAt
    ) {}

    public record UpdateCopyStatusRequest(
            @NotNull CopyStatus status,
            @Size(max = 80) String shelfLocation,
            @Size(max = 255) String conditionNotes
    ) {}

    public record BookResponse(
            Long id,
            String title,
            String isbn,
            Long publisherId,
            String publisherName,
            Long categoryId,
            String categoryName,
            String categoryColor,
            Integer publicationYear,
            String language,
            String description,
            String edition,
            Integer pageCount,
            String coverImageUrl,
            boolean archived,
            List<AuthorDto> authors,
            long totalCopies,
            long availableCopies,
            long issuedCopies,
            long reservedCopies,
            long waitingReservations,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record BookRequest(
            @NotBlank @Size(max = 255) String title,
            @NotBlank @ValidIsbn String isbn,
            Long publisherId,
            @Size(max = 150) String publisherName,
            @NotNull(message = "Category is required") Long categoryId,
            @Min(1000) @Max(2100) Integer publicationYear,
            @NotBlank @Size(max = 60) String language,
            String description,
            @Size(max = 60) String edition,
            @Min(1) Integer pageCount,
            @Size(max = 500) String coverImageUrl,
            List<Long> authorIds,
            List<String> newAuthorNames,
            @Min(0) @Max(50) Integer initialCopies,
            @Size(max = 80) String shelfLocation
    ) {}
}
