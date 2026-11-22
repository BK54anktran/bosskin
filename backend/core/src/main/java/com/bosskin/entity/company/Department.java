package com.bosskin.entity.company;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "departments")
@SQLDelete(sql = "UPDATE departments SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Department extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** Người quản lý phòng ban (id người, nhân viên của công ty); thông tin người do module cung cấp. */
    @Column(name = "manager_id")
    private Long managerId;

    // Tree structure — unlimited depth
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Department parent;

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @Builder.Default
    private List<Department> children = new ArrayList<>();

    @Column(name = "level", nullable = false)
    @Builder.Default
    private int level = 0;

    /** Phòng ban mặc định "Chưa phân phòng ban" (V46) — nhân viên tạo không chọn phòng ban thì gán vào đây. */
    @Column(name = "is_unassigned", nullable = false)
    @Builder.Default
    private boolean unassigned = false;

    @Column(name = "deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @OneToMany(mappedBy = "department", cascade = CascadeType.ALL)
    private List<Position> positions;
}
