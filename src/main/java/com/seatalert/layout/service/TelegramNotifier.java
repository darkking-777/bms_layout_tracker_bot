package com.seatalert.layout.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

@Service
public class TelegramNotifier {
    private final String token;
    private final String chatId;
    private final ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public TelegramNotifier(ObjectMapper mapper, @Value("${bms.telegram.bot-token:}") String token,
                            @Value("${bms.telegram.chat-id:}") String chatId) {
        this.mapper = mapper;
        this.token = token.trim();
        this.chatId = chatId.trim();
    }

    public boolean configured() { return !token.isBlank() && !chatId.isBlank(); }

    public void send(String text) throws Exception {
        if (!configured()) throw new IllegalStateException("Telegram is not configured");
        try {
            var request = HttpRequest.newBuilder(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
                    .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(
                            Map.of("chat_id", chatId, "text", text)))).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || !mapper.readTree(response.body()).path("ok").asBoolean()) {
                throw new IllegalStateException("Telegram rejected the message");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw ex;
        } catch (Exception ex) {
            // Avoid including the token-bearing request URI in errors.
            throw new IllegalStateException("Telegram delivery failed");
        }
    }
}