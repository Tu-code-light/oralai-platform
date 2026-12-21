package com.oralai.academic.domain;

import java.util.List;
import java.util.function.Function;

public record PageResult<T>(
        List<T> items, int page, int size, long totalElements, int totalPages, boolean first, boolean last) {
    public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
        List<R> mapped = items.stream().<R>map(mapper).toList();
        return new PageResult<>(mapped, page, size, totalElements, totalPages, first, last);
    }
}
