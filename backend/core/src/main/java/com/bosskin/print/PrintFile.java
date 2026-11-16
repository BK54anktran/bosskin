package com.bosskin.print;

/** Tệp dựng sẵn để trả về (nội dung + tên tệp gợi ý); xem {@link PrintResponse#pdf(PrintFile)}. */
public record PrintFile(byte[] bytes, String filename) {}
