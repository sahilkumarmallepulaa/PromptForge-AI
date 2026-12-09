import { Bot, Calculator } from 'lucide-react';
import type { EvaluationResult } from '../../types/domain';
import { formatUsd } from '../../utils/formatters';

interface RubricScoreCardProps {
  evaluation: EvaluationResult;
  title?: string;
}

const RUBRIC_ROWS: {
  key: 'correctnessScore' | 'completenessScore' | 'adherenceScore' | 'clarityScore';
  label: string;
  weight: string;
}[] = [
  { key: 'correctnessScore', label: 'Correctness & Technical Accuracy', weight: '35%' },
  { key: 'completenessScore', label: 'Completeness & Edge Cases', weight: '25%' },
  { key: 'adherenceScore', label: 'Instruction & Format Adherence', weight: '20%' },
  { key: 'clarityScore', label: 'Clarity & Conciseness', weight: '20%' },
];

export function RubricScoreCard({ evaluation, title }: RubricScoreCardProps) {
  const isAiJudge = evaluation.evaluationMode === 'AI_LLM_JUDGE';

  return (
    <div className="rounded-xl border border-slate-800 bg-slate-950/75 p-4 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2">
          {title && <span className="text-xs font-semibold text-white">{title}</span>}
          <span
            className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-semibold ring-1 ${
              isAiJudge
                ? 'bg-violet-500/15 text-violet-300 ring-violet-500/30'
                : 'bg-sky-500/15 text-sky-300 ring-sky-500/30'
            }`}
          >
            {isAiJudge ? (
              <Bot className="h-3 w-3" aria-hidden="true" />
            ) : (
              <Calculator className="h-3 w-3" aria-hidden="true" />
            )}
            {isAiJudge ? 'AI Judge Evaluation' : 'Rule-Based Evaluation (Deterministic)'}
          </span>
        </div>

        <div className="flex items-baseline gap-1 font-mono">
          <span className="text-lg font-bold text-white">
            {Number(evaluation.overallScore).toFixed(2)}
          </span>
          <span className="text-xs text-slate-400">/ 100</span>
        </div>
      </div>

      <div className="space-y-2">
        {RUBRIC_ROWS.map((row) => {
          const score = evaluation[row.key];
          const pct = Math.max(0, Math.min(100, (score / 5) * 100));
          return (
            <div key={row.key} className="space-y-1">
              <div className="flex items-center justify-between text-xs">
                <span className="text-slate-300">
                  {row.label} <span className="text-slate-500">({row.weight})</span>
                </span>
                <span className="font-mono font-semibold text-white">{score} / 5</span>
              </div>
              <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-800">
                <div
                  className="h-full rounded-full bg-gradient-to-r from-indigo-500 to-violet-500"
                  style={{ width: `${pct}%` }}
                />
              </div>
            </div>
          );
        })}
      </div>

      <div className="space-y-1.5 border-t border-slate-800/80 pt-2.5 text-xs">
        {evaluation.strengths && (
          <p className="text-slate-300">
            <span className="font-semibold text-emerald-300">Strengths: </span>
            {evaluation.strengths}
          </p>
        )}
        {evaluation.weaknesses && (
          <p className="text-slate-300">
            <span className="font-semibold text-amber-300">Weaknesses: </span>
            {evaluation.weaknesses}
          </p>
        )}
        {evaluation.improvementSuggestions && (
          <p className="text-slate-300">
            <span className="font-semibold text-indigo-300">Suggestions: </span>
            {evaluation.improvementSuggestions}
          </p>
        )}
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-400">
        <span>
          Evaluator: <span className="font-mono text-slate-300">{evaluation.evaluatorModel}</span>
        </span>
        {isAiJudge && evaluation.judgeTokens != null && (
          <span className="font-mono">
            Judge overhead: {evaluation.judgeTokens} tokens ({evaluation.judgeTokenSource}) ·{' '}
            {formatUsd(evaluation.judgeEstimatedCostUsd)}
          </span>
        )}
      </div>
    </div>
  );
}
