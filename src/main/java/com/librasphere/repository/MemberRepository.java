package com.librasphere.repository;

import com.librasphere.entity.Member;
import com.librasphere.entity.enums.MembershipStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByUserId(Long userId);

    Optional<Member> findByMemberCodeIgnoreCase(String memberCode);

    boolean existsByMemberCodeIgnoreCase(String memberCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Member m JOIN FETCH m.user WHERE m.id = :id")
    Optional<Member> findByIdWithLock(@Param("id") Long id);

    @Query("""
            SELECT m FROM Member m
            JOIN FETCH m.user u
            WHERE (:search IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:status IS NULL OR m.membershipStatus = :status)
            """)
    Page<Member> searchMembers(@Param("search") String search,
                               @Param("status") MembershipStatus status,
                               Pageable pageable);

    long countByMembershipStatus(MembershipStatus status);

    @Query("SELECT m FROM Member m JOIN FETCH m.user WHERE m.membershipStatus = 'ACTIVE' AND m.membershipExpiryDate BETWEEN :today AND :cutoff")
    List<Member> findMembersWithExpiringMembership(@Param("today") LocalDate today, @Param("cutoff") LocalDate cutoff);

    @Query("SELECT m FROM Member m JOIN FETCH m.user WHERE m.membershipStatus = 'ACTIVE' AND m.membershipExpiryDate < :today")
    List<Member> findExpiredActiveMembers(@Param("today") LocalDate today);
}
