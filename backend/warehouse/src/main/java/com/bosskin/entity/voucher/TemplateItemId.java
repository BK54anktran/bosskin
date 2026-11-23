package com.bosskin.entity.voucher;

import lombok.*;

import java.io.Serializable;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
public class TemplateItemId implements Serializable {
    private Long templateId;
    private Long itemId;
}
