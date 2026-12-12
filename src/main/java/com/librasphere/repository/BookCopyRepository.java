package com.librasphere.repository;

import com.librasphere.entity.BookCopy;
import com.librasphere.entity.enums.CopyStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

    List<BookCopy> findByBookIdOrderByIdAsc(Long bookId);

    Optional<BookCopy> findByCopyCodeIgnoreCase(String copyCode);

    Optional<BookCopy> findByBarcodeIgnoreCase(String barcode);

    boolean existsByCopyCodeIgnoreCase(String copyCode);

    boolean existsByBarcodeIgnoreCase(String barcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bc FROM BookCopy bc JOIN FETCH bc.book WHERE bc.id = :id")
    Optional<BookCopy> findByIdWithLock(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bc FROM BookCopy bc JOIN FETCH bc.book WHERE LOWER(bc.barcode) = LOWER(:code) OR LOWER(bc.copyCode) = LOWER(:code)")
    Optional<BookCopy> findByBarcodeOrCopyCodeWithLock(@Param("code") String code);

    long countByBookId(Long bookId);

    long countByBookIdAndStatus(Long bookId, CopyStatus status);

    long countByStatus(CopyStatus status);

    @Query("""
            SELECT bc FROM BookCopy bc
            JOIN FETCH bc.book b
            WHERE (:search IS NULL OR LOWER(bc.barcode) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(bc.copyCode) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(b.isbn) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:status IS NULL OR bc.status = :status)
              AND (:bookId IS NULL OR b.id = :bookId)
            """)
    Page<BookCopy> searchCopies(@Param("search") String search,
                                @Param("status") CopyStatus status,
                                @Param("bookId") Long bookId,
                                Pageable pageable);
}
