package com.bosskin.dto.storage;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

/** Link ký tạm để xem / tải một tệp trong kho riêng; {@code url} bắt đầu bằng "/" là đường dẫn trên chính backend. */
@Getter
@AllArgsConstructor
public class StorageLinkDTO {
    private String url;
    private Instant expiresAt;
    private String fileName;
}
