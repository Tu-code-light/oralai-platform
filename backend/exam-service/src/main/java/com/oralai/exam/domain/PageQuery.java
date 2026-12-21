package com.oralai.exam.domain;

public record PageQuery(int page, int size, String sortBy, boolean descending) {
}
