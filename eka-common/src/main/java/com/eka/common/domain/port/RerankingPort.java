package com.eka.common.domain.port;

import com.eka.common.application.dto.ChunkResult;
import java.util.List;

public interface RerankingPort {
    List<ChunkResult> rerank(String query, List<ChunkResult> candidates, int topK);
}
