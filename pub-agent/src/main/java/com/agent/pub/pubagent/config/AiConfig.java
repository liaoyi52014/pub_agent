package com.agent.pub.pubagent.config;


import com.agent.pub.pubagent.service.chat.ChatService;
import com.agent.pub.pubagent.service.embedding.EmbeddingService;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.model.SimpleApiKey;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    public OpenAiApi openAiApi(
            @Value("${spring.ai.openai.api-key}") String apiKey,
            @Value("${spring.ai.openai.base-url}") String baseUrl) {
        return OpenAiApi.builder()
                .apiKey(new SimpleApiKey(apiKey))
                .baseUrl(baseUrl)
                .build();
    }

    @Bean
    public ChatService chatService(
            OpenAiApi openAiApi,
            @Value("${spring.ai.openai.chat.options.model}") String chatModel) {
        ChatModel model = OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(OpenAiChatOptions.builder().model(chatModel).build())
                .build();
        return new ChatService(model);
    }

    @Bean
    public EmbeddingService embeddingService(
            OpenAiApi openAiApi,
            @Value("${spring.ai.openai.embedding.options.model}") String embeddingModel) {
        MetadataMode metadataMode=MetadataMode.valueOf(embeddingModel);
        EmbeddingModel model = new OpenAiEmbeddingModel(openAiApi,metadataMode);
        return new EmbeddingService(model);
    }
}
