package com.agent.pub.pubagent.model;

import java.util.List;

public record EmbeddingData(int index, List<Float> embedding) {
}
