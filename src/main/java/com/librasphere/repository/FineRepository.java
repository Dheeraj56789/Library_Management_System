package com.librasphere.repository;

import com.librasphere.entity.Fine;
import com.librasphere.entity.enums.FineStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;

public interface FineRepository extends JpaRepository<Fine, Long> {

    Optional<Fine> findByLoanId(Long loanId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT f FROM Fine f
            JOIN FETCH f.member m
            JOIN FETCH m.user
            JOIN FETCH f.loan l
            WHERE f.id = :id
            """)
    Optional<Fine> findByIdWithLock(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(f.amount - f.paidAmount), 0)
            FROM Fine f
            WHERE f.member.id = :memberId AND f.status IN ('UNPAID', 'PARTIALLY_PAID')
            """)
    BigDecimal sumOutstandingByMemberId(@Param("memberId") Long memberId);

    @Query("""
            SELECT COALESCE(SUM(f.amount - f.paidAmount), 0)
            FROM Fine f
            WHERE f.status IN ('UNPAID', 'PARTIALLY_PAID')
            """)
    BigDecimal sumTotalOutstandingFines();

    @Query("""
            SELECT COALESCE(SUM(f.paidAmount), 0)
            FROM Fine f
            WHERE f.createdAt >= :fromDate AND f.createdAt <= :toDate
            """)
    BigDecimal sumCollectedBetween(@Param("fromDate") LocalDateTime fromDate,
                                   @Param("toDate") LocalDateTime toDate);

    long countByStatusIn(Collection<FineStatus> statuses);

    @Query(value = """
            SELECT f FROM Fine f
            JOIN FETCH f.member m
            JOIN FETCH m.user u
            JOIN FETCH f.loan l
            JOIN FETCH l.bookCopy bc
            JOIN FETCH bc.book b
            WHERE (:memberId IS NULL OR m.id = :memberId)
              AND (:status IS NULL OR f.status = :status)
              AND (:search IS NULL OR LOWER(f.fineCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.loanCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromDate IS NULL OR f.createdAt >= :fromDate)
              AND (:toDate IS NULL OR f.createdAt <= :toDate)
            """,
            countQuery = """
            SELECT COUNT(f) FROM Fine f
            JOIN f.member m
            JOIN m.user u
            JOIN f.loan l
            JOIN l.bookCopy bc
            JOIN bc.book b
            WHERE (:memberId IS NULL OR m.id = :memberId)
              AND (:status IS NULL OR f.status = :status)
              AND (:search IS NULL OR LOWER(f.fineCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.loanCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromDate IS NULL OR f.createdAt >= :fromDate)
              AND (:toDate IS NULL OR f.createdAt <= :toDate)
            """)
    Page<Fine> searchFines(@Param("memberId") Long memberId,
                           @Param("status") FineStatus status,
                           @Param("search") String search,
                           @Param("fromDate") LocalDateTime fromDate,
                           @Param("toDate") LocalDateTime toDate,
                           Pageable pageable);
}
