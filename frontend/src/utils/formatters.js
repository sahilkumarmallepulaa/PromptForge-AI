export const PROMPT_CATEGORIES = [
  { value: 'CODE_GENERATION', label: 'Code Generation' },
  { value: 'CODE_REVIEW', label: 'Code Review' },
  { value: 'DEBUGGING', label: 'Debugging' },
  { value: 'TESTING', label: 'Testing' },
  { value: 'REFACTORING', label: 'Refactoring' },
  { value: 'ARCHITECTURE', label: 'Architecture' },
  { value: 'DOCUMENTATION', label: 'Documentation' },
  { value: 'OTHER', label: 'Other' },
];

export const OPTIMIZATION_OBJECTIVES = [
  { value: 'CLARITY', label: 'Clarity & Conciseness' },
  { value: 'CORRECTNESS', label: 'Correctness & Technical Accuracy' },
  { value: 'COMPLETENESS', label: 'Completeness & Edge Cases' },
  { value: 'INSTRUCTION_ADHERENCE', label: 'Instruction & Format Adherence' },
  { value: 'TOKEN_EFFICIENCY', label: 'Token Efficiency & Cost Reduction' },
];

export function formatCategoryLabel(category) {
  return PROMPT_CATEGORIES.find((item) => item.value === category)?.label ?? category;
}

export function formatUsd(amount) {
  if (amount == null || Number.isNaN(amount)) {
    return '$0.000000';
  }
  if (amount === 0) {
    return '$0.000000';
  }
  return `$${amount.toFixed(6)}`;
}

export function formatDurationMs(ms) {
  if (ms == null) {
    return '—';
  }
  if (ms < 1000) {
    return `${ms} ms`;
  }
  return `${(ms / 1000).toFixed(2)} s`;
}

export function formatRelativeDate(isoDate) {
  const date = new Date(isoDate);
  if (Number.isNaN(date.getTime())) {
    return isoDate;
  }
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function estimateTokensClient(text) {
  if (!text || !text.trim()) {
    return 0;
  }
  const chunks = text.match(/[A-Za-z0-9_]+|[^\sA-Za-z0-9_]/g) ?? [];
  let count = 0;
  for (const chunk of chunks) {
    count += chunk.length <= 4 ? 1 : Math.ceil(chunk.length / 4);
  }
  return Math.max(count, Math.ceil(text.length / 4));
}

export function estimateChatPromptTokensClient(systemPrompt, userPrompt) {
  let total = 3;
  if (systemPrompt.trim()) {
    total += 4 + estimateTokensClient(systemPrompt);
  }
  if (userPrompt.trim()) {
    total += 4 + estimateTokensClient(userPrompt);
  }
  return total;
}

export function parseTemperature(raw, fallback = 0.3) {
  if (!raw || raw.trim() === '') {
    return fallback;
  }
  const parsed = Number(raw);
  return Number.isFinite(parsed) ? parsed : fallback;
}

export function renderTemplatePreview(template, variables, fallbackTaskInput) {
  if (!template) {
    return fallbackTaskInput?.trim() ? fallbackTaskInput.trim() : '';
  }
  const placeholderRegex = /\{\{\s*([a-zA-Z0-9_.-]+)\s*}}/g;
  const placeholders = new Set();
  let match;
  while ((match = placeholderRegex.exec(template)) !== null) {
    placeholders.add(match[1]);
  }

  let usedFallback = false;
  const trimmedFallback = fallbackTaskInput?.trim() ?? '';
  const rendered = template.replace(
    /\{\{\s*([a-zA-Z0-9_.-]+)\s*}}/g,
    (fullMatch, key) => {
      const val = variables[key];
      if (val && val.trim()) {
        return val;
      }
      if (
        trimmedFallback &&
        (key.toLowerCase() === 'task' ||
          key.toLowerCase() === 'input' ||
          placeholders.size === 1)
      ) {
        usedFallback = true;
        return trimmedFallback;
      }
      return fullMatch;
    }
  );

  if (!usedFallback && trimmedFallback && placeholders.size === 0) {
    return `${rendered}\n\nTask Input:\n${trimmedFallback}`;
  }
  return rendered;
}

export function estimateInputCostUsd(inputTokens, modelName, models) {
  const model = models.find((m) => m.name.toLowerCase() === modelName.toLowerCase());
  const rate = model ? model.inputCostPer1m : 0.15;
  return (Math.max(0, inputTokens) / 1_000_000) * rate;
}
