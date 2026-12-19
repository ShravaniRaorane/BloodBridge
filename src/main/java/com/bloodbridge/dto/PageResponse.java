package com.bloodbridge.dto;

import java.util.List;

public record PageResponse<T>(List<T> content, long totalElements, int page, int size, int totalPages) {
    public PageResponse {
        content = List.copyOf(content);
    }

    public static <T> PageResponse<T> of(List<T> items, int page, int size) {
        int from = (int) Math.min((long) page * size, items.size());
        int to = Math.min(from + size, items.size());
        int totalPages = (int) Math.ceil((double) items.size() / size);
        return new PageResponse<>(items.subList(from, to), items.size(), page, size, totalPages);
    }
}
