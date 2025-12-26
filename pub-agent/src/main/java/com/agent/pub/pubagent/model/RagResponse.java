package com.agent.pub.pubagent.model;

import java.util.List;

public record RagResponse(String answer, List<String> contexts) {
}
