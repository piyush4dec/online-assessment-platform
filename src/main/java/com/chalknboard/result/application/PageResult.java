package com.chalknboard.result.application;

import java.util.List;

/** Minimal pagination envelope, so the application layer never leaks Spring Data types. */
public record PageResult<T>(List<T> items, int page, int size, long total) {

    public PageResult {
        items = items == null ? List.of() : List.copyOf(items);
    }

    /** Slices {@code all} with zero-based {@code page}. Out-of-range pages yield an empty slice. */
    public static <T> PageResult<T> of(List<T> all, int page, int size) {
        int safeSize = size <= 0 ? 20 : size;
        int safePage = Math.max(0, page);
        int from = Math.min(safePage * safeSize, all.size());
        int to = Math.min(from + safeSize, all.size());
        return new PageResult<>(all.subList(from, to), safePage, safeSize, all.size());
    }
}
