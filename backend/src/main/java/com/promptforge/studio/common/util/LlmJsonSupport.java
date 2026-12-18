package com.promptforge.studio.common.util;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared helpers for normalizing structured JSON payloads returned by LLM providers.
 */
public final class LlmJsonSupport {

    private LlmJsonSupport() {
    }

    public static String stripJsonFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1).trim();
        }
        return trimmed.trim();
    }

    public static String readTextOrArray(JsonNode node, String fallback) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return fallback;
        }
        if (node.isTextual()) {
            String value = node.asText().trim();
            return value.isEmpty() ? fallback : value;
        }
        if (node.isArray()) {
            List<String> items = new ArrayList<>();
            for (JsonNode entry : node) {
                if (entry != null && !entry.isNull()) {
                    String text = entry.isTextual() ? entry.asText().trim() : entry.toString();
                    if (!text.isEmpty()) {
                        items.add(text);
                    }
                }
            }
            return items.isEmpty() ? fallback : String.join("; ", items);
        }
        String raw = node.asText("").trim();
        return raw.isEmpty() ? fallback : raw;
    }
}
