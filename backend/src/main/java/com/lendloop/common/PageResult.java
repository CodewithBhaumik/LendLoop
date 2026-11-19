package com.lendloop.common;

import org.springframework.data.domain.Page;

import java.util.List;

/** A stable JSON shape for one page of results. */
public record PageResult<T>(List<T> items, int page, int size, long total, int totalPages) {

    public static <T> PageResult<T> of(Page<T> page) {
        return new PageResult<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
