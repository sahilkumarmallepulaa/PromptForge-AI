import { useEffect, useId, useMemo, useState } from 'react';
import {
  CheckCircle2,
  Clock,
  Edit3,
  GitBranch,
  History,
  Play,
  PlusCircle,
  Sparkles,
  Trash2,
  Wand2,
} from 'lucide-react';
import { optimizePromptVersion } from '../../api/prompts';
import {
  OPTIMIZATION_OBJECTIVES,
  estimateChatPromptTokensClient,
  estimateInputCostUsd,
  formatCategoryLabel,
  formatRelativeDate,
  formatUsd,
  parseTemperature,
  renderTemplatePreview,
} from '../../utils/formatters';
import { ResponseViewer } from '../common/ResponseViewer';
import { TokenBadge } from '../common/TokenBadge';

export function PromptPlayground({
  prompt,
  catalog,
  executions,
  onEditMetadata,
  onDeletePrompt,
  onCreateVersion,
  onActivateVersion,
  onRunVersion,
  onOptimizeVersion,
}) {
  const models = catalog?.models ?? [];

  const [selectedVersionId, setSelectedVersionId] = useState(
    prompt.activeVersionId ?? prompt.versions[0]?.id ?? null
  );
  const [editingNewVersion, setEditingNewVersion] = useState(false);

  // New immutable version draft fields
  const [draftSystem, setDraftSystem] = useState('');
  const [draftTemplate, setDraftTemplate] = useState('');
  const [draftModel, setDraftModel] = useState(catalog?.defaultModel ?? 'gpt-4o-mini');
  const [draftTemp, setDraftTemp] = useState('0.3');
  const [draftMaxTokens, setDraftMaxTokens] = useState('1500');
  const [draftNote, setDraftNote] = useState('');
  const [savingVersion, setSavingVersion] = useState(false);

  // Playground execution state
  const [variables, setVariables] = useState({});
  const [taskInput, setTaskInput] = useState('');
  const [modelOverride, setModelOverride] = useState('');
  const [simulateMissingUsage, setSimulateMissingUsage] = useState(false);
  const [running, setRunning] = useState(false);
  const [latestExecution, setLatestExecution] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [statusMessage, setStatusMessage] = useState(null);

  // Prompt optimization state
  const [optimizerOpen, setOptimizerOpen] = useState(false);
  const [optObjective, setOptObjective] = useState('CLARITY');
  const [optGuidance, setOptGuidance] = useState('');
  const [optModelOverride, setOptModelOverride] = useState('');
  const [optimizing, setOptimizing] = useState(false);
  const [optimizationResult, setOptimizationResult] = useState(null);
  const [optDraftSystem, setOptDraftSystem] = useState('');
  const [optDraftTemplate, setOptDraftTemplate] = useState('');
  const [optDraftNote, setOptDraftNote] = useState('');
  const [savingOptimized, setSavingOptimized] = useState(false);

  const versionSelectId = useId();
  const modelOverrideId = useId();
  const taskInputId = useId();
  const optObjectiveId = useId();
  const optGuidanceId = useId();
  const optModelId = useId();

  useEffect(() => {
    const fallbackId = prompt.activeVersionId ?? prompt.versions[0]?.id ?? null;
    setSelectedVersionId(fallbackId);
    setEditingNewVersion(false);
    setVariables({});
    setTaskInput('');
    setModelOverride('');
    setSimulateMissingUsage(false);
    setActionError(null);
    setStatusMessage(null);
    setOptimizerOpen(false);
    setOptimizationResult(null);
    setOptGuidance('');
    setOptModelOverride('');
    const matchingExec = executions.find((e) => e.promptId === prompt.id) ?? null;
    setLatestExecution(matchingExec);
  }, [prompt.id]);

  useEffect(() => {
    if (executions.length > 0 && executions[0].promptId === prompt.id && !latestExecution) {
      setLatestExecution(executions[0]);
    }
  }, [executions, latestExecution, prompt.id]);

  const selectedVersion = useMemo(
    () =>
      prompt.versions.find((v) => v.id === selectedVersionId) ??
      prompt.versions.find((v) => v.id === prompt.activeVersionId) ??
      prompt.versions[0] ??
      null,
    [prompt.versions, prompt.activeVersionId, selectedVersionId]
  );

  useEffect(() => {
    if (!selectedVersion) return;
    setDraftSystem(selectedVersion.systemPrompt ?? '');
    setDraftTemplate(selectedVersion.userTemplate);
    setDraftModel(selectedVersion.modelName);
    setDraftTemp(String(selectedVersion.temperature));
    setDraftMaxTokens(String(selectedVersion.maxTokens));
    setDraftNote('');
    setModelOverride('');
    setOptimizationResult(null);
  }, [selectedVersion?.id]);

  const renderedPreviewUser = useMemo(() => {
    if (!selectedVersion) return '';
    return renderTemplatePreview(selectedVersion.userTemplate, variables, taskInput);
  }, [selectedVersion, variables, taskInput]);

  const preflightInputTokens = useMemo(() => {
    if (!selectedVersion) return 0;
    return estimateChatPromptTokensClient(
      selectedVersion.systemPrompt ?? '',
      renderedPreviewUser
    );
  }, [selectedVersion, renderedPreviewUser]);

  const activeRunModel = modelOverride || selectedVersion?.modelName || 'gpt-4o-mini';
  const preflightInputCost = estimateInputCostUsd(preflightInputTokens, activeRunModel, models);

  const handleSaveNewVersion = async (e) => {
    e.preventDefault();
    if (!draftTemplate.trim()) {
      setActionError('User template cannot be blank.');
      return;
    }
    setSavingVersion(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const created = await onCreateVersion(prompt.id, {
        systemPrompt: draftSystem.trim() || undefined,
        userTemplate: draftTemplate.trim(),
        modelName: draftModel,
        temperature: parseTemperature(draftTemp, 0.3),
        maxTokens: Number(draftMaxTokens) || 1500,
        changeNote: draftNote.trim() || `Iteration from v${selectedVersion?.versionNumber ?? 1}`,
        activate: true,
      });
      setSelectedVersionId(created.id);
      setEditingNewVersion(false);
      setStatusMessage(`Created and activated immutable version v${created.versionNumber}.`);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Failed to create version');
    } finally {
      setSavingVersion(false);
    }
  };

  const handleActivate = async () => {
    if (!selectedVersion) return;
    setActionError(null);
    setStatusMessage(null);
    try {
      await onActivateVersion(prompt.id, selectedVersion.id);
      setStatusMessage(`Set v${selectedVersion.versionNumber} as active version.`);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Failed to activate version');
    }
  };

  const handleRun = async () => {
    if (!selectedVersion) return;
    setRunning(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const result = await onRunVersion(prompt.id, selectedVersion.id, {
        variables,
        taskInput: taskInput.trim() || undefined,
        modelOverride: modelOverride || undefined,
        simulateMissingUsage,
      });
      setLatestExecution(result);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Execution failed');
    } finally {
      setRunning(false);
    }
  };

  const handleOptimize = async (e) => {
    e.preventDefault();
    if (!selectedVersion) return;
    setOptimizing(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const optimizeFn = onOptimizeVersion ?? optimizePromptVersion;
      const result = await optimizeFn(prompt.id, selectedVersion.id, {
        objective: optObjective,
        additionalInstructions: optGuidance.trim() || undefined,
        modelOverride: optModelOverride || undefined,
      });
      setOptimizationResult(result);
      setOptDraftSystem(result.optimizedSystemPrompt ?? '');
      setOptDraftTemplate(result.optimizedUserTemplate);
      setOptDraftNote(
        result.suggestedChangeNote ||
          `Optimized v${selectedVersion.versionNumber} (${optObjective.toLowerCase()})`
      );
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Prompt optimization failed');
    } finally {
      setOptimizing(false);
    }
  };

  const handleSaveOptimizedVersion = async () => {
    if (!selectedVersion) return;
    if (!optDraftTemplate.trim()) {
      setActionError('Optimized user template cannot be blank.');
      return;
    }
    setSavingOptimized(true);
    setActionError(null);
    setStatusMessage(null);
    try {
      const created = await onCreateVersion(prompt.id, {
        systemPrompt: optDraftSystem.trim() || undefined,
        userTemplate: optDraftTemplate.trim(),
        modelName: optModelOverride || selectedVersion.modelName,
        temperature: selectedVersion.temperature,
        maxTokens: selectedVersion.maxTokens,
        changeNote:
          optDraftNote.trim() ||
          `Optimized v${selectedVersion.versionNumber} for ${optObjective}`,
        activate: true,
      });
      setSelectedVersionId(created.id);
      setOptimizationResult(null);
      setOptimizerOpen(false);
      setStatusMessage(
        `Saved optimized prompt as immutable version v${created.versionNumber} (v${selectedVersion.versionNumber} preserved).`
      );
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Failed to save optimized version');
    } finally {
      setSavingOptimized(false);
    }
  };

  const optimizedDraftTokens = useMemo(
    () => estimateChatPromptTokensClient(optDraftSystem, optDraftTemplate),
    [optDraftSystem, optDraftTemplate]
  );

  if (!selectedVersion) {
    return null;
  }

  return (
    <div className="flex h-full flex-col gap-5 overflow-y-auto p-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-800/90 pb-5">
        <div className="space-y-1.5">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-xl font-bold text-white">{prompt.title}</h2>
            <span className="rounded-full bg-indigo-500/15 px-2.5 py-0.5 text-xs font-medium text-indigo-300 ring-1 ring-indigo-500/30">
              {formatCategoryLabel(prompt.category)}
            </span>
            {prompt.archived && (
              <span className="rounded-full bg-slate-800 px-2.5 py-0.5 text-xs text-slate-400">
                Archived
              </span>
            )}
          </div>
          {prompt.description && (
            <p className="max-w-3xl text-sm text-slate-300">{prompt.description}</p>
          )}
          {prompt.tags && (
            <div className="flex flex-wrap gap-1.5 pt-1">
              {prompt.tags.split(',').map((tag) => (
                <span
                  key={tag}
                  className="rounded-md bg-slate-800/90 px-2 py-0.5 font-mono text-xs text-slate-300"
                >
                  #{tag.trim()}
                </span>
              ))}
            </div>
          )}
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onEditMetadata}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800/80 px-3 py-1.5 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
          >
            <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
            Edit Metadata
          </button>
          <button
            type="button"
            onClick={onDeletePrompt}
            className="inline-flex items-center gap-1.5 rounded-xl border border-rose-500/30 bg-rose-500/10 px-3 py-1.5 text-xs font-medium text-rose-300 transition hover:bg-rose-500/20"
          >
            <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
            Delete
          </button>
        </div>
      </div>

      {actionError && (
        <div
          role="alert"
          className="rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-3 text-sm text-rose-200"
        >
          {actionError}
        </div>
      )}

      {statusMessage && (
        <div
          aria-live="polite"
          className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-2.5 text-sm text-emerald-200"
        >
          {statusMessage}
        </div>
      )}

      {/* Version History & Immutable Iteration Bar */}
      <section className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-3">
            <label
              htmlFor={versionSelectId}
              className="inline-flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-400"
            >
              <GitBranch className="h-3.5 w-3.5 text-indigo-400" aria-hidden="true" />
              Version History
            </label>
            <select
              id={versionSelectId}
              value={selectedVersion.id}
              onChange={(e) => {
                setSelectedVersionId(Number(e.target.value));
                setEditingNewVersion(false);
              }}
              className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm font-medium text-white focus:border-indigo-500 focus:outline-none"
            >
              {prompt.versions.map((v) => (
                <option key={v.id} value={v.id}>
                  v{v.versionNumber} {v.active ? '(Active)' : ''} — {v.modelName}
                  {v.changeNote ? ` · ${v.changeNote}` : ''}
                </option>
              ))}
            </select>

            {selectedVersion.active ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-medium text-emerald-300">
                <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                Active
              </span>
            ) : (
              <button
                type="button"
                onClick={handleActivate}
                className="rounded-lg border border-indigo-500/40 bg-indigo-500/10 px-2.5 py-1 text-xs font-medium text-indigo-300 transition hover:bg-indigo-500/20"
              >
                Set v{selectedVersion.versionNumber} Active
              </button>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => {
                setOptimizerOpen((prev) => !prev);
                setEditingNewVersion(false);
              }}
              className="inline-flex items-center gap-1.5 rounded-xl border border-violet-500/40 bg-violet-500/10 px-3 py-1.5 text-xs font-semibold text-violet-200 transition hover:bg-violet-500/20"
            >
              <Wand2 className="h-3.5 w-3.5" aria-hidden="true" />
              {optimizerOpen ? 'Close Optimizer' : `Optimize v${selectedVersion.versionNumber}`}
            </button>
            <button
              type="button"
              onClick={() => {
                setEditingNewVersion((prev) => !prev);
                setOptimizerOpen(false);
              }}
              className="inline-flex items-center gap-1.5 rounded-xl bg-slate-800 px-3 py-1.5 text-xs font-semibold text-indigo-300 ring-1 ring-slate-700 transition hover:bg-slate-700"
            >
              <PlusCircle className="h-3.5 w-3.5" aria-hidden="true" />
              {editingNewVersion
                ? 'Cancel New Version'
                : `Create New Version (v${prompt.versions[0].versionNumber + 1})`}
            </button>
          </div>
        </div>

        {editingNewVersion ? (
          <form onSubmit={handleSaveNewVersion} className="mt-4 space-y-3 border-t border-slate-800 pt-4">
            <div className="grid gap-3 sm:grid-cols-4">
              <div className="sm:col-span-2">
                <label className="block text-xs font-medium text-slate-300">
                  Model
                  <select
                    value={draftModel}
                    onChange={(e) => setDraftModel(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
                  >
                    {models.map((m) => (
                      <option key={m.name} value={m.name}>
                        {m.displayName}
                      </option>
                    ))}
                  </select>
                </label>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-300">
                  Temperature
                  <input
                    type="number"
                    min={0}
                    max={2}
                    step={0.01}
                    value={draftTemp}
                    onChange={(e) => setDraftTemp(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
                  />
                </label>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-300">
                  Max Tokens
                  <input
                    type="number"
                    min={64}
                    max={32000}
                    step={1}
                    value={draftMaxTokens}
                    onChange={(e) => setDraftMaxTokens(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
                  />
                </label>
              </div>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-300">
                System Prompt
                <textarea
                  rows={2}
                  value={draftSystem}
                  onChange={(e) => setDraftSystem(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-xs text-white"
                />
              </label>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-300">
                User Template *
                <textarea
                  rows={4}
                  required
                  value={draftTemplate}
                  onChange={(e) => setDraftTemplate(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-xs text-white"
                />
              </label>
            </div>

            <div className="flex flex-wrap items-end justify-between gap-3">
              <div className="min-w-[240px] flex-1">
                <label className="block text-xs font-medium text-slate-300">
                  Change Note
                  <input
                    type="text"
                    maxLength={255}
                    value={draftNote}
                    onChange={(e) => setDraftNote(e.target.value)}
                    placeholder="What changed in this version?"
                    className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
                  />
                </label>
              </div>
              <button
                type="submit"
                disabled={savingVersion}
                className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-500 disabled:opacity-50"
              >
                {savingVersion ? 'Saving...' : 'Save Immutable Version'}
              </button>
            </div>
          </form>
        ) : (
          <div className="mt-3 grid gap-3 lg:grid-cols-2">
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                System Prompt
              </p>
              <p className="mt-1 whitespace-pre-wrap font-mono text-xs text-slate-200">
                {selectedVersion.systemPrompt || '(None)'}
              </p>
            </div>
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
              <div className="flex items-center justify-between">
                <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
                  User Template (Immutable v{selectedVersion.versionNumber})
                </p>
                <span className="font-mono text-[11px] text-slate-400">
                  temp {selectedVersion.temperature} · max {selectedVersion.maxTokens}
                </span>
              </div>
              <p className="mt-1 whitespace-pre-wrap font-mono text-xs text-slate-200">
                {selectedVersion.userTemplate}
              </p>
            </div>
          </div>
        )}
      </section>

      {/* AI-Assisted Prompt Optimization */}
      {optimizerOpen && (
        <section className="rounded-2xl border border-violet-500/30 bg-slate-900/70 p-4 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="flex items-center gap-2 text-sm font-semibold text-white">
                <Wand2 className="h-4 w-4 text-violet-400" aria-hidden="true" />
                Optimize Prompt v{selectedVersion.versionNumber}
              </h3>
              <p className="text-xs text-slate-400">
                Generate an improved draft for a selected objective, compare side-by-side, and save as an immutable new version without altering v{selectedVersion.versionNumber}.
              </p>
            </div>
            <span className="rounded-full bg-slate-800 px-2.5 py-0.5 font-mono text-[11px] text-slate-300">
              {catalog?.activeProvider === 'mock' ? 'Mock Rule-Based Mode' : 'Live AI Optimizer'}
            </span>
          </div>

          <form onSubmit={handleOptimize} className="grid gap-3 md:grid-cols-4">
            <div>
              <label htmlFor={optObjectiveId} className="block text-xs font-medium text-slate-300">
                Optimization Objective
              </label>
              <select
                id={optObjectiveId}
                value={optObjective}
                onChange={(e) => setOptObjective(e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
              >
                {OPTIMIZATION_OBJECTIVES.map((obj) => (
                  <option key={obj.value} value={obj.value}>
                    {obj.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor={optModelId} className="block text-xs font-medium text-slate-300">
                Optimizer Model
              </label>
              <select
                id={optModelId}
                value={optModelOverride}
                onChange={(e) => setOptModelOverride(e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
              >
                <option value="">Version default ({selectedVersion.modelName})</option>
                {models.map((m) => (
                  <option key={m.name} value={m.name}>
                    {m.displayName}
                  </option>
                ))}
              </select>
            </div>

            <div className="md:col-span-2 flex items-end gap-2">
              <div className="flex-1">
                <label htmlFor={optGuidanceId} className="block text-xs font-medium text-slate-300">
                  Additional Guidance (optional)
                </label>
                <input
                  id={optGuidanceId}
                  type="text"
                  maxLength={500}
                  value={optGuidance}
                  onChange={(e) => setOptGuidance(e.target.value)}
                  placeholder="e.g., Require JSON output or emphasize Java 21 records"
                  className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white placeholder-slate-500"
                />
              </div>
              <button
                type="submit"
                disabled={optimizing}
                className="shrink-0 rounded-xl bg-violet-600 px-4 py-1.5 text-sm font-semibold text-white transition hover:bg-violet-500 disabled:opacity-50"
              >
                {optimizing ? 'Optimizing...' : 'Generate Optimization'}
              </button>
            </div>
          </form>

          {optimizationResult && (
            <div className="space-y-4 border-t border-slate-800 pt-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <span
                    className={`rounded-full px-2.5 py-0.5 font-semibold ring-1 ${
                      optimizationResult.optimizationMode === 'AI_LLM_OPTIMIZER'
                        ? 'bg-violet-500/15 text-violet-300 ring-violet-500/30'
                        : 'bg-sky-500/15 text-sky-300 ring-sky-500/30'
                    }`}
                  >
                    {optimizationResult.optimizationMode === 'AI_LLM_OPTIMIZER'
                      ? 'AI Optimizer'
                      : 'Mock Rule-Based Optimizer'}
                  </span>
                  <span className="font-mono text-slate-400">
                    {optimizationResult.modelName} · {optimizationResult.provider}
                  </span>
                </div>

                {optimizationResult.optimizationMode === 'AI_LLM_OPTIMIZER' && (
                  <TokenBadge
                    compact
                    tokenSource={optimizationResult.tokenSource}
                    effectiveInputTokens={optimizationResult.effectiveInputTokens}
                    effectiveOutputTokens={optimizationResult.effectiveOutputTokens}
                    estimatedInputTokens={optimizationResult.effectiveInputTokens}
                    estimatedOutputTokens={optimizationResult.effectiveOutputTokens}
                    actualInputTokens={null}
                    actualOutputTokens={null}
                    estimatedCostUsd={optimizationResult.estimatedCostUsd}
                    latencyMs={optimizationResult.latencyMs}
                  />
                )}
              </div>

              <p className="rounded-xl border border-slate-800 bg-slate-950/70 px-3.5 py-2.5 text-xs text-slate-200">
                <strong className="text-violet-300">Rationale: </strong>
                {optimizationResult.rationale}
              </p>

              <div className="grid gap-4 lg:grid-cols-2">
                {/* Original Side */}
                <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3.5 space-y-2.5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold uppercase tracking-wider text-slate-400">
                      Original (v{optimizationResult.sourceVersionNumber})
                    </span>
                    <span className="font-mono text-xs text-slate-400">
                      ~{optimizationResult.originalEstimatedTokens} tokens
                    </span>
                  </div>
                  <div>
                    <p className="text-[11px] font-semibold uppercase text-slate-500">System Prompt</p>
                    <p className="mt-1 whitespace-pre-wrap rounded-lg border border-slate-800/80 bg-slate-900/60 p-2.5 font-mono text-xs text-slate-300">
                      {optimizationResult.originalSystemPrompt || '(None)'}
                    </p>
                  </div>
                  <div>
                    <p className="text-[11px] font-semibold uppercase text-slate-500">User Template</p>
                    <p className="mt-1 whitespace-pre-wrap rounded-lg border border-slate-800/80 bg-slate-900/60 p-2.5 font-mono text-xs text-slate-300">
                      {optimizationResult.originalUserTemplate}
                    </p>
                  </div>
                </div>

                {/* Optimized Editable Side */}
                <div className="rounded-xl border border-violet-500/40 bg-slate-950/70 p-3.5 space-y-2.5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold uppercase tracking-wider text-violet-300">
                      Optimized Draft (v{prompt.versions[0].versionNumber + 1})
                    </span>
                    <span className="font-mono text-xs text-amber-300">
                      ~{optimizedDraftTokens} tokens (
                      {optimizedDraftTokens - optimizationResult.originalEstimatedTokens >= 0
                        ? `+${optimizedDraftTokens - optimizationResult.originalEstimatedTokens}`
                        : optimizedDraftTokens - optimizationResult.originalEstimatedTokens}
                      )
                    </span>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold uppercase text-slate-400">
                      Optimized System Prompt
                      <textarea
                        rows={2}
                        value={optDraftSystem}
                        onChange={(e) => setOptDraftSystem(e.target.value)}
                        className="mt-1 w-full rounded-lg border border-slate-700 bg-slate-900 px-2.5 py-2 font-mono text-xs text-white"
                      />
                    </label>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold uppercase text-slate-400">
                      Optimized User Template
                      <textarea
                        rows={4}
                        value={optDraftTemplate}
                        onChange={(e) => setOptDraftTemplate(e.target.value)}
                        className="mt-1 w-full rounded-lg border border-slate-700 bg-slate-900 px-2.5 py-2 font-mono text-xs text-white"
                      />
                    </label>
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap items-end justify-between gap-3">
                <div className="min-w-[240px] flex-1">
                  <label className="block text-xs font-medium text-slate-300">
                    New Version Change Note
                    <input
                      type="text"
                      maxLength={255}
                      value={optDraftNote}
                      onChange={(e) => setOptDraftNote(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white"
                    />
                  </label>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    disabled={savingOptimized}
                    onClick={() => setOptimizationResult(null)}
                    className="rounded-xl border border-slate-700 bg-slate-800 px-3.5 py-2 text-xs font-medium text-slate-200 hover:bg-slate-700"
                  >
                    Discard
                  </button>
                  <button
                    type="button"
                    disabled={savingOptimized}
                    onClick={handleSaveOptimizedVersion}
                    className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-500 disabled:opacity-50"
                  >
                    {savingOptimized
                      ? 'Saving...'
                      : `Save as New Version (v${prompt.versions[0].versionNumber + 1})`}
                  </button>
                </div>
              </div>
            </div>
          )}
        </section>
      )}

      {/* Prompt Playground Execution */}
      <section className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h3 className="text-sm font-semibold text-white">Prompt Playground</h3>
            <p className="text-xs text-slate-400">
              Fill template variables and execute v{selectedVersion.versionNumber} via{' '}
              <span className="font-mono text-slate-200">
                {catalog?.activeProvider ?? 'mock'}
              </span>
              .
            </p>
          </div>

          <div className="inline-flex items-center gap-2 rounded-xl border border-amber-500/30 bg-amber-500/10 px-3 py-1.5 text-xs text-amber-200">
            <Sparkles className="h-3.5 w-3.5 text-amber-300" aria-hidden="true" />
            <span>
              Pre-flight estimate: ~{preflightInputTokens} input tokens (~
              {formatUsd(preflightInputCost)} input)
            </span>
          </div>
        </div>

        {selectedVersion.detectedVariables.length > 0 ? (
          <div className="grid gap-3 md:grid-cols-2">
            {selectedVersion.detectedVariables.map((varName) => {
              const isCodeLike =
                varName.toLowerCase().includes('code') ||
                varName.toLowerCase().includes('task') ||
                varName.toLowerCase().includes('context');
              const inputId = `var-${selectedVersion.id}-${varName}`;
              return (
                <div key={varName} className={isCodeLike ? 'md:col-span-2' : ''}>
                  <label htmlFor={inputId} className="block text-xs font-medium text-slate-300">
                    Variable <span className="font-mono text-indigo-300">{`{{${varName}}}`}</span>
                  </label>
                  {isCodeLike ? (
                    <textarea
                      id={inputId}
                      rows={4}
                      value={variables[varName] ?? ''}
                      onChange={(e) =>
                        setVariables((prev) => ({ ...prev, [varName]: e.target.value }))
                      }
                      placeholder={`Enter ${varName}...`}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-xs text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
                    />
                  ) : (
                    <input
                      id={inputId}
                      type="text"
                      value={variables[varName] ?? ''}
                      onChange={(e) =>
                        setVariables((prev) => ({ ...prev, [varName]: e.target.value }))
                      }
                      placeholder={`Enter ${varName}...`}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
                    />
                  )}
                </div>
              );
            })}
          </div>
        ) : (
          <div>
            <label htmlFor={taskInputId} className="block text-xs font-medium text-slate-300">
              Task Input (appended to template)
            </label>
            <textarea
              id={taskInputId}
              rows={3}
              value={taskInput}
              onChange={(e) => setTaskInput(e.target.value)}
              placeholder="Paste code, requirement, or question to test this prompt..."
              className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-xs text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
            />
          </div>
        )}

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-800/80 pt-3">
          <div className="flex flex-wrap items-center gap-3">
            <div className="flex items-center gap-2">
              <label htmlFor={modelOverrideId} className="text-xs text-slate-400">
                Model override:
              </label>
              <select
                id={modelOverrideId}
                value={modelOverride}
                onChange={(e) => setModelOverride(e.target.value)}
                className="rounded-lg border border-slate-700 bg-slate-950 px-2.5 py-1.5 text-xs text-white"
              >
                <option value="">Version default ({selectedVersion.modelName})</option>
                {models.map((m) => (
                  <option key={m.name} value={m.name}>
                    {m.displayName}
                  </option>
                ))}
              </select>
            </div>

            {catalog?.activeProvider === 'mock' && (
              <label className="flex items-center gap-1.5 text-xs text-slate-400">
                <input
                  type="checkbox"
                  checked={simulateMissingUsage}
                  onChange={(e) => setSimulateMissingUsage(e.target.checked)}
                  className="h-3.5 w-3.5 rounded border-slate-600 bg-slate-950"
                />
                Simulate missing provider usage (ESTIMATED mode)
              </label>
            )}
          </div>

          <button
            type="button"
            disabled={running}
            onClick={handleRun}
            className="inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 px-5 py-2 text-sm font-semibold text-white shadow-lg shadow-indigo-500/20 transition hover:from-indigo-500 hover:to-violet-500 disabled:opacity-50"
          >
            <Play className="h-4 w-4" aria-hidden="true" />
            {running ? 'Running Prompt...' : `Run v${selectedVersion.versionNumber}`}
          </button>
        </div>
      </section>

      {/* Latest Execution Result */}
      {latestExecution && (
        <section className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-semibold text-white">Execution Output</h3>
              <span className="rounded-md bg-slate-800 px-2 py-0.5 font-mono text-xs text-slate-300">
                v{latestExecution.versionNumber ?? '?'} · {latestExecution.modelName} ·{' '}
                {latestExecution.provider}
              </span>
            </div>
            <span className="inline-flex items-center gap-1 text-xs text-slate-400">
              <Clock className="h-3.5 w-3.5" aria-hidden="true" />
              {formatRelativeDate(latestExecution.createdAt)}
            </span>
          </div>

          <TokenBadge
            tokenSource={latestExecution.tokenSource}
            effectiveInputTokens={latestExecution.effectiveInputTokens}
            effectiveOutputTokens={latestExecution.effectiveOutputTokens}
            estimatedInputTokens={latestExecution.estimatedInputTokens}
            estimatedOutputTokens={latestExecution.estimatedOutputTokens}
            actualInputTokens={latestExecution.actualInputTokens}
            actualOutputTokens={latestExecution.actualOutputTokens}
            estimatedCostUsd={latestExecution.estimatedCostUsd}
            latencyMs={latestExecution.latencyMs}
          />

          {latestExecution.responseText ? (
            <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-4">
              <ResponseViewer content={latestExecution.responseText} />
            </div>
          ) : (
            <p className="text-sm text-rose-300">
              {latestExecution.errorMessage || 'Execution returned no output.'}
            </p>
          )}
        </section>
      )}

      {/* Recent Runs for Selected Prompt */}
      <section className="rounded-2xl border border-slate-800 bg-slate-900/40 p-4">
        <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-slate-400">
          <History className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
          Recent Prompt Executions ({executions.length})
        </div>
        {executions.length === 0 ? (
          <p className="mt-2 text-xs text-slate-400">
            No runs yet for this prompt. Click &ldquo;Run&rdquo; above to test and record token usage.
          </p>
        ) : (
          <ul className="mt-3 space-y-2">
            {executions.map((exec) => (
              <li key={exec.id}>
                <button
                  type="button"
                  onClick={() => setLatestExecution(exec)}
                  className={`flex w-full flex-wrap items-center justify-between gap-2 rounded-xl border px-3 py-2 text-left transition ${
                    latestExecution?.id === exec.id
                      ? 'border-indigo-500/50 bg-indigo-500/10'
                      : 'border-slate-800 bg-slate-950/50 hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-center gap-2 text-xs">
                    <span className="font-mono font-semibold text-white">
                      v{exec.versionNumber ?? '?'}
                    </span>
                    <span className="text-slate-400">{exec.modelName}</span>
                    <span className="text-slate-500">{formatRelativeDate(exec.createdAt)}</span>
                  </div>
                  <TokenBadge
                    compact
                    tokenSource={exec.tokenSource}
                    effectiveInputTokens={exec.effectiveInputTokens}
                    effectiveOutputTokens={exec.effectiveOutputTokens}
                    estimatedInputTokens={exec.estimatedInputTokens}
                    estimatedOutputTokens={exec.estimatedOutputTokens}
                    actualInputTokens={exec.actualInputTokens}
                    actualOutputTokens={exec.actualOutputTokens}
                    estimatedCostUsd={exec.estimatedCostUsd}
                    latencyMs={exec.latencyMs}
                  />
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
