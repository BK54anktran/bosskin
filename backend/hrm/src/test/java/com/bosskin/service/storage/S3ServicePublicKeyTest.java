package com.bosskin.service.storage;

import com.bosskin.config.S3Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Chỉ ghi được đối tượng "công khai" vào đúng thư mục được bucket mở đọc công khai (không làm lộ file khác trên S3). */
class S3ServicePublicKeyTest {

    S3Client client = Mockito.mock(S3Client.class);
    S3Properties props = Mockito.mock(S3Properties.class);
    S3Service s3 = new S3Service(client, props);

    @Test
    @DisplayName("Khoá hợp lệ trong map-tiles/ được ghi; thư mục công khai chỉ có map-tiles/")
    void allowsMapTiles() {
        assertThat(S3Service.PUBLIC_PREFIXES).containsExactly("map-tiles/");
        s3.putPublicObject("map-tiles/16/52194/30797.png", new byte[]{1}, "image/png", "public, max-age=1");
        verify(client, times(1)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    @DisplayName("Khoá ngoài thư mục công khai, thư mục riêng tư, đường dẫn thoát (..), //, / đầu, ký tự lạ, rỗng → từ chối, không ghi gì")
    void rejectsEverythingElse() {
        for (String key : new String[]{
            "company-1/avatars/a.png", "company-1/documents/cv.pdf", "documents/a.pdf", "excel-history/x.xlsx",
            "map-tiles/../company-1/documents/cv.pdf", "map-tiles/..%2Fx", "map-tiles//x.png", "/map-tiles/1.png",
            "map-tiles/a b.png", "map-tiles/a?x=1", "map-tiles", "avatars/map-tiles/1.png", "", null}) {
            assertThatThrownBy(() -> s3.putPublicObject(key, new byte[]{1}, "image/png", "x"))
                .as("khoá bị từ chối: %s", key).isInstanceOf(IllegalArgumentException.class);
        }
        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }
}
