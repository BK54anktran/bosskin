package com.bosskin.dto;

import lombok.Builder;
import lombok.Getter;
import org.springframework.data.domain.Page;

import java.util.List;

/** Trang dữ liệu trả về client (cùng dạng JSON với PageResponse của nhân sự để màn hình dùng chung cách đọc). */
@Getter
@Builder
public class WhPage<T> {
    private List<T> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean last;

    public static <T> WhPage<T> of(Page<T> page) {
        return WhPage.<T>builder().content(page.getContent()).page(page.getNumber()).size(page.getSize())
            .totalElements(page.getTotalElements()).totalPages(page.getTotalPages()).last(page.isLast()).build();
    }

    public static <T> WhPage<T> of(List<T> content, int page, int size, long total) {
        int pages = size <= 0 ? 0 : (int) ((total + size - 1) / size);
        return WhPage.<T>builder().content(content).page(page).size(size).totalElements(total)
            .totalPages(pages).last(page + 1 >= pages).build();
    }
}
