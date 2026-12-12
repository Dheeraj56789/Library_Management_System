package com.librasphere.repository;

import com.librasphere.entity.Reservation;
import com.librasphere.entity.enums.ReservationStatus;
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

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByBookIdAndMemberIdAndStatusIn(Long bookId, Long memberId, Collection<ReservationStatus> statuses);

    boolean existsByBookIdAndStatusIn(Long bookId, Collection<ReservationStatus> statuses);

    long countByStatusIn(Collection<ReservationStatus> statuses);

    long countByBookIdAndStatus(Long bookId, ReservationStatus status);

    @Query("""
            SELECT COALESCE(MAX(r.queuePosition), 0)
            FROM Reservation r
            WHERE r.book.id = :bookId AND r.status IN :activeStatuses
            """)
    int findMaxQueuePosition(@Param("bookId") Long bookId,
                             @Param("activeStatuses") Collection<ReservationStatus> activeStatuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.book
            JOIN FETCH r.member m
            JOIN FETCH m.user
            WHERE r.book.id = :bookId AND r.status = 'WAITING'
            ORDER BY r.queuePosition ASC, r.reservedAt ASC
            """)
    List<Reservation> findWaitingQueueByBookIdWithLock(@Param("bookId") Long bookId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.book
            JOIN FETCH r.member m
            JOIN FETCH m.user
            LEFT JOIN FETCH r.assignedCopy
            WHERE r.id = :id
            """)
    Optional<Reservation> findByIdWithLock(@Param("id") Long id);

    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.book
            JOIN FETCH r.member m
            JOIN FETCH m.user
            WHERE r.book.id = :bookId AND r.member.id = :memberId AND r.status = 'READY_FOR_PICKUP'
            """)
    Optional<Reservation> findReadyReservationForMemberAndBook(@Param("bookId") Long bookId,
                                                               @Param("memberId") Long memberId);

    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.book
            JOIN FETCH r.member m
            JOIN FETCH m.user
            LEFT JOIN FETCH r.assignedCopy
            WHERE r.status = 'READY_FOR_PICKUP' AND r.expiresAt < :now
            """)
    List<Reservation> findExpiredReadyReservations(@Param("now") LocalDateTime now);

    @Query(value = """
            SELECT r FROM Reservation r
            JOIN FETCH r.book b
            JOIN FETCH r.member m
            JOIN FETCH m.user u
            LEFT JOIN FETCH r.assignedCopy
            WHERE (:memberId IS NULL OR m.id = :memberId)
              AND (:status IS NULL OR r.status = :status)
              AND (:search IS NULL OR LOWER(r.reservationCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.isbn) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromDate IS NULL OR r.reservedAt >= :fromDate)
              AND (:toDate IS NULL OR r.reservedAt <= :toDate)
            """,
            countQuery = """
            SELECT COUNT(r) FROM Reservation r
            JOIN r.book b
            JOIN r.member m
            JOIN m.user u
            WHERE (:memberId IS NULL OR m.id = :memberId)
              AND (:status IS NULL OR r.status = :status)
              AND (:search IS NULL OR LOWER(r.reservationCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.isbn) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:fromDate IS NULL OR r.reservedAt >= :fromDate)
              AND (:toDate IS NULL OR r.reservedAt <= :toDate)
            """)
    Page<Reservation> searchReservations(@Param("memberId") Long memberId,
                                         @Param("status") ReservationStatus status,
                                         @Param("search") String search,
                                         @Param("fromDate") LocalDateTime fromDate,
                                         @Param("toDate") LocalDateTime toDate,
                                         Pageable pageable);

    @Query("""
            SELECT r FROM Reservation r
            WHERE r.book.id = :bookId AND r.status = 'WAITING'
            ORDER BY r.queuePosition ASC, r.reservedAt ASC
            """)
    List<Reservation> findWaitingByBookIdOrdered(@Param("bookId") Long bookId);
}
