package com.bosskin.print;

import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

/** Tài nguyên dùng chung cho phiếu in (logo BossKin ở {@code /print/logo.png}, nhúng thẳng vào HTML để tệp in đứng một mình). */
public final class PrintAssets {
    private PrintAssets() {}

    private static volatile String logo;

    /** {@code data:image/png;base64,…}; chuỗi rỗng nếu thiếu tệp (phiếu vẫn in, chỉ không có logo). */
    public static String logoDataUri() {
        String data = logo;
        if (data == null) {
            try (InputStream in = PrintAssets.class.getResourceAsStream("/print/logo.png")) {
                data = in == null ? "" : "data:image/png;base64," + Base64.getEncoder().encodeToString(in.readAllBytes());
            } catch (IOException ex) {
                data = "";
            }
            logo = data;
        }
        return data;
    }
}
