package com.agent.pub.pubagent.service.rag;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.agent.pub.pubagent.model.RagResponse;
import com.agent.pub.pubagent.service.chat.ChatService;
import com.agent.pub.pubagent.service.embedding.EmbeddingService;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

@Service
public class RagService {

    private static final int DEFAULT_TOP_K = 4;


    private final ChatService chatService;

    private final EmbeddingService embeddingService;
    public RagService(ChatService chatService,EmbeddingService embeddingService) {
        this.chatService = chatService;
        this.embeddingService = embeddingService;
    }

    public int ingest(String content, String source) {
        String resolvedSource = source == null || source.isBlank() ? "api" : source;
        Document document = new Document(content, Map.of("source", resolvedSource));
        vectorStore.add(List.of(document));
        return 1;
    }

    public RagResponse ask(String question, Integer topK) {
        int resolvedTopK = topK == null ? DEFAULT_TOP_K : topK;
        List<Document> matches = vectorStore.similaritySearch(
                SearchRequest.query(question).withTopK(resolvedTopK));

        List<String> contexts = matches.stream()
                .map(Document::getContent)
                .collect(Collectors.toList());

        String contextBlock = String.join("\n\n", contexts);
        Prompt prompt = new Prompt(List.of(
                new SystemMessage("""
                        Use the following context to answer the question.
                        If the answer is not contained in the context, say you don't know.

                        Context:
                        {context}
                        """.replace("{context}", contextBlock)),
                new UserMessage("Question: " + question)
        ));

        String answer = chatModel.call(prompt).getResult().getOutput().getText();

        return new RagResponse(answer, contexts);
    }
}1
