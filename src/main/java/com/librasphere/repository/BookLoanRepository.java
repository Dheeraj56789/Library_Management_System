package com.librasphere.repository;

import com.librasphere.entity.BookLoan;
import com.librasphere.entity.enums.LoanStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookLoanRepository extends JpaRepository<BookLoan, Long> {

    Optional<BookLoan> findByLoanCodeIgnoreCase(String loanCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT l FROM BookLoan l
            JOIN FETCH l.member m
            JOIN FETCH m.user
            JOIN FETCH l.bookCopy bc
            JOIN FETCH bc.book
            WHERE l.id = :id
            """)
    Optional<BookLoan> findByIdWithLock(@Param("id") Long id);

    @Query("""
            SELECT l FROM BookLoan l
            JOIN FETCH l.member m
            JOIN FETCH m.user
            JOIN FETCH l.bookCopy bc
            JOIN FETCH bc.book
            WHERE l.status IN :activeStatuses
              AND (LOWER(l.loanCode) = LOWER(:query)
                   OR LOWER(bc.barcode) = LOWER(:query)
                   OR LOWER(bc.copyCode) = LOWER(:query))
            """)
    Optional<BookLoan> findActiveByLoanCodeOrCopyIdentifier(@Param("query") String query,
                                                            @Param("activeStatuses") Collection<LoanStatus> activeStatuses);

    boolean existsByBookCopyIdAndStatusIn(Long bookCopyId, Collection<LoanStatus> statuses);

    boolean existsByBookCopyBookIdAndStatusIn(Long bookId, Collection<LoanStatus> statuses);

    long countByMemberIdAndStatusIn(Long memberId, Collection<LoanStatus> statuses);

    long countByStatus(LoanStatus status);

    long countByStatusIn(Collection<LoanStatus> statuses);

    @Query("SELECT COUNT(l) FROM BookLoan l WHERE l.status IN ('ACTIVE', 'OVERDUE') AND l.dueDate < :now")
    long countOverdueLoans(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(l) FROM BookLoan l WHERE l.issueDate BETWEEN :from AND :to")
    long countIssuedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(l) FROM BookLoan l WHERE l.returnDate BETWEEN :from AND :to")
    long countReturnedBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query(value = """
            SELECT l FROM BookLoan l
            JOIN FETCH l.member m
            JOIN FETCH m.user u
            JOIN FETCH l.bookCopy bc
            JOIN FETCH bc.book b
            WHERE (:memberId IS NULL OR m.id = :memberId)
              AND (:status IS NULL OR l.status = :status)
              AND (:search IS NULL OR LOWER(l.loanCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(bc.barcode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(bc.copyCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromDate IS NULL OR l.issueDate >= :fromDate)
              AND (:toDate IS NULL OR l.issueDate <= :toDate)
            """,
            countQuery = """
            SELECT COUNT(l) FROM BookLoan l
            JOIN l.member m
            JOIN m.user u
            JOIN l.bookCopy bc
            JOIN bc.book b
            WHERE (:memberId IS NULL OR m.id = :memberId)
              AND (:status IS NULL OR l.status = :status)
              AND (:search IS NULL OR LOWER(l.loanCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(bc.barcode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(bc.copyCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromDate IS NULL OR l.issueDate >= :fromDate)
              AND (:toDate IS NULL OR l.issueDate <= :toDate)
            """)
    Page<BookLoan> searchLoans(@Param("memberId") Long memberId,
                               @Param("status") LoanStatus status,
                               @Param("search") String search,
                               @Param("fromDate") LocalDateTime fromDate,
                               @Param("toDate") LocalDateTime toDate,
                               Pageable pageable);

    @Query("""
            SELECT l FROM BookLoan l
            JOIN FETCH l.member m
            JOIN FETCH m.user
            JOIN FETCH l.bookCopy bc
            JOIN FETCH bc.book
            WHERE l.status = 'ACTIVE' AND l.dueDate < :now
            """)
    List<BookLoan> findLoansToMarkOverdue(@Param("now") LocalDateTime now);

    @Query("""
            SELECT l FROM BookLoan l
            JOIN FETCH l.member m
            JOIN FETCH m.user
            JOIN FETCH l.bookCopy bc
            JOIN FETCH bc.book
            WHERE l.status = 'ACTIVE' AND l.dueDate BETWEEN :now AND :cutoff
            """)
    List<BookLoan> findLoansDueSoon(@Param("now") LocalDateTime now, @Param("cutoff") LocalDateTime cutoff);

    @Query(value = """
            SELECT DATE_FORMAT(l.issue_date, '%Y-%m') AS month_key,
                   COUNT(*) AS issued_count
            FROM book_loans l
            WHERE l.issue_date >= :fromDate
            GROUP BY DATE_FORMAT(l.issue_date, '%Y-%m')
            ORDER BY month_key ASC
            """, nativeQuery = true)
    List<Object[]> countMonthlyIssuedSince(@Param("fromDate") LocalDateTime fromDate);

    @Query(value = """
            SELECT DATE_FORMAT(l.return_date, '%Y-%m') AS month_key,
                   COUNT(*) AS returned_count
            FROM book_loans l
            WHERE l.return_date IS NOT NULL AND l.return_date >= :fromDate
            GROUP BY DATE_FORMAT(l.return_date, '%Y-%m')
            ORDER BY month_key ASC
            """, nativeQuery = true)
    List<Object[]> countMonthlyReturnedSince(@Param("fromDate") LocalDateTime fromDate);

    @Query(value = """
            SELECT b.id, b.title, b.isbn, c.name AS category_name, COUNT(l.id) AS borrow_count
            FROM book_loans l
            JOIN book_copies bc ON bc.id = l.book_copy_id
            JOIN books b ON b.id = bc.book_id
            JOIN categories c ON c.id = b.category_id
            WHERE (:fromDate IS NULL OR l.issue_date >= :fromDate)
              AND (:toDate IS NULL OR l.issue_date <= :toDate)
            GROUP BY b.id, b.title, b.isbn, c.name
            ORDER BY borrow_count DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findMostBorrowedBooks(@Param("fromDate") LocalDateTime fromDate,
                                         @Param("toDate") LocalDateTime toDate,
                                         @Param("limit") int limit);

    @Query(value = """
            SELECT c.id, c.name, c.color_code, COUNT(l.id) AS borrow_count
            FROM categories c
            LEFT JOIN books b ON b.category_id = c.id
            LEFT JOIN book_copies bc ON bc.book_id = b.id
            LEFT JOIN book_loans l ON l.book_copy_id = bc.id
                 AND (:fromDate IS NULL OR l.issue_date >= :fromDate)
                 AND (:toDate IS NULL OR l.issue_date <= :toDate)
            GROUP BY c.id, c.name, c.color_code
            ORDER BY borrow_count DESC, c.name ASC
            """, nativeQuery = true)
    List<Object[]> findPopularCategories(@Param("fromDate") LocalDateTime fromDate,
                                         @Param("toDate") LocalDateTime toDate);

    @Query(value = """
            SELECT m.id, m.member_code, u.full_name, u.email, COUNT(l.id) AS loan_count
            FROM members m
            JOIN app_users u ON u.id = m.user_id
            LEFT JOIN book_loans l ON l.member_id = m.id
                 AND (:fromDate IS NULL OR l.issue_date >= :fromDate)
                 AND (:toDate IS NULL OR l.issue_date <= :toDate)
            GROUP BY m.id, m.member_code, u.full_name, u.email
            ORDER BY loan_count DESC, u.full_name ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findMostActiveMembers(@Param("fromDate") LocalDateTime fromDate,
                                         @Param("toDate") LocalDateTime toDate,
                                         @Param("limit") int limit);
}
