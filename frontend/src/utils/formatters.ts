import type { ModelInfo, PromptCategory } from '../types/domain';

export const PROMPT_CATEGORIES: { value: PromptCategory; label: string }[] = [
  { value: 'CODE_GENERATION', label: 'Code Generation' },
  { value: 'CODE_REVIEW', label: 'Code Review' },
  { value: 'DEBUGGING', label: 'Debugging' },
  { value: 'TESTING', label: 'Testing' },
  { value: 'REFACTORING', label: 'Refactoring' },
  { value: 'ARCHITECTURE', label: 'Architecture' },
  { value: 'DOCUMENTATION', label: 'Documentation' },
  { value: 'OTHER', label: 'Other' },
];

export function formatCategoryLabel(category: PromptCategory): string {
  return PROMPT_CATEGORIES.find((item) => item.value === category)?.label ?? category;
}

export function formatUsd(amount: number | null | undefined): string {
  if (amount == null || Number.isNaN(amount)) {
    return '$0.000000';
  }
  if (amount === 0) {
    return '$0.000000';
  }
  return `$${amount.toFixed(6)}`;
}

export function formatDurationMs(ms: number | null | undefined): string {
  if (ms == null) {
    return '—';
  }
  if (ms < 1000) {
    return `${ms} ms`;
  }
  return `${(ms / 1000).toFixed(2)} s`;
}

export function formatRelativeDate(isoDate: string): string {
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

export function estimateTokensClient(text: string): number {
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

export function estimateChatPromptTokensClient(systemPrompt: string, userPrompt: string): number {
  let total = 3;
  if (systemPrompt.trim()) {
    total += 4 + estimateTokensClient(systemPrompt);
  }
  if (userPrompt.trim()) {
    total += 4 + estimateTokensClient(userPrompt);
  }
  return total;
}

export function parseTemperature(raw: string, fallback = 0.3): number {
  if (!raw || raw.trim() === '') {
    return fallback;
  }
  const parsed = Number(raw);
  return Number.isFinite(parsed) ? parsed : fallback;
}

export function renderTemplatePreview(
  template: string,
  variables: Record<string, string>,
  fallbackTaskInput?: string
): string {
  if (!template) {
    return fallbackTaskInput?.trim() ? fallbackTaskInput.trim() : '';
  }
  const placeholderRegex = /\{\{\s*([a-zA-Z0-9_.-]+)\s*}}/g;
  const placeholders = new Set<string>();
  let match: RegExpExecArray | null;
  while ((match = placeholderRegex.exec(template)) !== null) {
    placeholders.add(match[1]);
  }

  let usedFallback = false;
  const trimmedFallback = fallbackTaskInput?.trim() ?? '';
  const rendered = template.replace(
    /\{\{\s*([a-zA-Z0-9_.-]+)\s*}}/g,
    (fullMatch, key: string) => {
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

export function estimateInputCostUsd(
  inputTokens: number,
  modelName: string,
  models: ModelInfo[]
): number {
  const model = models.find((m) => m.name.toLowerCase() === modelName.toLowerCase());
  const rate = model ? model.inputCostPer1m : 0.15;
  return (Math.max(0, inputTokens) / 1_000_000) * rate;
}
