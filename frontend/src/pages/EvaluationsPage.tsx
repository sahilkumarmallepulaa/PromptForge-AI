import { useCallback, useEffect, useId, useState } from 'react';
import { Award, Play } from 'lucide-react';
import { fetchRecentExecutions } from '../api/analytics';
import { evaluateExecution, fetchEvaluations } from '../api/evaluations';
import { RubricScoreCard } from '../components/evaluation/RubricScoreCard';
import type { EvaluationMode, EvaluationResult, ExecutionResult, ModelCatalog } from '../types/domain';
import { formatRelativeDate } from '../utils/formatters';

interface EvaluationsPageProps {
  catalog: ModelCatalog | null;
}

export function EvaluationsPage({ catalog }: EvaluationsPageProps) {
  const [evaluations, setEvaluations] = useState<EvaluationResult[]>([]);
  const [executions, setExecutions] = useState<ExecutionResult[]>([]);
  const [selectedExecutionId, setSelectedExecutionId] = useState<number | ''>('');
  const [modeFilter, setModeFilter] = useState<EvaluationMode | 'ALL'>('ALL');
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const execSelectId = useId();

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [evalList, execList] = await Promise.all([
        fetchEvaluations(undefined, 30),
        fetchRecentExecutions(30),
      ]);
      setEvaluations(evalList);
      const successfulExecs = execList.filter((e) => e.status === 'SUCCESS');
      setExecutions(successfulExecs);
      setSelectedExecutionId((prev) => prev || successfulExecs[0]?.id || '');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load evaluations');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleEvaluate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedExecutionId) return;
    setRunning(true);
    setError(null);
    try {
      await evaluateExecution(Number(selectedExecutionId));
      await loadData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to evaluate execution');
    } finally {
      setRunning(false);
    }
  };

  const filtered = evaluations.filter((ev) =>
    modeFilter === 'ALL' ? true : ev.evaluationMode === modeFilter
  );

  return (
    <div className="flex flex-1 flex-col overflow-y-auto">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800/80 bg-slate-900/40 px-6 py-4">
        <div>
          <h1 className="text-lg font-bold text-white">Evaluation Engine & Rubric History</h1>
          <p className="text-xs text-slate-400">
            Rubric: 35% Correctness, 25% Completeness, 20% Adherence, 20% Clarity (
            {catalog?.activeProvider === 'mock'
              ? 'Deterministic Rule-Based mode active'
              : 'Live AI Judge mode active'}
            ).
          </p>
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

        <form
          onSubmit={handleEvaluate}
          className="flex flex-wrap items-end gap-4 rounded-2xl border border-slate-800 bg-slate-900/60 p-4"
        >
          <div className="min-w-[280px] flex-1">
            <label htmlFor={execSelectId} className="block text-xs font-medium text-slate-300">
              Select Stored Execution to Evaluate
            </label>
            <select
              id={execSelectId}
              value={selectedExecutionId}
              onChange={(e) =>
                setSelectedExecutionId(e.target.value ? Number(e.target.value) : '')
              }
              className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white"
            >
              {executions.length === 0 ? (
                <option value="">No successful executions found yet</option>
              ) : (
                executions.map((ex) => (
                  <option key={ex.id} value={ex.id}>
                    #{ex.id} · {ex.promptTitle ?? 'Prompt'} v{ex.versionNumber ?? '?'} ·{' '}
                    {ex.modelName} ({formatRelativeDate(ex.createdAt)})
                  </option>
                ))
              )}
            </select>
          </div>

          <button
            type="submit"
            disabled={running || !selectedExecutionId}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
          >
            <Play className="h-4 w-4" aria-hidden="true" />
            {running ? 'Evaluating...' : 'Run Rubric Evaluation'}
          </button>
        </form>

        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-slate-400">
            <Award className="h-4 w-4 text-indigo-400" aria-hidden="true" />
            Persisted Evaluations ({filtered.length})
          </div>

          <div className="flex items-center gap-2 text-xs">
            {(['ALL', 'AI_LLM_JUDGE', 'DETERMINISTIC_RULE_BASED'] as const).map((mode) => (
              <button
                key={mode}
                type="button"
                onClick={() => setModeFilter(mode)}
                className={`rounded-lg px-2.5 py-1 font-medium ring-1 ${
                  modeFilter === mode
                    ? 'bg-indigo-600 text-white ring-indigo-500'
                    : 'bg-slate-900 text-slate-300 ring-slate-800 hover:bg-slate-800'
                }`}
              >
                {mode === 'ALL'
                  ? 'All Modes'
                  : mode === 'AI_LLM_JUDGE'
                    ? 'AI Judge'
                    : 'Rule-Based'}
              </button>
            ))}
          </div>
        </div>

        {loading ? (
          <p className="text-sm text-slate-400">Loading evaluations...</p>
        ) : filtered.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-slate-800 p-8 text-center text-sm text-slate-400">
            No evaluations match the selected filter yet. Run a prompt or A/B comparison first.
          </div>
        ) : (
          <div className="grid gap-4 lg:grid-cols-2">
            {filtered.map((ev) => (
              <RubricScoreCard
                key={ev.id}
                evaluation={ev}
                title={`Eval #${ev.id} (Execution #${ev.targetExecutionId}${ev.comparisonId ? ` · Comparison #${ev.comparisonId}` : ''})`}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
