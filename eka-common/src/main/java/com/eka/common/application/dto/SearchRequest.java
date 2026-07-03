package com.eka.common.application.dto;

import java.util.Map;

public record SearchRequest(
    String query,
    Map<String, String> filters,
    int page,
    int size
) {
    public SearchRequest() { this(null, null, 0, 10); }
}
