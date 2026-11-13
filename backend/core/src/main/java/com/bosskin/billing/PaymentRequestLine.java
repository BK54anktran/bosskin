package com.bosskin.billing;

import jakarta.persistence.*;
import lombok.*;

/** Một dòng của đề nghị thanh toán: số người × đơn giá × số tháng (tên + giá là bản chép lúc lập phiếu). */
@Entity
@Table(name = "payment_request_lines")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PaymentRequestLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private PaymentRequest request;

    @Column(name = "line_no", nullable = false)
    private int lineNo;

    @Column(name = "item_code", length = 30)
    private String itemCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "seats", nullable = false)
    @Builder.Default
    private int seats = 1;

    @Column(name = "unit_price", nullable = false)
    @Builder.Default
    private long unitPrice = 0;

    @Column(name = "months", nullable = false)
    @Builder.Default
    private int months = 1;

    @Column(name = "amount", nullable = false)
    @Builder.Default
    private long amount = 0;
}
