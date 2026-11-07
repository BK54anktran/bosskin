package com.bosskin.service.connector;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Danh bạ driver: Spring gom mọi {@link TimeclockDriver}; chọn driver theo {@code vendor}. Trùng mã loại → không khởi động được. */
@Component
public class DriverRegistry {

    private final Map<String, TimeclockDriver> byType = new LinkedHashMap<>();

    public DriverRegistry(List<TimeclockDriver> drivers) {
        for (TimeclockDriver d : drivers) {
            if (byType.putIfAbsent(d.type(), d) != null) {
                throw new IllegalStateException("Hai driver cùng mã loại máy: " + d.type());
            }
        }
    }

    public Optional<TimeclockDriver> find(String type) {
        return Optional.ofNullable(type == null ? null : byType.get(type));
    }

    /** Driver của loại máy; không có → 400 {@code error.timeclock.vendor_invalid}. */
    public TimeclockDriver require(String type) {
        return find(type).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.vendor_invalid"));
    }

    public List<String> typesOf(TimeclockDriver.Mode mode) {
        return byType.values().stream().filter(d -> d.mode() == mode).map(TimeclockDriver::type).collect(Collectors.toList());
    }

    public List<String> types() {
        return List.copyOf(byType.keySet());
    }
}
