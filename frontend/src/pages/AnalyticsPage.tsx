import { useCallback, useEffect, useId, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  Award,
  Coins,
  GitCompare,
  RefreshCw,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import { fetchAnalyticsOverview } from '../api/analytics';
import type { AnalyticsOverview } from '../types/domain';
import { formatDurationMs, formatRelativeDate, formatUsd } from '../utils/formatters';

export function AnalyticsPage() {
  const [overview, setOverview] = useState<AnalyticsOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const modelTableCaptionId = useId();
  const perfTableCaptionId = useId();
  const compTableCaptionId = useId();

  const loadOverview = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAnalyticsOverview(20);
      setOverview(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load analytics');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadOverview();
  }, [loadOverview]);

  return (
    <div className="flex flex-1 flex-col overflow-y-auto">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800/80 bg-slate-900/40 px-6 py-4">
        <div>
          <h1 className="text-lg font-bold text-white">Comparison & Token Analytics</h1>
          <p className="text-xs text-slate-400">
            Real persisted metrics from MySQL executions, A/B comparisons, and rubric evaluations.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void loadOverview()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-xs font-semibold text-slate-200 transition hover:bg-slate-700 disabled:opacity-50"
        >
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
          Refresh
        </button>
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

        {loading && !overview ? (
          <p className="text-sm text-slate-400">Loading analytics...</p>
        ) : overview ? (
          <>
            {/* Top KPI Cards */}
            <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4">
                <div className="flex items-center justify-between text-xs text-slate-400">
                  <span>Total Prompt Executions</span>
                  <Activity className="h-4 w-4 text-indigo-400" aria-hidden="true" />
                </div>
                <p className="mt-2 text-2xl font-bold text-white">
                  {overview.totalExecutions.toLocaleString()}
                </p>
                <p className="mt-1 text-xs text-slate-400">
                  {overview.successfulExecutions} succeeded · {overview.failedExecutions} failed
                </p>
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4">
                <div className="flex items-center justify-between text-xs text-slate-400">
                  <span>Total Comparisons</span>
                  <GitCompare className="h-4 w-4 text-violet-400" aria-hidden="true" />
                </div>
                <p className="mt-2 text-2xl font-bold text-white">
                  {overview.totalComparisons.toLocaleString()}
                </p>
                <p className="mt-1 text-xs text-slate-400">
                  {overview.completedComparisons} completed · {overview.partialFailureComparisons} partial failures
                </p>
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4">
                <div className="flex items-center justify-between text-xs text-slate-400">
                  <span>Average Evaluation Score</span>
                  <Award className="h-4 w-4 text-emerald-400" aria-hidden="true" />
                </div>
                <p className="mt-2 text-2xl font-bold text-white">
                  {overview.totalEvaluations > 0
                    ? `${Number(overview.averageEvaluationScore).toFixed(2)} / 100`
                    : '—'}
                </p>
                <p className="mt-1 text-xs text-slate-400">
                  {overview.aiJudgeEvaluations} AI judge · {overview.deterministicRuleEvaluations} rule-based
                </p>
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/60 p-4">
                <div className="flex items-center justify-between text-xs text-slate-400">
                  <span>Estimated Total Cost</span>
                  <Coins className="h-4 w-4 text-amber-400" aria-hidden="true" />
                </div>
                <p className="mt-2 font-mono text-2xl font-bold text-white">
                  {formatUsd(overview.totalEstimatedCostUsd)}
                </p>
                <p className="mt-1 text-xs text-slate-400">
                  Across {overview.totalExecutions} recorded LLM runs
                </p>
              </div>
            </section>

            {/* Separated Actual vs Estimated Token Usage */}
            <section className="grid gap-4 lg:grid-cols-2">
              <div className="rounded-2xl border border-emerald-500/30 bg-emerald-500/5 p-5">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2 text-sm font-semibold text-emerald-300">
                    <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                    Actual Token Usage (Provider-Reported)
                  </div>
                  <span className="font-mono text-xs text-emerald-200">
                    {overview.actualExecutionCount} runs
                  </span>
                </div>
                <p className="mt-3 font-mono text-3xl font-bold text-white">
                  {overview.actualTotalTokens.toLocaleString()}
                </p>
                <p className="mt-1 font-mono text-xs text-slate-300">
                  {overview.actualInputTokens.toLocaleString()} input +{' '}
                  {overview.actualOutputTokens.toLocaleString()} output tokens
                </p>
              </div>

              <div className="rounded-2xl border border-amber-500/30 bg-amber-500/5 p-5">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2 text-sm font-semibold text-amber-300">
                    <Sparkles className="h-4 w-4" aria-hidden="true" />
                    Estimated Token Usage (Fallback / No Usage Metadata)
                  </div>
                  <span className="font-mono text-xs text-amber-200">
                    {overview.estimatedExecutionCount} runs
                  </span>
                </div>
                <p className="mt-3 font-mono text-3xl font-bold text-white">
                  ~{overview.estimatedTotalTokens.toLocaleString()}
                </p>
                <p className="mt-1 font-mono text-xs text-slate-300">
                  ~{overview.estimatedInputTokens.toLocaleString()} input + ~
                  {overview.estimatedOutputTokens.toLocaleString()} output tokens
                </p>
              </div>
            </section>

            {/* Prompt Comparison Performance */}
            <section className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5 space-y-3">
              <h2 id={perfTableCaptionId} className="text-sm font-semibold text-white">
                Prompt Comparison Performance
              </h2>
              {overview.promptPerformance.length === 0 ? (
                <p className="text-sm text-slate-400">
                  No comparison runs recorded yet. Run an A/B comparison on `/compare` to see win rates and score averages.
                </p>
              ) : (
                <div
                  tabIndex={0}
                  role="region"
                  aria-labelledby={perfTableCaptionId}
                  className="table-wrapper stack-narrow"
                >
                  <table className="text-left text-xs">
                    <caption className="sr-only">Prompt comparison performance</caption>
                    <thead className="bg-slate-950 text-[11px] uppercase tracking-wider text-slate-400">
                      <tr>
                        <th scope="col" className="px-3 py-2.5">Prompt</th>
                        <th scope="col" className="px-3 py-2.5">Runs</th>
                        <th scope="col" className="px-3 py-2.5">W / L / T</th>
                        <th scope="col" className="px-3 py-2.5">Avg Score</th>
                        <th scope="col" className="px-3 py-2.5">Avg Tokens</th>
                        <th scope="col" className="px-3 py-2.5">Avg Cost</th>
                        <th scope="col" className="px-3 py-2.5">Avg Latency</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/70">
                      {overview.promptPerformance.map((row) => (
                        <tr key={row.promptTitle} className="hover:bg-slate-800/30">
                          <th scope="row" className="px-3 py-2.5 font-semibold text-white">
                            {row.promptTitle}
                          </th>
                          <td data-label="Runs" className="px-3 py-2.5 font-mono text-slate-200">
                            {row.appearances}
                          </td>
                          <td data-label="W / L / T" className="px-3 py-2.5 font-mono text-slate-200">
                            <span className="text-emerald-300">{row.wins}</span> /{' '}
                            <span className="text-rose-300">{row.losses}</span> /{' '}
                            <span className="text-amber-300">{row.ties}</span>
                          </td>
                          <td data-label="Avg Score" className="px-3 py-2.5 font-mono text-indigo-300">
                            {row.averageScore != null ? `${Number(row.averageScore).toFixed(2)}/100` : '—'}
                          </td>
                          <td data-label="Avg Tokens" className="px-3 py-2.5 font-mono text-slate-300">
                            {row.averageTokensPerRun.toLocaleString()}
                          </td>
                          <td data-label="Avg Cost" className="px-3 py-2.5 font-mono text-slate-300">
                            {formatUsd(row.averageCostUsd)}
                          </td>
                          <td data-label="Avg Latency" className="px-3 py-2.5 font-mono text-slate-300">
                            {formatDurationMs(row.averageLatencyMs)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {/* Model Usage Breakdown */}
            <section className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5 space-y-3">
              <h2 id={modelTableCaptionId} className="text-sm font-semibold text-white">
                Usage by Model
              </h2>
              {overview.modelBreakdown.length === 0 ? (
                <p className="text-sm text-slate-400">No model executions recorded yet.</p>
              ) : (
                <div
                  tabIndex={0}
                  role="region"
                  aria-labelledby={modelTableCaptionId}
                  className="table-wrapper stack-narrow"
                >
                  <table className="text-left text-xs">
                    <caption className="sr-only">Token and cost breakdown by model</caption>
                    <thead className="bg-slate-950 text-[11px] uppercase tracking-wider text-slate-400">
                      <tr>
                        <th scope="col" className="px-3 py-2.5">Model</th>
                        <th scope="col" className="px-3 py-2.5">Executions</th>
                        <th scope="col" className="px-3 py-2.5">Actual Tokens</th>
                        <th scope="col" className="px-3 py-2.5">Estimated Tokens</th>
                        <th scope="col" className="px-3 py-2.5">Estimated Cost</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/70">
                      {overview.modelBreakdown.map((item) => (
                        <tr key={item.modelName} className="hover:bg-slate-800/30">
                          <th scope="row" className="px-3 py-2.5 font-mono font-semibold text-white">
                            {item.modelName}
                          </th>
                          <td data-label="Executions" className="px-3 py-2.5 font-mono text-slate-200">
                            {item.executions}
                          </td>
                          <td data-label="Actual Tokens" className="px-3 py-2.5 font-mono text-emerald-300">
                            {item.actualTokens.toLocaleString()}
                          </td>
                          <td data-label="Estimated Tokens" className="px-3 py-2.5 font-mono text-amber-300">
                            ~{item.estimatedTokens.toLocaleString()}
                          </td>
                          <td data-label="Estimated Cost" className="px-3 py-2.5 font-mono text-slate-200">
                            {formatUsd(item.estimatedCostUsd)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {/* Historical Comparison Records */}
            <section className="rounded-2xl border border-slate-800 bg-slate-900/60 p-5 space-y-3">
              <h2 id={compTableCaptionId} className="text-sm font-semibold text-white">
                Historical Comparison Records
              </h2>
              {overview.recentComparisons.length === 0 ? (
                <p className="text-sm text-slate-400">No historical comparison records yet.</p>
              ) : (
                <div
                  tabIndex={0}
                  role="region"
                  aria-labelledby={compTableCaptionId}
                  className="table-wrapper stack-narrow"
                >
                  <table className="text-left text-xs">
                    <caption className="sr-only">Historical comparison records</caption>
                    <thead className="bg-slate-950 text-[11px] uppercase tracking-wider text-slate-400">
                      <tr>
                        <th scope="col" className="px-3 py-2.5">Comparison</th>
                        <th scope="col" className="px-3 py-2.5">Score A vs B</th>
                        <th scope="col" className="px-3 py-2.5">Status</th>
                        <th scope="col" className="px-3 py-2.5">Winner</th>
                        <th scope="col" className="px-3 py-2.5">Recorded</th>
                        <th scope="col" className="px-3 py-2.5">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/70">
                      {overview.recentComparisons.map((c) => (
                        <tr key={c.id} className="hover:bg-slate-800/30">
                          <th scope="row" className="px-3 py-2.5 font-semibold text-white">
                            {c.title}
                          </th>
                          <td data-label="Score A vs B" className="px-3 py-2.5 font-mono text-slate-200">
                            {c.evaluationA ? Number(c.evaluationA.overallScore).toFixed(1) : '—'} vs{' '}
                            {c.evaluationB ? Number(c.evaluationB.overallScore).toFixed(1) : '—'}
                          </td>
                          <td data-label="Status" className="px-3 py-2.5 font-mono text-slate-300">
                            {c.status}
                          </td>
                          <td data-label="Winner" className="px-3 py-2.5 font-semibold text-emerald-300">
                            {c.winnerSide ?? '—'}
                          </td>
                          <td data-label="Recorded" className="px-3 py-2.5 text-slate-400">
                            {formatRelativeDate(c.createdAt)}
                          </td>
                          <td data-label="Action" className="px-3 py-2.5">
                            <Link
                              to={`/compare?id=${c.id}`}
                              className="font-semibold text-indigo-300 hover:text-indigo-200"
                            >
                              Open
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </>
        ) : null}
      </div>
    </div>
  );
}
