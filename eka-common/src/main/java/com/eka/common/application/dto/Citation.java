package com.eka.common.application.dto;

import java.util.UUID;

public record Citation(
    UUID chunkId,
    String title,
    String filePath,
    String repository,
    String snippet,
    String url
) {}
