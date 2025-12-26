package com.agent.pub.pubagent.model;

import java.util.List;

public record EmbeddingsResponse(String object, String model, List<EmbeddingData> data) {
}
