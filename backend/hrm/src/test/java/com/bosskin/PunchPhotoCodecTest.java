package com.bosskin;

import com.bosskin.core.PunchPhotoCodec;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** Kiểm ảnh chấm công (hàm thuần, không cần Docker). */
class PunchPhotoCodecTest {

    private static byte[] jpeg(int size) {
        byte[] b = new byte[size];
        b[0] = (byte) 0xFF; b[1] = (byte) 0xD8; b[2] = (byte) 0xFF; b[3] = (byte) 0xE0;
        return b;
    }

    private static String b64(byte[] b) { return Base64.getEncoder().encodeToString(b); }

    @Test
    void acceptsJpegWithOrWithoutDataUrlPrefix() {
        byte[] j = jpeg(1000);
        assertArrayEquals(j, PunchPhotoCodec.decode(b64(j)));
        assertArrayEquals(j, PunchPhotoCodec.decode("data:image/jpeg;base64," + b64(j)));
    }

    @Test
    void rejectsBadInput() {
        assertNull(PunchPhotoCodec.decode(null));
        assertNull(PunchPhotoCodec.decode("  "));
        assertNull(PunchPhotoCodec.decode("khong-phai-base64!!!"));
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3, 4};
        assertNull(PunchPhotoCodec.decode(b64(png)), "PNG không được nhận");
        assertNull(PunchPhotoCodec.decode(b64(jpeg(PunchPhotoCodec.MAX_BYTES + 1))), "quá lớn");
        assertNotNull(PunchPhotoCodec.decode(b64(jpeg(PunchPhotoCodec.MAX_BYTES))), "đúng ngưỡng vẫn nhận");
        assertNull(PunchPhotoCodec.decode(b64(new byte[]{(byte) 0xFF, (byte) 0xD8})), "quá ngắn");
    }
}
