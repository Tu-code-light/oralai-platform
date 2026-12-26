package com.oralai.academic.presentation;

import com.oralai.academic.domain.PageResult;
import java.util.List;

public record PageData<T>(
        List<T> items, int page, int size, long totalElements, int totalPages, boolean first, boolean last) {
    public static <T> PageData<T> from(PageResult<T> result) {
        return new PageData<>(
                result.items(), result.page(), result.size(), result.totalElements(),
                result.totalPages(), result.first(), result.last());
    }
}
