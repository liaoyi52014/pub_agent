package com.agent.pub.pubagent.model;

import java.util.Map;

public record VectorSearchResult(String id, String content, Map<String, Object> metadata) {
}
