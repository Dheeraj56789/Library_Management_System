package com.librasphere.repository;

import com.librasphere.entity.FinePayment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface FinePaymentRepository extends JpaRepository<FinePayment, Long> {

    List<FinePayment> findByFineIdOrderByPaidAtDesc(Long fineId);

    @Query("""
            SELECT COALESCE(SUM(fp.amount), 0)
            FROM FinePayment fp
            WHERE fp.paymentMethod <> 'WAIVER'
              AND (:fromDate IS NULL OR fp.paidAt >= :fromDate)
              AND (:toDate IS NULL OR fp.paidAt <= :toDate)
            """)
    BigDecimal sumCashCollectedBetween(@Param("fromDate") LocalDateTime fromDate,
                                       @Param("toDate") LocalDateTime toDate);

    @Query(value = """
            SELECT fp FROM FinePayment fp
            JOIN FETCH fp.fine f
            JOIN FETCH f.member m
            JOIN FETCH m.user u
            JOIN FETCH fp.receivedByUser r
            WHERE (:fromDate IS NULL OR fp.paidAt >= :fromDate)
              AND (:toDate IS NULL OR fp.paidAt <= :toDate)
            """,
            countQuery = """
            SELECT COUNT(fp) FROM FinePayment fp
            WHERE (:fromDate IS NULL OR fp.paidAt >= :fromDate)
              AND (:toDate IS NULL OR fp.paidAt <= :toDate)
            """)
    Page<FinePayment> findPaymentsBetween(@Param("fromDate") LocalDateTime fromDate,
                                          @Param("toDate") LocalDateTime toDate,
                                          Pageable pageable);
}
