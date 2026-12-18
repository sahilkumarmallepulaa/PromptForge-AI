import { useCallback, useEffect, useId, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  Award,
  CheckCircle2,
  Clock,
  GitCompare,
  History,
  Play,
  Scale,
  Sparkles,
} from 'lucide-react';
import {
  evaluateComparison,
  fetchComparison,
  fetchComparisons,
  runComparison,
  selectComparisonWinner,
} from '../api/comparisons';
import { fetchPromptDetail, fetchPrompts } from '../api/prompts';
import { ResponseViewer } from '../components/common/ResponseViewer';
import { TokenBadge } from '../components/common/TokenBadge';
import { RubricScoreCard } from '../components/evaluation/RubricScoreCard';
import {
  estimateChatPromptTokensClient,
  formatRelativeDate,
  parseTemperature,
  renderTemplatePreview,
} from '../utils/formatters';

export function PromptComparePage({ catalog }) {
  const [searchParams, setSearchParams] = useSearchParams();
  const models = catalog?.models ?? [];

  const [prompts, setPrompts] = useState([]);
  const [promptADetail, setPromptADetail] = useState(null);
  const [promptBDetail, setPromptBDetail] = useState(null);

  const [promptAId, setPromptAId] = useState('');
  const [versionAId, setVersionAId] = useState('');
  const [modelAOverride, setModelAOverride] = useState('');
  const [simulateMissingUsageA, setSimulateMissingUsageA] = useState(false);

  const [promptBId, setPromptBId] = useState('');
  const [versionBId, setVersionBId] = useState('');
  const [modelBOverride, setModelBOverride] = useState('');
  const [simulateMissingUsageB, setSimulateMissingUsageB] = useState(false);

  const [title, setTitle] = useState('');
  const [sharedModelOverride, setSharedModelOverride] = useState('');
  const [temperatureOverride, setTemperatureOverride] = useState('');
  const [maxTokensOverride, setMaxTokensOverride] = useState('');
  const [variables, setVariables] = useState({});
  const [taskInput, setTaskInput] = useState('');
  const [autoEvaluate, setAutoEvaluate] = useState(true);

  const [history, setHistory] = useState([]);
  const [activeComparison, setActiveComparison] = useState(null);

  const [loadingInit, setLoadingInit] = useState(true);
  const [running, setRunning] = useState(false);
  const [evaluating, setEvaluating] = useState(false);
  const [error, setError] = useState(null);

  const titleInputId = useId();
  const promptASelectId = useId();
  const versionASelectId = useId();
  const promptBSelectId = useId();
  const versionBSelectId = useId();
  const sharedModelSelectId = useId();
  const temperatureInputId = useId();
  const maxTokensInputId = useId();
  const taskInputId = useId();

  const loadHistory = useCallback(async () => {
    try {
      const list = await fetchComparisons(25);
      setHistory(list);
      return list;
    } catch {
      return [];
    }
  }, []);

  useEffect(() => {
    let active = true;
    const init = async () => {
      setLoadingInit(true);
      try {
        const [promptList, compList] = await Promise.all([
          fetchPrompts({ archived: false }),
          fetchComparisons(25),
        ]);
        if (!active) return;

        setPrompts(promptList);
        setHistory(compList);

        const requestedId = Number(searchParams.get('id'));
        if (Number.isFinite(requestedId) && requestedId > 0) {
          const found = compList.find((c) => c.id === requestedId);
          if (found) {
            setActiveComparison(found);
          } else {
            try {
              const fetched = await fetchComparison(requestedId);
              if (active) setActiveComparison(fetched);
            } catch {
              // Ignore missing comparison id in URL
            }
          }
        } else if (compList.length > 0) {
          setActiveComparison(compList[0]);
        }

        if (promptList.length > 0) {
          const firstId = promptList[0].id;
          const secondId = promptList.length > 1 ? promptList[1].id : promptList[0].id;
          setPromptAId(firstId);
          setPromptBId(secondId);
        }
      } catch (err) {
        if (active) {
          setError(err instanceof Error ? err.message : 'Unable to load prompts for comparison');
        }
      } finally {
        if (active) setLoadingInit(false);
      }
    };
    void init();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!promptAId) {
      setPromptADetail(null);
      setVersionAId('');
      return;
    }
    let active = true;
    fetchPromptDetail(promptAId)
      .then((detail) => {
        if (!active) return;
        setPromptADetail(detail);
        const preferred = detail.activeVersionId ?? detail.versions[0]?.id ?? '';
        setVersionAId(preferred);
      })
      .catch(() => {
        if (active) setPromptADetail(null);
      });
    return () => {
      active = false;
    };
  }, [promptAId]);

  useEffect(() => {
    if (!promptBId) {
      setPromptBDetail(null);
      setVersionBId('');
      return;
    }
    let active = true;
    fetchPromptDetail(promptBId)
      .then((detail) => {
        if (!active) return;
        setPromptBDetail(detail);
        let preferred = detail.activeVersionId ?? detail.versions[0]?.id ?? '';
        if (promptBId === promptAId && detail.versions.length > 1) {
          const alternate = detail.versions.find((v) => v.id !== versionAId);
          if (alternate) preferred = alternate.id;
        }
        setVersionBId(preferred);
      })
      .catch(() => {
        if (active) setPromptBDetail(null);
      });
    return () => {
      active = false;
    };
  }, [promptBId]);

  const selectedVersionA = useMemo(
    () => promptADetail?.versions.find((v) => v.id === versionAId) ?? null,
    [promptADetail, versionAId]
  );

  const selectedVersionB = useMemo(
    () => promptBDetail?.versions.find((v) => v.id === versionBId) ?? null,
    [promptBDetail, versionBId]
  );

  const sharedVariables = useMemo(() => {
    const seen = new Set();
    for (const v of selectedVersionA?.detectedVariables ?? []) seen.add(v);
    for (const v of selectedVersionB?.detectedVariables ?? []) seen.add(v);
    return Array.from(seen);
  }, [selectedVersionA, selectedVersionB]);

  const preflightTokensA = useMemo(() => {
    if (!selectedVersionA) return 0;
    const rendered = renderTemplatePreview(selectedVersionA.userTemplate, variables, taskInput);
    return estimateChatPromptTokensClient(selectedVersionA.systemPrompt ?? '', rendered);
  }, [selectedVersionA, variables, taskInput]);

  const preflightTokensB = useMemo(() => {
    if (!selectedVersionB) return 0;
    const rendered = renderTemplatePreview(selectedVersionB.userTemplate, variables, taskInput);
    return estimateChatPromptTokensClient(selectedVersionB.systemPrompt ?? '', rendered);
  }, [selectedVersionB, variables, taskInput]);

  const handleRunComparison = async (e) => {
    e.preventDefault();
    if (!versionAId || !versionBId) {
      setError('Select a version for both Side A and Side B.');
      return;
    }
    setRunning(true);
    setError(null);
    try {
      const parsedMaxTokens =
        maxTokensOverride.trim() !== '' && Number.isFinite(Number(maxTokensOverride))
          ? Number(maxTokensOverride)
          : undefined;
      const result = await runComparison({
        title: title.trim() || undefined,
        versionAId: Number(versionAId),
        versionBId: Number(versionBId),
        taskInput: taskInput.trim() || undefined,
        variables,
        sharedModelOverride: sharedModelOverride || undefined,
        modelAOverride: sharedModelOverride ? undefined : modelAOverride || undefined,
        modelBOverride: sharedModelOverride ? undefined : modelBOverride || undefined,
        temperatureOverride: parseTemperature(temperatureOverride, undefined),
        maxTokensOverride: parsedMaxTokens,
        simulateMissingUsageA,
        simulateMissingUsageB,
        autoEvaluate,
      });
      setActiveComparison(result);
      setSearchParams({ id: String(result.id) });
      await loadHistory();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Comparison failed');
    } finally {
      setRunning(false);
    }
  };

  const handleReEvaluate = async () => {
    if (!activeComparison) return;
    setEvaluating(true);
    setError(null);
    try {
      const updated = await evaluateComparison(activeComparison.id);
      setActiveComparison(updated);
      await loadHistory();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to evaluate comparison');
    } finally {
      setEvaluating(false);
    }
  };

  const handleManualWinner = async (side) => {
    if (!activeComparison) return;
    setError(null);
    try {
      const updated = await selectComparisonWinner(
        activeComparison.id,
        side,
        side === 'TIE' ? 'Marked as tie manually.' : `Marked ${side === 'SIDE_A' ? 'Prompt A' : 'Prompt B'} as winner manually.`
      );
      setActiveComparison(updated);
      await loadHistory();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save winner');
    }
  };

  const selectHistoryItem = (item) => {
    setActiveComparison(item);
    setSearchParams({ id: String(item.id) });
  };

  return (
    <div className="flex flex-1 flex-col overflow-y-auto">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800/80 bg-slate-900/40 px-6 py-4">
        <div>
          <h1 className="text-lg font-bold text-white">Prompt A/B Comparison</h1>
          <p className="text-xs text-slate-400">
            Execute two prompt versions on identical inputs, compare token costs side-by-side, and score outputs with the weighted rubric.
          </p>
        </div>
        <div className="inline-flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-950/70 px-3 py-1.5 text-xs text-slate-300">
          <Sparkles className="h-3.5 w-3.5 text-indigo-400" aria-hidden="true" />
          <span>Provider: {catalog?.activeProvider ?? 'mock'}</span>
        </div>
      </header>

      <div className="space-y-6 p-6">
        {error && (
          <div
            role="alert"
            className="rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-3 text-sm text-rose-200"
          >
            {error}
          </div>
        )}

        {/* Comparison Builder Form */}
        <form
          onSubmit={handleRunComparison}
          className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5 space-y-5"
        >
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <GitCompare className="h-4 w-4 text-indigo-400" aria-hidden="true" />
              <h2 className="text-sm font-semibold text-white">Configure A/B Run</h2>
            </div>

            <div className="w-full sm:w-80">
              <label htmlFor={titleInputId} className="sr-only">
                Comparison Title
              </label>
              <input
                id={titleInputId}
                type="text"
                maxLength={150}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Optional comparison title..."
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </div>

          {loadingInit ? (
            <p className="text-sm text-slate-400">Loading prompt catalog...</p>
          ) : (
            <div className="grid gap-4 lg:grid-cols-2">
              {/* Side A Selector */}
              <div className="rounded-xl border border-indigo-500/30 bg-slate-950/70 p-4 space-y-3">
                <div className="flex items-center justify-between">
                  <span className="rounded-full bg-indigo-500/20 px-2.5 py-0.5 text-xs font-semibold text-indigo-300">
                    Side A
                  </span>
                  <span className="font-mono text-xs text-amber-300">
                    ~{preflightTokensA} est. input tokens
                  </span>
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label htmlFor={promptASelectId} className="block text-xs font-medium text-slate-300">
                      Prompt A
                    </label>
                    <select
                      id={promptASelectId}
                      value={promptAId}
                      onChange={(e) => setPromptAId(e.target.value ? Number(e.target.value) : '')}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-sm text-white"
                    >
                      {prompts.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.title}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div>
                    <label htmlFor={versionASelectId} className="block text-xs font-medium text-slate-300">
                      Version A
                    </label>
                    <select
                      id={versionASelectId}
                      value={versionAId}
                      onChange={(e) => setVersionAId(e.target.value ? Number(e.target.value) : '')}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-sm text-white"
                    >
                      {(promptADetail?.versions ?? []).map((v) => (
                        <option key={v.id} value={v.id}>
                          v{v.versionNumber} {v.active ? '(Active)' : ''} — {v.modelName}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <label className="flex items-center gap-2 text-slate-400">
                    Model override:
                    <select
                      value={sharedModelOverride || modelAOverride}
                      disabled={Boolean(sharedModelOverride)}
                      onChange={(e) => setModelAOverride(e.target.value)}
                      title={
                        sharedModelOverride
                          ? 'Controlled by Shared Model Override below'
                          : 'Optional model override for Side A'
                      }
                      className="rounded-lg border border-slate-700 bg-slate-900 px-2 py-1 text-xs text-white disabled:opacity-60"
                    >
                      <option value="">Default ({selectedVersionA?.modelName ?? 'auto'})</option>
                      {models.map((m) => (
                        <option key={m.name} value={m.name}>
                          {m.displayName}
                        </option>
                      ))}
                    </select>
                  </label>

                  {catalog?.activeProvider === 'mock' && (
                    <label className="flex items-center gap-1.5 text-slate-400">
                      <input
                        type="checkbox"
                        checked={simulateMissingUsageA}
                        onChange={(e) => setSimulateMissingUsageA(e.target.checked)}
                        className="h-3.5 w-3.5 rounded border-slate-600"
                      />
                      Simulate missing usage
                    </label>
                  )}
                </div>
              </div>

              {/* Side B Selector */}
              <div className="rounded-xl border border-violet-500/30 bg-slate-950/70 p-4 space-y-3">
                <div className="flex items-center justify-between">
                  <span className="rounded-full bg-violet-500/20 px-2.5 py-0.5 text-xs font-semibold text-violet-300">
                    Side B
                  </span>
                  <span className="font-mono text-xs text-amber-300">
                    ~{preflightTokensB} est. input tokens
                  </span>
                </div>

                <div className="grid gap-3 sm:grid-cols-2">
                  <div>
                    <label htmlFor={promptBSelectId} className="block text-xs font-medium text-slate-300">
                      Prompt B
                    </label>
                    <select
                      id={promptBSelectId}
                      value={promptBId}
                      onChange={(e) => setPromptBId(e.target.value ? Number(e.target.value) : '')}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-sm text-white"
                    >
                      {prompts.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.title}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div>
                    <label htmlFor={versionBSelectId} className="block text-xs font-medium text-slate-300">
                      Version B
                    </label>
                    <select
                      id={versionBSelectId}
                      value={versionBId}
                      onChange={(e) => setVersionBId(e.target.value ? Number(e.target.value) : '')}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-900 px-3 py-2 text-sm text-white"
                    >
                      {(promptBDetail?.versions ?? []).map((v) => (
                        <option key={v.id} value={v.id}>
                          v{v.versionNumber} {v.active ? '(Active)' : ''} — {v.modelName}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <label className="flex items-center gap-2 text-slate-400">
                    Model override:
                    <select
                      value={sharedModelOverride || modelBOverride}
                      disabled={Boolean(sharedModelOverride)}
                      onChange={(e) => setModelBOverride(e.target.value)}
                      title={
                        sharedModelOverride
                          ? 'Controlled by Shared Model Override below'
                          : 'Optional model override for Side B'
                      }
                      className="rounded-lg border border-slate-700 bg-slate-900 px-2 py-1 text-xs text-white disabled:opacity-60"
                    >
                      <option value="">Default ({selectedVersionB?.modelName ?? 'auto'})</option>
                      {models.map((m) => (
                        <option key={m.name} value={m.name}>
                          {m.displayName}
                        </option>
                      ))}
                    </select>
                  </label>

                  {catalog?.activeProvider === 'mock' && (
                    <label className="flex items-center gap-1.5 text-slate-400">
                      <input
                        type="checkbox"
                        checked={simulateMissingUsageB}
                        onChange={(e) => setSimulateMissingUsageB(e.target.checked)}
                        className="h-3.5 w-3.5 rounded border-slate-600"
                      />
                      Simulate missing usage
                    </label>
                  )}
                </div>
              </div>
            </div>
          )}

          {/* Shared Variables, Task Input & Model Settings */}
          <div className="space-y-3 border-t border-slate-800/80 pt-4">
            <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-400">
              Shared Inputs &amp; Model Settings (Applied Identically to Side A and Side B)
            </h3>

            <div className="grid gap-3 sm:grid-cols-3">
              <div>
                <label
                  htmlFor={sharedModelSelectId}
                  className="block text-xs font-medium text-slate-300"
                >
                  Shared Model Override
                </label>
                <select
                  id={sharedModelSelectId}
                  value={sharedModelOverride}
                  onChange={(e) => setSharedModelOverride(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
                >
                  <option value="">Per-side / version default</option>
                  {models.map((m) => (
                    <option key={m.name} value={m.name}>
                      {m.displayName}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label
                  htmlFor={temperatureInputId}
                  className="block text-xs font-medium text-slate-300"
                >
                  Shared Temperature
                </label>
                <input
                  id={temperatureInputId}
                  type="number"
                  step={0.01}
                  min={0}
                  max={2}
                  value={temperatureOverride}
                  onChange={(e) => setTemperatureOverride(e.target.value)}
                  placeholder="Version default"
                  className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white placeholder-slate-500"
                />
              </div>

              <div>
                <label
                  htmlFor={maxTokensInputId}
                  className="block text-xs font-medium text-slate-300"
                >
                  Shared Max Tokens
                </label>
                <input
                  id={maxTokensInputId}
                  type="number"
                  step={1}
                  min={64}
                  max={32000}
                  value={maxTokensOverride}
                  onChange={(e) => setMaxTokensOverride(e.target.value)}
                  placeholder="Version default"
                  className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white placeholder-slate-500"
                />
              </div>
            </div>

            {sharedVariables.length > 0 && (
              <div className="grid gap-3 md:grid-cols-2">
                {sharedVariables.map((varName) => {
                  const isLong =
                    varName.toLowerCase().includes('code') ||
                    varName.toLowerCase().includes('task') ||
                    varName.toLowerCase().includes('context');
                  const fieldId = `cmp-var-${varName}`;
                  return (
                    <div key={varName} className={isLong ? 'md:col-span-2' : ''}>
                      <label htmlFor={fieldId} className="block text-xs font-medium text-slate-300">
                        Variable <span className="font-mono text-indigo-300">{`{{${varName}}}`}</span>
                      </label>
                      {isLong ? (
                        <textarea
                          id={fieldId}
                          rows={3}
                          value={variables[varName] ?? ''}
                          onChange={(e) =>
                            setVariables((prev) => ({ ...prev, [varName]: e.target.value }))
                          }
                          placeholder={`Shared ${varName}...`}
                          className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-xs text-white"
                        />
                      ) : (
                        <input
                          id={fieldId}
                          type="text"
                          value={variables[varName] ?? ''}
                          onChange={(e) =>
                            setVariables((prev) => ({ ...prev, [varName]: e.target.value }))
                          }
                          placeholder={`Shared ${varName}...`}
                          className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
                        />
                      )}
                    </div>
                  );
                })}
              </div>
            )}

            <div>
              <label htmlFor={taskInputId} className="block text-xs font-medium text-slate-300">
                Shared Task Input {sharedVariables.length > 0 ? '(optional fallback)' : ''}
              </label>
              <textarea
                id={taskInputId}
                rows={2}
                value={taskInput}
                onChange={(e) => setTaskInput(e.target.value)}
                placeholder="Paste software requirement, bug report, or code snippet to compare both versions..."
                className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-xs text-white"
              />
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-800/80 pt-3">
            <label className="flex items-center gap-2 text-xs text-slate-300">
              <input
                type="checkbox"
                checked={autoEvaluate}
                onChange={(e) => setAutoEvaluate(e.target.checked)}
                className="h-4 w-4 rounded border-slate-600 bg-slate-950"
              />
              Evaluate both outputs with rubric immediately (
              {catalog?.activeProvider === 'mock'
                ? 'Deterministic Rule-Based mode'
                : 'AI Judge mode'}
              )
            </label>

            <button
              type="submit"
              disabled={running || loadingInit}
              className="inline-flex items-center gap-2 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 px-5 py-2 text-sm font-semibold text-white shadow-lg shadow-indigo-500/20 transition hover:from-indigo-500 hover:to-violet-500 disabled:opacity-50"
            >
              <Play className="h-4 w-4" aria-hidden="true" />
              {running ? 'Running Comparison...' : 'Run A/B Comparison'}
            </button>
          </div>
        </form>

        {/* Active Side-by-Side Result */}
        {activeComparison && (
          <section className="space-y-4">
            {/* Status & Winner Strip */}
            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-4 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-base font-bold text-white">{activeComparison.title}</h2>
                    {activeComparison.status === 'PARTIAL_FAILURE' && (
                      <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2.5 py-0.5 text-xs font-semibold text-amber-300 ring-1 ring-amber-500/30">
                        <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
                        Partial Failure (Successful Output Retained)
                      </span>
                    )}
                    {activeComparison.status === 'COMPLETED' && (
                      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-300 ring-1 ring-emerald-500/30">
                        <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                        Completed
                      </span>
                    )}
                    {activeComparison.status === 'FAILED' && (
                      <span className="rounded-full bg-rose-500/15 px-2.5 py-0.5 text-xs font-semibold text-rose-300 ring-1 ring-rose-500/30">
                        Both Failed
                      </span>
                    )}
                  </div>
                  <p className="mt-1 inline-flex items-center gap-1 text-xs text-slate-400">
                    <Clock className="h-3.5 w-3.5" aria-hidden="true" />
                    {formatRelativeDate(activeComparison.createdAt)}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    disabled={evaluating}
                    onClick={handleReEvaluate}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-500/40 bg-indigo-500/10 px-3 py-1.5 text-xs font-semibold text-indigo-300 hover:bg-indigo-500/20 disabled:opacity-50"
                  >
                    <Award className="h-3.5 w-3.5" aria-hidden="true" />
                    {evaluating ? 'Evaluating...' : 'Evaluate Outputs'}
                  </button>
                  <button
                    type="button"
                    onClick={() => handleManualWinner('SIDE_A')}
                    className={`rounded-lg px-2.5 py-1 text-xs font-medium ring-1 ${
                      activeComparison.winnerSide === 'SIDE_A'
                        ? 'bg-indigo-600 text-white ring-indigo-500'
                        : 'bg-slate-800 text-slate-300 ring-slate-700 hover:bg-slate-700'
                    }`}
                  >
                    Pick A
                  </button>
                  <button
                    type="button"
                    onClick={() => handleManualWinner('TIE')}
                    className={`rounded-lg px-2.5 py-1 text-xs font-medium ring-1 ${
                      activeComparison.winnerSide === 'TIE'
                        ? 'bg-amber-600 text-white ring-amber-500'
                        : 'bg-slate-800 text-slate-300 ring-slate-700 hover:bg-slate-700'
                    }`}
                  >
                    Tie
                  </button>
                  <button
                    type="button"
                    onClick={() => handleManualWinner('SIDE_B')}
                    className={`rounded-lg px-2.5 py-1 text-xs font-medium ring-1 ${
                      activeComparison.winnerSide === 'SIDE_B'
                        ? 'bg-violet-600 text-white ring-violet-500'
                        : 'bg-slate-800 text-slate-300 ring-slate-700 hover:bg-slate-700'
                    }`}
                  >
                    Pick B
                  </button>
                </div>
              </div>

              {activeComparison.winnerReason && (
                <div className="flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-950/70 px-3.5 py-2 text-xs text-slate-200">
                  <Scale className="h-4 w-4 shrink-0 text-amber-400" aria-hidden="true" />
                  <span>
                    <strong className="text-white">
                      {activeComparison.winnerSide === 'SIDE_A'
                        ? 'Winner: Side A'
                        : activeComparison.winnerSide === 'SIDE_B'
                          ? 'Winner: Side B'
                          : activeComparison.winnerSide === 'TIE'
                            ? 'Result: Tie'
                            : 'Outcome'}
                    </strong>{' '}
                    — {activeComparison.winnerReason}
                  </span>
                </div>
              )}
            </div>

            {/* Side-by-Side Execution + Evaluation Panels */}
            <div className="grid gap-5 xl:grid-cols-2">
              {[
                {
                  side: 'SIDE_A',
                  label: 'Side A',
                  accent: 'border-indigo-500/40',
                  promptTitle: activeComparison.promptATitle,
                  versionNum: activeComparison.versionANumber,
                  exec: activeComparison.executionA,
                  evaluation: activeComparison.evaluationA,
                },
                {
                  side: 'SIDE_B',
                  label: 'Side B',
                  accent: 'border-violet-500/40',
                  promptTitle: activeComparison.promptBTitle,
                  versionNum: activeComparison.versionBNumber,
                  exec: activeComparison.executionB,
                  evaluation: activeComparison.evaluationB,
                },
              ].map((panel) => {
                const isWinner = activeComparison.winnerSide === panel.side;
                return (
                  <div
                    key={panel.side}
                    className={`flex flex-col gap-4 rounded-2xl border bg-slate-900/60 p-5 ${
                      isWinner ? 'border-emerald-500/60 ring-1 ring-emerald-500/30' : panel.accent
                    }`}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="text-xs font-bold uppercase tracking-wider text-slate-400">
                            {panel.label}
                          </span>
                          {isWinner && (
                            <span className="rounded-full bg-emerald-500/20 px-2 py-0.5 text-[11px] font-semibold text-emerald-300">
                              Winner
                            </span>
                          )}
                          {activeComparison.winnerSide === 'TIE' && (
                            <span className="rounded-full bg-amber-500/20 px-2 py-0.5 text-[11px] font-semibold text-amber-300">
                              Tied
                            </span>
                          )}
                        </div>
                        <h3 className="text-sm font-bold text-white">
                          {panel.promptTitle} (v{panel.versionNum})
                        </h3>
                      </div>

                      <span className="rounded-md bg-slate-800 px-2 py-0.5 font-mono text-xs text-slate-300">
                        {panel.exec.modelName} · {panel.exec.provider}
                      </span>
                    </div>

                    <TokenBadge
                      tokenSource={panel.exec.tokenSource}
                      effectiveInputTokens={panel.exec.effectiveInputTokens}
                      effectiveOutputTokens={panel.exec.effectiveOutputTokens}
                      estimatedInputTokens={panel.exec.estimatedInputTokens}
                      estimatedOutputTokens={panel.exec.estimatedOutputTokens}
                      actualInputTokens={panel.exec.actualInputTokens}
                      actualOutputTokens={panel.exec.actualOutputTokens}
                      estimatedCostUsd={panel.exec.estimatedCostUsd}
                      latencyMs={panel.exec.latencyMs}
                    />

                    {panel.exec.status === 'SUCCESS' && panel.exec.responseText ? (
                      <div className="rounded-xl border border-slate-800 bg-slate-950/75 p-4">
                        <ResponseViewer content={panel.exec.responseText} />
                      </div>
                    ) : (
                      <div
                        role="alert"
                        className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-4 text-sm text-rose-200"
                      >
                        <p className="font-semibold">Execution Failed</p>
                        <p className="mt-1 text-xs">
                          {panel.exec.errorMessage || 'Upstream provider error occurred.'}
                        </p>
                      </div>
                    )}

                    {panel.evaluation && (
                      <RubricScoreCard evaluation={panel.evaluation} title="Rubric Evaluation" />
                    )}
                  </div>
                );
              })}
            </div>
          </section>
        )}

        {/* Comparison History */}
        <section className="rounded-2xl border border-slate-800 bg-slate-900/50 p-5">
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-slate-400">
            <History className="h-3.5 w-3.5" aria-hidden="true" />
            Saved Comparison History ({history.length})
          </div>

          {history.length === 0 ? (
            <p className="mt-3 text-sm text-slate-400">
              No comparisons saved yet. Select two versions above and click &ldquo;Run A/B Comparison&rdquo;.
            </p>
          ) : (
            <ul className="mt-3 space-y-2">
              {history.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    onClick={() => selectHistoryItem(item)}
                    className={`flex w-full flex-wrap items-center justify-between gap-3 rounded-xl border px-4 py-2.5 text-left transition ${
                      activeComparison?.id === item.id
                        ? 'border-indigo-500/60 bg-indigo-500/10'
                        : 'border-slate-800 bg-slate-950/60 hover:border-slate-700'
                    }`}
                  >
                    <div>
                      <p className="text-sm font-semibold text-white">{item.title}</p>
                      <p className="text-xs text-slate-400">
                        {item.promptATitle} v{item.versionANumber} vs {item.promptBTitle} v
                        {item.versionBNumber} · {formatRelativeDate(item.createdAt)}
                      </p>
                    </div>
                    <div className="flex items-center gap-2 text-xs">
                      <span className="rounded-md bg-slate-800 px-2 py-0.5 font-mono text-slate-300">
                        {item.status}
                      </span>
                      {item.winnerSide && (
                        <span className="rounded-md bg-emerald-500/15 px-2 py-0.5 font-semibold text-emerald-300">
                          {item.winnerSide === 'TIE'
                            ? 'TIE'
                            : item.winnerSide === 'SIDE_A'
                              ? 'A Won'
                              : 'B Won'}
                        </span>
                      )}
                    </div>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}
