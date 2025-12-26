package com.agent.pub.pubagent.controller;

import java.util.Map;

import com.agent.pub.pubagent.model.AskRequest;
import com.agent.pub.pubagent.model.IngestRequest;
import com.agent.pub.pubagent.model.RagResponse;
import com.agent.pub.pubagent.service.rag.RagService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/ingest")
    public Map<String, Object> ingest(@RequestBody IngestRequest request) {
        int added = ragService.ingest(request.content(), request.source());
        return Map.of("added", added);
    }

    @PostMapping("/ask")
    public RagResponse ask(@RequestBody AskRequest request) {
        return ragService.ask(request.question(), request.topK());
    }
}
