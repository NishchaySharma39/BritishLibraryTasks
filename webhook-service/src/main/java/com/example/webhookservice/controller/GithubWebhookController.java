package com.example.webhookservice.controller;

import com.example.webhookservice.service.TeamsWebhookService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/webhook")
public class GithubWebhookController {

    private final TeamsWebhookService teamsWebhookService;

    public GithubWebhookController(TeamsWebhookService teamsWebhookService) {
        this.teamsWebhookService = teamsWebhookService;
    }

    @PostMapping("/github")
    public ResponseEntity<Void> githubWebhook(@RequestBody JsonNode payload) {
        String repoName = payload.path("repository").path("name").asText("");
        JsonNode commitsNode = payload.path("commits");

        if (!commitsNode.isArray()) {
            return ResponseEntity.ok().build();
        }

        List<CommitMatch> matchedCommits = new ArrayList<>();
        Set<String> matchedFiles = new LinkedHashSet<>();

        for (JsonNode commit : commitsNode) {
            List<String> added = toStringList(commit.path("added"));
            List<String> modified = toStringList(commit.path("modified"));
            List<String> removed = toStringList(commit.path("removed"));

            List<String> changedFiles = new ArrayList<>(added.size() + modified.size() + removed.size());
            changedFiles.addAll(added);
            changedFiles.addAll(modified);
            changedFiles.addAll(removed);

            List<String> relevantFiles = changedFiles.stream()
                    .filter(this::isRequirementsMdFile)
                    .distinct()
                    .toList();

            if (relevantFiles.isEmpty()) {
                continue;
            }

            String commitId = commit.path("id").asText("");
            String message = commit.path("message").asText("");
            String author = extractAuthorName(commit);

            matchedCommits.add(new CommitMatch(commitId, author, message));
            matchedFiles.addAll(relevantFiles);
        }

        if (matchedCommits.isEmpty()) {
            return ResponseEntity.ok().build();
        }

        System.out.println("requirements.md changed");

        String dynamicText = buildDynamicMessage(repoName, matchedCommits, matchedFiles);
        teamsWebhookService.sendTeamsNotification(dynamicText);

        System.out.println("notification sent");
        return ResponseEntity.ok().build();
    }

    private boolean isRequirementsMdFile(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return false;
        }

        String normalized = filePath.replace("\\", "/");
        // GitHub provides paths like "requirements.md" or "deposit/requirements.md"
        return normalized.equals("requirements.md") || normalized.endsWith("/requirements.md");
    }

    private String extractAuthorName(JsonNode commit) {
        JsonNode authorNode = commit.path("author");
        String authorName = authorNode.path("name").asText("");
        if (!authorName.isBlank()) {
            return authorName;
        }

        JsonNode committerNode = commit.path("committer");
        return committerNode.path("name").asText("");
    }

    private List<String> toStringList(JsonNode arrayNode) {
        List<String> out = new ArrayList<>();
        if (!arrayNode.isArray()) {
            return out;
        }
        for (JsonNode item : arrayNode) {
            String s = item.asText(null);
            if (s != null && !s.isBlank()) {
                out.add(s);
            }
        }
        return out;
    }

    private String buildDynamicMessage(String repoName, List<CommitMatch> matchedCommits, Set<String> matchedFiles) {
        StringBuilder text = new StringBuilder();

        text.append("requirements.md updated in ").append(repoName).append("\n\n");

        for (CommitMatch cm : matchedCommits) {
            text.append("Commit: ").append(cm.commitId()).append("\n");
            text.append("Author: ").append(cm.author()).append("\n\n");
            text.append("Message: ").append(cm.message()).append("\n\n");
        }

        if (!matchedFiles.isEmpty()) {
            text.append("Requirement file changes:\n");
            for (String f : matchedFiles) {
                text.append("- ").append(f).append("\n");
            }
        }

        return text.toString().trim();
    }

    private record CommitMatch(String commitId, String author, String message) {
    }
}

