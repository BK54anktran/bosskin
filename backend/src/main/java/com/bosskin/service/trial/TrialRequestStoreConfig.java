package com.bosskin.service.trial;

import com.bosskin.repository.TrialRequestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chọn nơi lưu yêu cầu dùng thử: MẶC ĐỊNH MySQL của BossKin. Supabase chỉ dùng khi đặt rõ {@code TRIAL_REQUEST_STORE=supabase}
 * và có đủ URL + khoá bí mật (từ 03/11/2026 hai biến SUPABASE_* còn trên máy chủ không còn tự bật Supabase).
 */
@Slf4j
@Configuration
public class TrialRequestStoreConfig {
    @Bean
    TrialRequestStore trialRequestStore(@Value("${app.trial-request.store:jpa}") String store,
                                        @Value("${app.supabase.url:}") String url,
                                        @Value("${app.supabase.secret-key:}") String key,
                                        TrialRequestRepository repository, ObjectMapper json) {
        if ("supabase".equalsIgnoreCase(store.trim()) && !url.isBlank() && !key.isBlank()) {
            log.info("Yêu cầu dùng thử: đọc/ghi Supabase {}", url);
            return new SupabaseTrialRequestStore(url, key, json);
        }
        return new JpaTrialRequestStore(repository);
    }
}
