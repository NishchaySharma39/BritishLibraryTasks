package com.example.webhookservice.service;

import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
public class TeamsWebhookService {

    private final RestTemplate restTemplate;
    private final String teamsWebhookUrl;

    public TeamsWebhookService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
        this.teamsWebhookUrl = System.getenv("TEAMS_WEBHOOK_URL");
        if (teamsWebhookUrl == null || teamsWebhookUrl.isBlank()) {
            throw new IllegalStateException("Missing environment variable: TEAMS_WEBHOOK_URL");
        }
    }

    public void sendTeamsNotification(String dynamicText) {
        Map<String, Object> messageCardContent = Map.of(
                "@type", "MessageCard",
                "@context", "http://schema.org/extensions",
                "summary", "Requirements Update",
                "themeColor", "0076D7",
                "title", "Requirements Updated",
                "text", dynamicText
        );

        Map<String, Object> attachment = Map.of(
                "contentType", "application/vnd.microsoft.card.message",
                "content", messageCardContent
        );

        Map<String, Object> payload = Map.of(
                "type", "message",
                "attachments", List.of(attachment)
        );

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, createJsonHeaders());
        restTemplate.postForEntity(teamsWebhookUrl, request, String.class);
    }

    private org.springframework.http.HttpHeaders createJsonHeaders() {
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}

