package com.foodfly.dto;

public record PaginationMeta(
    int page,
    int size,
    long totalElements,
    int totalPages
) {}
