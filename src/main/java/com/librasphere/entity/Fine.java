package com.librasphere.entity;

import com.librasphere.entity.enums.FineStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "fines")
public class Fine extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fine_code", nullable = false, unique = true, length = 40)
    private String fineCode;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_id", nullable = false, unique = true)
    private BookLoan loan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "overdue_days", nullable = false)
    private Integer overdueDays;

    @Column(name = "daily_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal dailyRate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "paid_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private FineStatus status = FineStatus.UNPAID;

    @Column(nullable = false, length = 255)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "waived_by_user_id")
    private AppUser waivedByUser;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFineCode() { return fineCode; }
    public void setFineCode(String fineCode) { this.fineCode = fineCode; }

    public BookLoan getLoan() { return loan; }
    public void setLoan(BookLoan loan) { this.loan = loan; }

    public Member getMember() { return member; }
    public void setMember(Member member) { this.member = member; }

    public Integer getOverdueDays() { return overdueDays; }
    public void setOverdueDays(Integer overdueDays) { this.overdueDays = overdueDays; }

    public BigDecimal getDailyRate() { return dailyRate; }
    public void setDailyRate(BigDecimal dailyRate) { this.dailyRate = dailyRate; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public FineStatus getStatus() { return status; }
    public void setStatus(FineStatus status) { this.status = status; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public AppUser getWaivedByUser() { return waivedByUser; }
    public void setWaivedByUser(AppUser waivedByUser) { this.waivedByUser = waivedByUser; }

    @Transient
    public BigDecimal getRemainingBalance() {
        if (status == FineStatus.WAIVED || status == FineStatus.PAID) {
            return BigDecimal.ZERO;
        }
        return amount.subtract(paidAmount).max(BigDecimal.ZERO);
    }
}
