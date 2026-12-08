package com.promptforge.studio.llm.token;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic zero-dependency token estimator used strictly for pre-flight previews
 * and fallback estimation when a provider omits actual usage metadata.
 */
@Component
public class TokenEstimator {

    private static final Pattern TOKEN_CHUNK = Pattern.compile("[A-Za-z0-9_]+|[^\\sA-Za-z0-9_]");
    private static final int MESSAGE_OVERHEAD_TOKENS = 4;
    private static final int ASSISTANT_PRIMING_TOKENS = 3;

    public int estimateTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int chunkCount = 0;
        Matcher matcher = TOKEN_CHUNK.matcher(text);
        while (matcher.find()) {
            String chunk = matcher.group();
            if (chunk.length() <= 4) {
                chunkCount += 1;
            } else {
                chunkCount += (int) Math.ceil(chunk.length() / 4.0);
            }
        }
        int charFloor = (int) Math.ceil(text.length() / 4.0);
        return Math.max(chunkCount, charFloor);
    }

    public int estimateChatPromptTokens(String systemPrompt, String userPrompt) {
        int total = ASSISTANT_PRIMING_TOKENS;
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            total += MESSAGE_OVERHEAD_TOKENS + estimateTokens(systemPrompt);
        }
        if (userPrompt != null && !userPrompt.isBlank()) {
            total += MESSAGE_OVERHEAD_TOKENS + estimateTokens(userPrompt);
        }
        return total;
    }
}
