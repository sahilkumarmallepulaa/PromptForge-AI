package com.promptforge.studio.prompt.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class PromptTemplateRenderer {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_.-]+)\\s*}}");

    public List<String> extractVariables(String template) {
        if (template == null || template.isBlank()) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        while (matcher.find()) {
            seen.add(matcher.group(1));
        }
        return new ArrayList<>(seen);
    }

    public String render(String template, Map<String, String> variables, String fallbackTaskInput) {
        if (template == null) {
            return fallbackTaskInput != null ? fallbackTaskInput : "";
        }

        Map<String, String> safeVars = variables != null ? variables : Map.of();
        List<String> placeholders = extractVariables(template);
        boolean usedFallbackInput = false;

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String replacement = safeVars.get(key);
            if ((replacement == null || replacement.isBlank())
                    && fallbackTaskInput != null
                    && !fallbackTaskInput.isBlank()
                    && ("task".equalsIgnoreCase(key) || "input".equalsIgnoreCase(key) || placeholders.size() == 1)) {
                replacement = fallbackTaskInput;
                usedFallbackInput = true;
            }
            if (replacement == null) {
                replacement = matcher.group(0);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);

        if (!usedFallbackInput && fallbackTaskInput != null && !fallbackTaskInput.isBlank() && placeholders.isEmpty()) {
            return sb + "\n\nTask Input:\n" + fallbackTaskInput.trim();
        }
        return sb.toString();
    }
}
