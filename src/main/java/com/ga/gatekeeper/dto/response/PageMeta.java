package com.ga.gatekeeper.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PageMeta(
    int currentPage,
    int perPage,
    long total,
    int totalPages,
    Integer nextPage,
    Integer prevPage
) {}
