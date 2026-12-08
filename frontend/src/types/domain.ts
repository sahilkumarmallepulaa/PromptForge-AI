export type PromptCategory =
  | 'CODE_GENERATION'
  | 'CODE_REVIEW'
  | 'DEBUGGING'
  | 'TESTING'
  | 'REFACTORING'
  | 'ARCHITECTURE'
  | 'DOCUMENTATION'
  | 'OTHER';

export type TokenSource = 'ACTUAL' | 'ESTIMATED';
export type ExecutionPurpose = 'SINGLE_RUN' | 'COMPARISON' | 'EVALUATION' | 'TASK_BREAKDOWN';
export type ExecutionStatus = 'SUCCESS' | 'FAILED';

export interface ModelInfo {
  name: string;
  displayName: string;
  providerLabel: string;
  inputCostPer1m: number;
  outputCostPer1m: number;
}

export interface ModelCatalog {
  activeProvider: string;
  defaultModel: string;
  apiKeyConfigured: boolean;
  models: ModelInfo[];
}

export interface PromptVersion {
  id: number;
  promptId: number;
  versionNumber: number;
  systemPrompt: string | null;
  userTemplate: string;
  detectedVariables: string[];
  modelName: string;
  temperature: number;
  maxTokens: number;
  changeNote: string | null;
  estimatedTemplateTokens: number;
  active: boolean;
  createdAt: string;
}

export interface PromptSummary {
  id: number;
  title: string;
  description: string | null;
  category: PromptCategory;
  tags: string | null;
  activeVersionId: number | null;
  activeVersionNumber: number | null;
  activeModelName: string | null;
  versionCount: number;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface PromptDetail {
  id: number;
  title: string;
  description: string | null;
  category: PromptCategory;
  tags: string | null;
  activeVersionId: number | null;
  archived: boolean;
  createdAt: string;
  updatedAt: string;
  versions: PromptVersion[];
}

export interface CreatePromptPayload {
  title: string;
  description?: string;
  category: PromptCategory;
  tags?: string;
  systemPrompt?: string;
  userTemplate: string;
  modelName?: string;
  temperature?: number;
  maxTokens?: number;
  changeNote?: string;
}

export interface UpdatePromptPayload {
  title: string;
  description?: string;
  category: PromptCategory;
  tags?: string;
  archived?: boolean;
}

export interface CreateVersionPayload {
  systemPrompt?: string;
  userTemplate: string;
  modelName?: string;
  temperature?: number;
  maxTokens?: number;
  changeNote?: string;
  activate?: boolean;
}

export interface RunPromptPayload {
  variables?: Record<string, string>;
  taskInput?: string;
  modelOverride?: string;
  temperatureOverride?: number;
  maxTokensOverride?: number;
  simulateMissingUsage?: boolean;
}

export interface ExecutionResult {
  id: number;
  promptId: number | null;
  promptTitle: string | null;
  promptVersionId: number | null;
  versionNumber: number | null;
  purpose: ExecutionPurpose;
  provider: string;
  modelName: string;
  renderedSystemPrompt: string | null;
  renderedUserPrompt: string;
  responseText: string | null;
  estimatedInputTokens: number;
  estimatedOutputTokens: number;
  actualInputTokens: number | null;
  actualOutputTokens: number | null;
  tokenSource: TokenSource;
  effectiveInputTokens: number;
  effectiveOutputTokens: number;
  estimatedCostUsd: number;
  latencyMs: number | null;
  status: ExecutionStatus;
  errorMessage: string | null;
  createdAt: string;
}

export interface ApiErrorPayload {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
}
