package com.oralai.academic.domain;

public record PageQuery(int page, int size, String sortBy, boolean descending) {
}
