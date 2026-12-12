package com.librasphere.service;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.entity.*;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.DuplicateResourceException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock private BookRepository bookRepository;
    @Mock private BookCopyRepository bookCopyRepository;
    @Mock private AuthorRepository authorRepository;
    @Mock private PublisherRepository publisherRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private BookLoanRepository bookLoanRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private EntityMapper mapper;

    private CatalogService catalogService;
    private AppUser staff;

    @BeforeEach
    void setUp() {
        catalogService = new CatalogService(bookRepository, bookCopyRepository, authorRepository,
                publisherRepository, categoryRepository, bookLoanRepository, reservationRepository,
                auditLogService, mapper);
        staff = new AppUser();
        staff.setId(1L);
        staff.setUsername("admin");
    }

    @Test
    void createBookRejectsDuplicateIsbn() {
        when(bookRepository.existsByIsbnIgnoreCase("9780134685991")).thenReturn(true);
        var req = new CatalogDtos.BookRequest("Effective Java", "978-0-13-468599-1", null, null,
                1L, 2018, "English", null, null, 412, null, List.of(1L), null, 2, "A-101");

        assertThrows(DuplicateResourceException.class, () -> catalogService.createBook(req, staff));
    }

    @Test
    void createBookGeneratesRequestedPhysicalCopies() {
        Category cat = new Category();
        cat.setId(1L);
        cat.setName("Computer Science");
        Author author = new Author();
        author.setId(5L);
        author.setName("Joshua Bloch");

        when(bookRepository.existsByIsbnIgnoreCase("9780134685991")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(cat));
        when(authorRepository.findById(5L)).thenReturn(Optional.of(author));
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setId(100L);
            return b;
        });
        when(bookCopyRepository.existsByCopyCodeIgnoreCase(any())).thenReturn(false);
        when(bookCopyRepository.existsByBarcodeIgnoreCase(any())).thenReturn(false);
        when(bookCopyRepository.save(any(BookCopy.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toBookResponse(any(Book.class))).thenReturn(null);

        var req = new CatalogDtos.BookRequest("Effective Java", "978-0-13-468599-1", null, null,
                1L, 2018, "English", null, null, 412, null, List.of(5L), null, 3, "A-101");

        catalogService.createBook(req, staff);
        verify(bookCopyRepository, times(3)).save(any(BookCopy.class));
    }

    @Test
    void deleteOrArchiveBookBlockedWhenActiveLoansExist() {
        Book book = new Book();
        book.setId(10L);
        book.setTitle("Clean Code");
        when(bookRepository.findById(10L)).thenReturn(Optional.of(book));
        when(bookLoanRepository.existsByBookCopyBookIdAndStatusIn(eq(10L), any())).thenReturn(true);

        assertThrows(BusinessRuleException.class, () -> catalogService.deleteOrArchiveBook(10L, false, staff));
        verify(bookRepository, never()).delete(any());
    }

    @Test
    void updateCopyStatusPreventsMarkingIssuedCopyAvailableDirectly() {
        BookCopy copy = new BookCopy();
        copy.setId(7L);
        copy.setStatus(CopyStatus.ISSUED);
        when(bookCopyRepository.findByIdWithLock(7L)).thenReturn(Optional.of(copy));
        when(bookLoanRepository.existsByBookCopyIdAndStatusIn(eq(7L), any())).thenReturn(true);

        assertThrows(BusinessRuleException.class, () ->
                catalogService.updateCopyStatus(7L, new CatalogDtos.UpdateCopyStatusRequest(CopyStatus.AVAILABLE, null, null), staff));
    }
}
