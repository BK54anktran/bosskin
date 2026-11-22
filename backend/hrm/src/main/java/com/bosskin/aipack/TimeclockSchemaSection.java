package com.bosskin.aipack;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.service.excel.ExcelModulePermissions;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import com.bosskin.service.timeclock.TimeclockMappingParser;
import com.bosskin.service.timeclock.TimeclockPullService;

/**
 * Mô tả cấu hình JSON của máy chấm công tuỳ chỉnh (JSON Schema + quy tắc + ví dụ máy đẩy lên / gọi vào máy / sửa một phần) để AI tạo và sửa được
 * máy CUSTOM. Đi kèm tự động khi chọn phần Máy chấm công ({@link AiPackRegistry#sections}); chỉ cho người quản lý máy (cấu hình có header / địa chỉ gọi).
 * Nội dung ở {@code resources/aipack/timeclock_vi|en.md}; giới hạn trong đó phải khớp {@code TimeclockMappingParser} / {@code TimeclockPullService}
 * (test {@code TimeclockAiPackTest} đối chiếu khoá của schema với DTO).
 */
@Component
class TimeclockSchemaSection implements AiPackSection {

    @Override public String key() { return "timeclock_schema"; }
    @Override public int order() { return 96; }

    @Override
    public boolean available(User user) {
        return ExcelModulePermissions.canImport(user, "timeclock_device") && user.hasPermission("TIMECLOCK_MANAGE")
            && !user.isFeatureDisabled(CompanyFeatures.TIMECLOCK);
    }

    @Override
    public String title(Locale locale) { return AppText.msgIn(locale, "aipack.timeclock.short"); }

    @Override
    public void write(Ctx ctx) {
        String file = "en".equalsIgnoreCase(ctx.locale().getLanguage()) ? "aipack/timeclock_en.md" : "aipack/timeclock_vi.md";
        try (InputStream in = TimeclockSchemaSection.class.getClassLoader().getResourceAsStream(file)) {
            if (in == null) throw new IllegalStateException(file);
            ctx.md().append(new String(in.readAllBytes(), StandardCharsets.UTF_8)).append("\n");
        } catch (IOException e) {
            throw new IllegalStateException(file, e);
        }
    }
}
