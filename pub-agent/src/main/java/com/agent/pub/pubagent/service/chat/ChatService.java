package com.agent.pub.pubagent.service.chat;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.UserMessage;

public class ChatService {

    private final ChatModel chatModel;

    public ChatService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public String chat(String text) {
        Prompt prompt = new Prompt(new UserMessage(text));
        return chatModel.call(prompt).getResult().getOutput().getText();
    }
}
