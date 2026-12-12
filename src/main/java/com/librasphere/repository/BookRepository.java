package com.librasphere.repository;

import com.librasphere.entity.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    Optional<Book> findByIsbnIgnoreCase(String isbn);

    boolean existsByIsbnIgnoreCase(String isbn);

    boolean existsByIsbnIgnoreCaseAndIdNot(String isbn, Long id);

    @Query("SELECT b FROM Book b LEFT JOIN FETCH b.publisher LEFT JOIN FETCH b.category LEFT JOIN FETCH b.authors WHERE b.id = :id")
    Optional<Book> findByIdWithDetails(@Param("id") Long id);

    @Query(value = """
            SELECT DISTINCT b FROM Book b
            LEFT JOIN b.publisher p
            LEFT JOIN b.category c
            LEFT JOIN b.authors a
            WHERE (:includeArchived = true OR b.archived = false)
              AND (:search IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.isbn) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR c.id = :categoryId)
              AND (:publicationYear IS NULL OR b.publicationYear = :publicationYear)
              AND (:availableOnly = false OR EXISTS (
                   SELECT bc.id FROM BookCopy bc WHERE bc.book.id = b.id AND bc.status = 'AVAILABLE'
              ))
            """,
            countQuery = """
            SELECT COUNT(DISTINCT b.id) FROM Book b
            LEFT JOIN b.publisher p
            LEFT JOIN b.category c
            LEFT JOIN b.authors a
            WHERE (:includeArchived = true OR b.archived = false)
              AND (:search IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.isbn) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR c.id = :categoryId)
              AND (:publicationYear IS NULL OR b.publicationYear = :publicationYear)
              AND (:availableOnly = false OR EXISTS (
                   SELECT bc.id FROM BookCopy bc WHERE bc.book.id = b.id AND bc.status = 'AVAILABLE'
              ))
            """)
    Page<Book> searchCatalog(@Param("search") String search,
                             @Param("categoryId") Long categoryId,
                             @Param("publicationYear") Integer publicationYear,
                             @Param("availableOnly") boolean availableOnly,
                             @Param("includeArchived") boolean includeArchived,
                             Pageable pageable);

    @Query(value = """
            SELECT b.*, COUNT(l.id) AS borrow_count
            FROM books b
            LEFT JOIN book_copies bc ON bc.book_id = b.id
            LEFT JOIN book_loans l ON l.book_copy_id = bc.id
            WHERE b.archived = 0
            GROUP BY b.id
            ORDER BY borrow_count DESC, b.created_at DESC
            """,
            countQuery = "SELECT COUNT(*) FROM books b WHERE b.archived = 0",
            nativeQuery = true)
    Page<Book> findPopularBooks(Pageable pageable);

    @Query("""
            SELECT b FROM Book b
            LEFT JOIN FETCH b.category
            WHERE b.archived = false AND b.category.id = :categoryId AND b.id <> :excludeBookId
            ORDER BY b.createdAt DESC
            """)
    List<Book> findSimilarByCategory(@Param("categoryId") Long categoryId,
                                     @Param("excludeBookId") Long excludeBookId,
                                     Pageable pageable);

    long countByArchivedFalse();
}
