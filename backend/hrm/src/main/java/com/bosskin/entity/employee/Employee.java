package com.bosskin.entity.employee;
import com.bosskin.entity.BaseEntity;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.company.Position;
import com.bosskin.entity.payroll.SalaryGrade;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;

@Entity
@Table(
    name = "employees",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_employee_company_code_deleted", columnNames = {"company_id", "employee_code", "deleted"}),
        @UniqueConstraint(name = "uq_employee_company_email_deleted", columnNames = {"company_id", "email", "deleted"})
    }
)
@SQLDelete(sql = "UPDATE employees SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Employee extends BaseEntity {

    public enum Status { ACTIVE, INACTIVE, ON_LEAVE }
    public enum Gender { MALE, FEMALE, OTHER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "employee_code", nullable = false, unique = true, length = 20)
    private String employeeCode;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "phone", length = 15)
    private String phone;

    @Column(name = "personal_email", length = 100)
    private String personalEmail;

    @Column(name = "avatar", length = 255)
    private String avatar;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false)
    private Gender gender;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "join_date", nullable = false)
    private LocalDate joinDate;

    @Column(name = "leave_date")
    private LocalDate leaveDate;

    @Column(name = "contract_salary", precision = 15, scale = 2)
    private java.math.BigDecimal contractSalary;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private Status status = Status.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "position_id")
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "salary_grade_id")
    private SalaryGrade salaryGrade;

    /** Bước K — quản lý trực tiếp (bản hiện hành, đồng bộ từ lịch sử công tác). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private Employee manager;

    @Column(name = "address", columnDefinition = "TEXT")
    private String address;

    @Column(name = "identity_card", length = 20)
    private String identityCard;

    /** Thiết bị được phép tự chấm công khi công ty bật gắn thiết bị (V6). */
    @Column(name = "bound_device_id")
    private String boundDeviceId;

    @Column(name = "bound_device_at")
    private java.time.LocalDateTime boundDeviceAt;

    /** Mã (PIN) của nhân viên trên máy chấm công (V59); duy nhất trong công ty, dùng chung cho mọi máy. */
    @Column(name = "timeclock_code", length = 32)
    private String timeclockCode;

    /** Danh sách IP / dải IP được phép riêng của nhân viên (V93); NULL = theo phòng ban rồi công ty. */
    @Column(name = "allowed_ips", columnDefinition = "TEXT")
    private String allowedIps;

    @Column(name = "bank_account", length = 30)
    private String bankAccount;

    @Column(name = "bank_name", length = 100)
    private String bankName;

    /** Bước M — mã số thuế cá nhân. */
    @Column(name = "tax_code", length = 20)
    private String taxCode;

    /** Bước M — số sổ BHXH. */
    @Column(name = "social_insurance_no", length = 20)
    private String socialInsuranceNo;

    /** Bước M — nơi đăng ký khám chữa bệnh ban đầu. */
    @Column(name = "health_insurance_place", length = 255)
    private String healthInsurancePlace;

    /** Bước M — ngày tham gia bảo hiểm tại công ty. */
    @Column(name = "insurance_join_date")
    private LocalDate insuranceJoinDate;

    @Column(name = "deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;
}
