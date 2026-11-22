package com.bosskin.entity.kpi;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Một phiên bản nội dung của bộ KPI (JSON {@code KpiDTO.Spec}); bản ghi KPI nhớ phiên bản đã dùng. */
@Entity
@Table(name = "kpi_set_versions")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class KpiSetVersion {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "set_id", nullable = false)
    private Long setId;

    @Column(nullable = false)
    private int version;

    @Column(name = "spec_json", nullable = false, columnDefinition = "mediumtext")
    private String specJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
