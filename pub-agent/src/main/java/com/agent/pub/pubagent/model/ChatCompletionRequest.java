package com.agent.pub.pubagent.model;

import java.util.List;

public record ChatCompletionRequest(String model, List<ChatMessage> messages) {
}
