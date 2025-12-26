package com.agent.pub.pubagent.model;

import java.util.List;

public record VectorIngestRequest(List<VectorDocument> documents) {
}
