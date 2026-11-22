package com.bosskin.service.ops;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Đọc đuôi file log của máy chủ (prod ghi ra {@code logging.file.name}) cho system admin tra lỗi.
 * Chỉ đọc đúng file cấu hình, không nhận đường dẫn từ người gọi.
 */
@Service
public class LogTailService {

    /** Một bản ghi log bắt đầu bằng dấu thời gian ISO; các dòng sau (stack trace) thuộc bản ghi đó. */
    private static final Pattern ENTRY_START = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}.*");
    static final long MAX_SCAN_BYTES = 8L * 1024 * 1024;
    static final int MAX_CHARS = 300_000;

    private final String logFile;

    public LogTailService(@Value("${logging.file.name:}") String logFile) {
        this.logFile = logFile;
    }

    public boolean available() {
        return logFile != null && !logFile.isBlank() && Files.isRegularFile(Path.of(logFile));
    }

    /** Các bản ghi cuối (mới nhất ở cuối), lọc theo {@code query} (không phân biệt hoa thường) nếu có. */
    public List<String> tail(String query, int entries) throws IOException {
        if (!available()) return List.of();
        Path p = Path.of(logFile);
        long size = Files.size(p);
        long start = Math.max(0, size - MAX_SCAN_BYTES);
        byte[] buf;
        try (RandomAccessFile f = new RandomAccessFile(p.toFile(), "r")) {
            f.seek(start);
            buf = new byte[(int) (size - start)];
            f.readFully(buf);
        }
        String text = new String(buf, StandardCharsets.UTF_8);
        if (start > 0) {
            int nl = text.indexOf('\n');
            text = nl < 0 ? "" : text.substring(nl + 1); // bỏ dòng đầu bị cắt giữa chừng
        }
        return select(text, query, entries);
    }

    /** Hàm thuần để test: gom dòng thành bản ghi, lọc, lấy {@code entries} bản ghi cuối, cắt theo {@link #MAX_CHARS}. */
    static List<String> select(String text, String query, int entries) {
        List<String> all = new ArrayList<>();
        StringBuilder cur = null;
        for (String line : text.split("\n", -1)) {
            if (ENTRY_START.matcher(line).matches()) {
                if (cur != null) all.add(cur.toString());
                cur = new StringBuilder(line);
            } else if (cur != null) {
                cur.append('\n').append(line);
            }
        }
        if (cur != null) all.add(cur.toString());
        String q = query == null ? "" : query.trim().toLowerCase();
        List<String> out = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && out.size() < entries; i--) {
            String e = all.get(i);
            if (q.isEmpty() || e.toLowerCase().contains(q)) out.add(0, e.stripTrailing());
        }
        int chars = 0;
        int from = out.size();
        while (from > 0 && chars + out.get(from - 1).length() <= MAX_CHARS) chars += out.get(--from).length();
        return new ArrayList<>(out.subList(from, out.size()));
    }

    /** Tên các file log (hiện hành + đã xoay vòng) cùng thư mục, mới nhất trước. */
    public List<String> files() throws IOException {
        if (logFile == null || logFile.isBlank()) return List.of();
        Path file = Path.of(logFile);
        Path dir = file.toAbsolutePath().getParent();
        if (dir == null || !Files.isDirectory(dir)) return List.of();
        String base = file.getFileName().toString();
        try (var st = Files.list(dir)) {
            return st.filter(Files::isRegularFile).map(x -> x.getFileName().toString())
                    .filter(n -> n.equals(base) || n.startsWith(base + "."))
                    .sorted(java.util.Comparator.reverseOrder()).toList();
        }
    }

    /** Đường dẫn file log theo tên; chỉ nhận tên có trong {@link #files()} nên không đi ra ngoài thư mục log. */
    public Path resolve(String name) throws IOException {
        if (name == null || !files().contains(name)) return null;
        return Path.of(logFile).toAbsolutePath().getParent().resolve(name);
    }
}
