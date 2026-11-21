package com.bosskin.service.trial;

import com.bosskin.util.AppJson;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Nơi lưu yêu cầu dùng thử: mặc định MySQL; Supabase chỉ khi đặt rõ store=supabase kèm đủ URL + khoá. */
class TrialRequestStoreConfigTest {

    private final TrialRequestStoreConfig config = new TrialRequestStoreConfig();
    private final ObjectMapper json = AppJson.MAPPER;

    private TrialRequestStore pick(String store, String url, String key) {
        return config.trialRequestStore(store, url, key, null, json);
    }

    @Test
    @DisplayName("Mặc định (jpa) dùng MySQL dù còn biến SUPABASE_URL + SUPABASE_SECRET_KEY")
    void defaultIsMysqlEvenWithSupabaseVars() {
        assertThat(pick("jpa", "https://x.supabase.co", "sb_secret_x")).isInstanceOf(JpaTrialRequestStore.class);
        assertThat(pick("", "https://x.supabase.co", "sb_secret_x")).isInstanceOf(JpaTrialRequestStore.class);
    }

    @Test
    @DisplayName("store=supabase + đủ URL và khoá mới dùng Supabase; thiếu một trong hai thì về MySQL")
    void supabaseOnlyWhenExplicit() {
        assertThat(pick("supabase", "https://x.supabase.co", "sb_secret_x")).isInstanceOf(SupabaseTrialRequestStore.class);
        assertThat(pick("SUPABASE", "https://x.supabase.co", "sb_secret_x")).isInstanceOf(SupabaseTrialRequestStore.class);
        assertThat(pick("supabase", "", "sb_secret_x")).isInstanceOf(JpaTrialRequestStore.class);
        assertThat(pick("supabase", "https://x.supabase.co", "")).isInstanceOf(JpaTrialRequestStore.class);
    }
}
