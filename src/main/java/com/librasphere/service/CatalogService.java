package com.librasphere.service;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.*;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.entity.enums.LoanStatus;
import com.librasphere.entity.enums.ReservationStatus;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.DuplicateResourceException;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import com.librasphere.validation.CodeGenerator;
import com.librasphere.validation.IsbnValidator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class CatalogService {

    private static final List<LoanStatus> ACTIVE_LOAN_STATUSES = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);
    private static final List<ReservationStatus> ACTIVE_RESERVATION_STATUSES =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY_FOR_PICKUP);

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final AuthorRepository authorRepository;
    private final PublisherRepository publisherRepository;
    private final CategoryRepository categoryRepository;
    private final BookLoanRepository bookLoanRepository;
    private final ReservationRepository reservationRepository;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public CatalogService(BookRepository bookRepository,
                          BookCopyRepository bookCopyRepository,
                          AuthorRepository authorRepository,
                          PublisherRepository publisherRepository,
                          CategoryRepository categoryRepository,
                          BookLoanRepository bookLoanRepository,
                          ReservationRepository reservationRepository,
                          AuditLogService auditLogService,
                          EntityMapper mapper) {
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.authorRepository = authorRepository;
        this.publisherRepository = publisherRepository;
        this.categoryRepository = categoryRepository;
        this.bookLoanRepository = bookLoanRepository;
        this.reservationRepository = reservationRepository;
        this.auditLogService = auditLogService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<CatalogDtos.BookResponse> searchBooks(String search,
                                                               Long categoryId,
                                                               Integer publicationYear,
                                                               boolean availableOnly,
                                                               boolean includeArchived,
                                                               String sortBy,
                                                               int page,
                                                               int size) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        if ("popularity".equalsIgnoreCase(sortBy) && normalizedSearch == null && categoryId == null
                && publicationYear == null && !availableOnly && !includeArchived) {
            Page<Book> popPage = bookRepository.findPopularBooks(PageRequest.of(page, size));
            return PagedResponse.from(popPage.map(mapper::toBookResponse));
        }

        Sort sort = switch (sortBy != null ? sortBy.toLowerCase() : "newest") {
            case "title", "title_asc" -> Sort.by(Sort.Direction.ASC, "title");
            case "title_desc" -> Sort.by(Sort.Direction.DESC, "title");
            case "oldest" -> Sort.by(Sort.Direction.ASC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<Book> result = bookRepository.searchCatalog(
                normalizedSearch, categoryId, publicationYear, availableOnly, includeArchived, pageable);
        return PagedResponse.from(result.map(mapper::toBookResponse));
    }

    @Transactional(readOnly = true)
    public CatalogDtos.BookResponse getBookDetails(Long id) {
        Book book = bookRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found with id: " + id));
        return mapper.toBookResponse(book);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.BookResponse> getSimilarBooks(Long bookId, int limit) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        return bookRepository.findSimilarByCategory(
                        book.getCategory().getId(), bookId, PageRequest.of(0, limit))
                .stream()
                .map(mapper::toBookResponse)
                .toList();
    }

    @Transactional
    public CatalogDtos.BookResponse createBook(CatalogDtos.BookRequest request, AppUser actor) {
        String normalizedIsbn = IsbnValidator.normalize(request.isbn());
        if (bookRepository.existsByIsbnIgnoreCase(normalizedIsbn)) {
            throw new DuplicateResourceException("A book with ISBN '" + normalizedIsbn + "' already exists in the catalog.");
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Selected category not found."));

        Publisher publisher = resolvePublisher(request.publisherId(), request.publisherName());
        Set<Author> authors = resolveAuthors(request.authorIds(), request.newAuthorNames());
        if (authors.isEmpty()) {
            throw new BusinessRuleException("Please select or enter at least one author.");
        }

        Book book = new Book();
        book.setTitle(request.title().trim());
        book.setIsbn(normalizedIsbn);
        book.setPublisher(publisher);
        book.setCategory(category);
        book.setPublicationYear(request.publicationYear());
        book.setLanguage(request.language().trim());
        book.setDescription(trimToNull(request.description()));
        book.setEdition(trimToNull(request.edition()));
        book.setPageCount(request.pageCount());
        book.setCoverImageUrl(trimToNull(request.coverImageUrl()));
        book.setAuthors(authors);
        book.setArchived(false);

        Book saved = bookRepository.save(book);

        int initialCopies = request.initialCopies() != null ? request.initialCopies() : 1;
        if (initialCopies > 0) {
            createCopiesInternal(saved, initialCopies, request.shelfLocation(), "New acquisition", LocalDate.now());
        }

        auditLogService.log(actor, "CREATE_BOOK", "BOOK", saved.getId(),
                "Added book '" + saved.getTitle() + "' (ISBN " + saved.getIsbn() + ") with " + initialCopies + " copies");
        return mapper.toBookResponse(saved);
    }

    @Transactional
    public CatalogDtos.BookResponse updateBook(Long id, CatalogDtos.BookRequest request, AppUser actor) {
        Book book = bookRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));

        String normalizedIsbn = IsbnValidator.normalize(request.isbn());
        if (bookRepository.existsByIsbnIgnoreCaseAndIdNot(normalizedIsbn, id)) {
            throw new DuplicateResourceException("Another book already uses ISBN '" + normalizedIsbn + "'.");
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Selected category not found."));

        Publisher publisher = resolvePublisher(request.publisherId(), request.publisherName());
        Set<Author> authors = resolveAuthors(request.authorIds(), request.newAuthorNames());
        if (authors.isEmpty()) {
            throw new BusinessRuleException("Please assign at least one author.");
        }

        book.setTitle(request.title().trim());
        book.setIsbn(normalizedIsbn);
        book.setPublisher(publisher);
        book.setCategory(category);
        book.setPublicationYear(request.publicationYear());
        book.setLanguage(request.language().trim());
        book.setDescription(trimToNull(request.description()));
        book.setEdition(trimToNull(request.edition()));
        book.setPageCount(request.pageCount());
        if (request.coverImageUrl() != null && !request.coverImageUrl().isBlank()) {
            book.setCoverImageUrl(request.coverImageUrl().trim());
        }
        book.setAuthors(authors);

        Book saved = bookRepository.save(book);
        auditLogService.log(actor, "UPDATE_BOOK", "BOOK", saved.getId(),
                "Updated book '" + saved.getTitle() + "'");
        return mapper.toBookResponse(saved);
    }

    @Transactional
    public void deleteOrArchiveBook(Long id, boolean hardDelete, AppUser actor) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));

        boolean hasActiveLoans = bookLoanRepository.existsByBookCopyBookIdAndStatusIn(id, ACTIVE_LOAN_STATUSES);
        boolean hasActiveReservations = reservationRepository.existsByBookIdAndStatusIn(id, ACTIVE_RESERVATION_STATUSES);
        if (hasActiveLoans || hasActiveReservations) {
            throw new BusinessRuleException(
                    "Cannot delete or archive this book because it has active loans or pending reservations.");
        }

        if (!hardDelete) {
            book.setArchived(true);
            bookRepository.save(book);
            auditLogService.log(actor, "ARCHIVE_BOOK", "BOOK", book.getId(),
                    "Archived book '" + book.getTitle() + "'");
            return;
        }

        List<BookCopy> copies = bookCopyRepository.findByBookIdOrderByIdAsc(id);
        for (BookCopy copy : copies) {
            if (bookLoanRepository.existsByBookCopyIdAndStatusIn(copy.getId(), List.of(LoanStatus.RETURNED, LoanStatus.LOST))) {
                throw new BusinessRuleException(
                        "Cannot permanently delete book with historical loan records; archive it instead.");
            }
        }
        bookCopyRepository.deleteAll(copies);
        bookRepository.delete(book);
        auditLogService.log(actor, "DELETE_BOOK", "BOOK", id, "Deleted book '" + book.getTitle() + "'");
    }

    @Transactional
    public CatalogDtos.BookResponse unarchiveBook(Long id, AppUser actor) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        book.setArchived(false);
        Book saved = bookRepository.save(book);
        auditLogService.log(actor, "UNARCHIVE_BOOK", "BOOK", saved.getId(),
                "Restored archived book '" + saved.getTitle() + "'");
        return mapper.toBookResponse(saved);
    }

    // --- Physical Copies ---

    @Transactional(readOnly = true)
    public List<CatalogDtos.BookCopyDto> getCopiesByBook(Long bookId) {
        if (!bookRepository.existsById(bookId)) {
            throw new ResourceNotFoundException("Book not found.");
        }
        return bookCopyRepository.findByBookIdOrderByIdAsc(bookId).stream()
                .map(mapper::toBookCopyDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<CatalogDtos.BookCopyDto> searchCopies(String search,
                                                               CopyStatus status,
                                                               Long bookId,
                                                               Pageable pageable) {
        String normalized = (search == null || search.isBlank()) ? null : search.trim();
        return PagedResponse.from(
                bookCopyRepository.searchCopies(normalized, status, bookId, pageable).map(mapper::toBookCopyDto)
        );
    }

    @Transactional
    public List<CatalogDtos.BookCopyDto> addCopies(Long bookId, CatalogDtos.AddCopiesRequest request, AppUser actor) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        List<BookCopy> created = createCopiesInternal(
                book,
                request.quantity(),
                request.shelfLocation(),
                request.conditionNotes(),
                request.acquiredAt() != null ? request.acquiredAt() : LocalDate.now()
        );
        auditLogService.log(actor, "ADD_COPIES", "BOOK", book.getId(),
                "Added " + created.size() + " physical copies to '" + book.getTitle() + "'");
        return created.stream().map(mapper::toBookCopyDto).toList();
    }

    @Transactional
    public CatalogDtos.BookCopyDto updateCopyStatus(Long copyId, CatalogDtos.UpdateCopyStatusRequest request, AppUser actor) {
        BookCopy copy = bookCopyRepository.findByIdWithLock(copyId)
                .orElseThrow(() -> new ResourceNotFoundException("Book copy not found."));

        if (bookLoanRepository.existsByBookCopyIdAndStatusIn(copyId, ACTIVE_LOAN_STATUSES)
                && request.status() == CopyStatus.AVAILABLE) {
            throw new BusinessRuleException("Cannot mark copy AVAILABLE while an active loan exists. Process return first.");
        }
        if (copy.getStatus() == CopyStatus.ISSUED && request.status() != CopyStatus.ISSUED) {
            throw new BusinessRuleException("Use the Return module to check in an ISSUED copy.");
        }
        if (copy.getStatus() == CopyStatus.RESERVED && request.status() == CopyStatus.AVAILABLE) {
            throw new BusinessRuleException("This copy is held for a ready reservation.");
        }

        copy.setStatus(request.status());
        if (request.shelfLocation() != null) {
            copy.setShelfLocation(trimToNull(request.shelfLocation()));
        }
        if (request.conditionNotes() != null) {
            copy.setConditionNotes(trimToNull(request.conditionNotes()));
        }
        BookCopy saved = bookCopyRepository.save(copy);
        auditLogService.log(actor, "UPDATE_COPY_STATUS", "BOOK_COPY", saved.getId(),
                "Updated copy " + saved.getCopyCode() + " status to " + saved.getStatus());
        return mapper.toBookCopyDto(saved);
    }

    // --- Categories, Authors, Publishers ---

    @Transactional(readOnly = true)
    public List<CatalogDtos.CategoryDto> getAllCategories() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(c -> new CatalogDtos.CategoryDto(c.getId(), c.getName(), c.getSlug(), c.getDescription(), c.getColorCode(), 0L))
                .toList();
    }

    @Transactional
    public CatalogDtos.CategoryDto createCategory(CatalogDtos.CategoryRequest request, AppUser actor) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Category '" + name + "' already exists.");
        }
        Category category = new Category();
        category.setName(name);
        category.setSlug(CodeGenerator.toSlug(name));
        category.setDescription(trimToNull(request.description()));
        category.setColorCode(request.colorCode() != null && !request.colorCode().isBlank()
                ? request.colorCode().trim() : "#2563EB");
        Category saved = categoryRepository.save(category);
        auditLogService.log(actor, "CREATE_CATEGORY", "CATEGORY", saved.getId(), "Created category " + saved.getName());
        return new CatalogDtos.CategoryDto(saved.getId(), saved.getName(), saved.getSlug(), saved.getDescription(), saved.getColorCode(), 0L);
    }

    @Transactional
    public CatalogDtos.CategoryDto updateCategory(Long id, CatalogDtos.CategoryRequest request, AppUser actor) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
        String name = request.name().trim();
        if (!category.getName().equalsIgnoreCase(name) && categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Category '" + name + "' already exists.");
        }
        category.setName(name);
        category.setSlug(CodeGenerator.toSlug(name));
        category.setDescription(trimToNull(request.description()));
        if (request.colorCode() != null && !request.colorCode().isBlank()) {
            category.setColorCode(request.colorCode().trim());
        }
        Category saved = categoryRepository.save(category);
        auditLogService.log(actor, "UPDATE_CATEGORY", "CATEGORY", saved.getId(), "Updated category " + saved.getName());
        return new CatalogDtos.CategoryDto(saved.getId(), saved.getName(), saved.getSlug(), saved.getDescription(), saved.getColorCode(), 0L);
    }

    @Transactional(readOnly = true)
    public PagedResponse<CatalogDtos.AuthorDto> searchAuthors(String search, Pageable pageable) {
        String normalized = (search == null || search.isBlank()) ? null : search.trim();
        return PagedResponse.from(authorRepository.searchAuthors(normalized, pageable).map(mapper::toAuthorDto));
    }

    @Transactional
    public CatalogDtos.AuthorDto createAuthor(CatalogDtos.AuthorRequest request, AppUser actor) {
        String name = request.name().trim();
        Author author = authorRepository.findByNameIgnoreCase(name).orElseGet(Author::new);
        author.setName(name);
        author.setBiography(trimToNull(request.biography()));
        author.setNationality(trimToNull(request.nationality()));
        Author saved = authorRepository.save(author);
        auditLogService.log(actor, "SAVE_AUTHOR", "AUTHOR", saved.getId(), "Saved author " + saved.getName());
        return mapper.toAuthorDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CatalogDtos.PublisherDto> getAllPublishers() {
        return publisherRepository.findAll(Sort.by("name")).stream()
                .map(mapper::toPublisherDto)
                .toList();
    }

    private List<BookCopy> createCopiesInternal(Book book,
                                                int quantity,
                                                String shelfLocation,
                                                String conditionNotes,
                                                LocalDate acquiredAt) {
        List<BookCopy> copies = new ArrayList<>();
        for (int i = 0; i < quantity; i++) {
            BookCopy copy = new BookCopy();
            copy.setBook(book);
            copy.setCopyCode(generateUniqueCopyCode());
            copy.setBarcode(generateUniqueBarcode());
            copy.setStatus(CopyStatus.AVAILABLE);
            copy.setShelfLocation(trimToNull(shelfLocation));
            copy.setConditionNotes(trimToNull(conditionNotes));
            copy.setAcquiredAt(acquiredAt);
            copies.add(bookCopyRepository.save(copy));
        }
        return copies;
    }

    private Publisher resolvePublisher(Long publisherId, String publisherName) {
        if (publisherId != null) {
            return publisherRepository.findById(publisherId)
                    .orElseThrow(() -> new ResourceNotFoundException("Publisher not found."));
        }
        if (publisherName != null && !publisherName.isBlank()) {
            String trimmed = publisherName.trim();
            return publisherRepository.findByNameIgnoreCase(trimmed)
                    .orElseGet(() -> {
                        Publisher p = new Publisher();
                        p.setName(trimmed);
                        return publisherRepository.save(p);
                    });
        }
        return null;
    }

    private Set<Author> resolveAuthors(List<Long> authorIds, List<String> newAuthorNames) {
        Set<Author> authors = new LinkedHashSet<>();
        if (authorIds != null) {
            for (Long aid : authorIds) {
                Author author = authorRepository.findById(aid)
                        .orElseThrow(() -> new ResourceNotFoundException("Author not found with id: " + aid));
                authors.add(author);
            }
        }
        if (newAuthorNames != null) {
            for (String rawName : newAuthorNames) {
                if (rawName != null && !rawName.isBlank()) {
                    String trimmed = rawName.trim();
                    Author author = authorRepository.findByNameIgnoreCase(trimmed)
                            .orElseGet(() -> {
                                Author created = new Author();
                                created.setName(trimmed);
                                return authorRepository.save(created);
                            });
                    authors.add(author);
                }
            }
        }
        return authors;
    }

    private String generateUniqueCopyCode() {
        String code;
        do {
            code = CodeGenerator.generateCode("CPY");
        } while (bookCopyRepository.existsByCopyCodeIgnoreCase(code));
        return code;
    }

    private String generateUniqueBarcode() {
        String barcode;
        do {
            barcode = CodeGenerator.generateCode("LS");
        } while (bookCopyRepository.existsByBarcodeIgnoreCase(barcode));
        return barcode;
    }

    private String trimToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}
