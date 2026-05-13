package com.ga.gatekeeper.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ListResponse<T>(
    List<T> items,
    PageMeta meta
) {}
