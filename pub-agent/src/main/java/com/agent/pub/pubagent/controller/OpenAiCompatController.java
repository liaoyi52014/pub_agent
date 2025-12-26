package com.agent.pub.pubagent.controller;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.agent.pub.pubagent.model.ChatChoice;
import com.agent.pub.pubagent.model.ChatCompletionRequest;
import com.agent.pub.pubagent.model.ChatCompletionResponse;
import com.agent.pub.pubagent.model.ChatMessage;
import com.agent.pub.pubagent.model.EmbeddingData;
import com.agent.pub.pubagent.model.EmbeddingsRequest;
import com.agent.pub.pubagent.model.EmbeddingsResponse;
import com.agent.pub.pubagent.model.VectorDocument;
import com.agent.pub.pubagent.model.VectorIngestRequest;
import com.agent.pub.pubagent.model.VectorSearchRequest;
import com.agent.pub.pubagent.model.VectorSearchResponse;
import com.agent.pub.pubagent.model.VectorSearchResult;
import com.agent.pub.pubagent.service.chat.ChatService;
import com.agent.pub.pubagent.service.embedding.EmbeddingService;
import com.agent.pub.pubagent.service.vector.ElasticsearchVectorService;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1")
public class OpenAiCompatController {

    private static final int DEFAULT_TOP_K = 4;

    private final EmbeddingService embeddingService;
    private final ChatService chatService;
    private final ElasticsearchVectorService vectorService;

    public OpenAiCompatController(
            EmbeddingService embeddingService,
            ChatService chatService,ElasticsearchVectorService vectorService) {
        this.chatService = chatService;
        this.embeddingService = embeddingService;
        this.vectorService = vectorService;
    }

    @PostMapping("/embeddings")
    public EmbeddingsResponse embeddings(@RequestBody EmbeddingsRequest request) {
        List<String> inputs = normalizeInput(request.input());
        List<EmbeddingData> data = new ArrayList<>(inputs.size());
        int index = 0;
        for (String input : inputs) {
            float[] embedding = embeddingService.embed(input);
            List<Float> vector = new ArrayList<>(embedding.length);
            for (float value : embedding) {
                vector.add(value);
            }
            data.add(new EmbeddingData(index++, vector));
        }
       vectorService.store()
    }

    @PostMapping("/chat/completions")
    public ChatCompletionResponse chatCompletions(@RequestBody ChatCompletionRequest request) {
        List<Message> promptMessages = new ArrayList<>();
        if (request.messages() != null) {
            for (ChatMessage message : request.messages()) {
                if (message == null || message.content() == null) {
                    continue;
                }
                String role = message.role() == null ? "user" : message.role();
                switch (role) {
                    case "system" -> promptMessages.add(new SystemMessage(message.content()));
                    case "assistant" -> promptMessages.add(new AssistantMessage(message.content()));
                    default -> promptMessages.add(new UserMessage(message.content()));
                }
            }
        }

        Prompt prompt = new Prompt(promptMessages);
        String responseText = chatModel.call(prompt).getResult().getOutput().getText();

        String model = request.model() == null || request.model().isBlank()
                ? defaultChatModel
                : request.model();
        ChatMessage assistantMessage = new ChatMessage("assistant", responseText);
        List<ChatChoice> choices = List.of(new ChatChoice(0, assistantMessage, "stop"));
        return new ChatCompletionResponse(
                UUID.randomUUID().toString(),
                "chat.completion",
                Instant.now().getEpochSecond(),
                model,
                choices
        );
    }

    @PostMapping("/vector/ingest")
    public Map<String, Object> ingest(@RequestBody VectorIngestRequest request) {
        if (request.documents() == null || request.documents().isEmpty()) {
            return Map.of("stored", 0);
        }
        List<Document> documents = new ArrayList<>(request.documents().size());
        for (VectorDocument vectorDocument : request.documents()) {
            if (vectorDocument == null || vectorDocument.content() == null) {
                continue;
            }
            Map<String, Object> metadata = vectorDocument.metadata() == null
                    ? Map.of()
                    : vectorDocument.metadata();
            Document document = vectorDocument.id() == null || vectorDocument.id().isBlank()
                    ? new Document(vectorDocument.content(), metadata)
                    : new Document(vectorDocument.id(), vectorDocument.content(), metadata);
            documents.add(document);
        }
        vectorStore.add(documents);
        return Map.of("stored", documents.size());
    }

    @PostMapping("/vector/search")
    public VectorSearchResponse search(@RequestBody VectorSearchRequest request) {
        int topK = request.topK() == null ? DEFAULT_TOP_K : request.topK();
        List<Document> matches = vectorStore.similaritySearch(
                SearchRequest.query(request.query()).withTopK(topK));
        List<VectorSearchResult> results = matches.stream()
                .map(doc -> new VectorSearchResult(doc.getId(), doc.getContent(), doc.getMetadata()))
                .toList();
        return new VectorSearchResponse(results);
    }

    private List<String> normalizeInput(Object input) {
        if (input == null) {
            return List.of();
        }
        if (input instanceof String value) {
            return List.of(value);
        }
        if (input instanceof List<?> list) {
            List<String> values = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item != null) {
                    values.add(item.toString());
                }
            }
            return values;
        }
        return List.of(input.toString());
    }
}
