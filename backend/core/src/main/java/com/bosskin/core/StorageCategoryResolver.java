package com.bosskin.core;

import java.util.Collection;
import java.util.Map;

/**
 * Điểm mở rộng: module biết tệp nào thuộc nghiệp vụ nào (bảng của module trỏ tới khoá tệp) thì cài bean này để quét đối chiếu
 * ({@code StorageScanService}) gán đúng loại cho tệp có từ trước khi có sổ tệp. Tệp không ai nhận giữ loại {@code OTHER}.
 */
public interface StorageCategoryResolver {
    /** @return khoá tệp → mã loại, chỉ gồm các khoá mà module này nhận ra. */
    Map<String, String> categorize(Collection<String> keys);
}
