import { ShieldCheck, Sparkles } from 'lucide-react';
import type { TokenSource } from '../../types/domain';
import { formatDurationMs, formatUsd } from '../../utils/formatters';

interface TokenBadgeProps {
  tokenSource: TokenSource;
  effectiveInputTokens: number;
  effectiveOutputTokens: number;
  estimatedInputTokens: number;
  estimatedOutputTokens: number;
  actualInputTokens: number | null;
  actualOutputTokens: number | null;
  estimatedCostUsd: number;
  latencyMs?: number | null;
  compact?: boolean;
}

export function TokenBadge({
  tokenSource,
  effectiveInputTokens,
  effectiveOutputTokens,
  estimatedInputTokens,
  estimatedOutputTokens,
  actualInputTokens,
  actualOutputTokens,
  estimatedCostUsd,
  latencyMs,
  compact = false,
}: TokenBadgeProps) {
  const isActual = tokenSource === 'ACTUAL';
  const prefix = isActual ? '' : '~';
  const totalTokens = effectiveInputTokens + effectiveOutputTokens;

  return (
    <div className="flex flex-wrap items-center gap-2 text-xs">
      <span
        className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 font-medium ring-1 ${
          isActual
            ? 'bg-emerald-500/10 text-emerald-300 ring-emerald-500/30'
            : 'bg-amber-500/10 text-amber-300 ring-amber-500/30'
        }`}
        title={
          isActual
            ? 'Actual input/output tokens reported by the LLM provider'
            : 'Estimated locally because provider usage metadata was unavailable'
        }
      >
        {isActual ? <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" /> : <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />}
        {isActual ? 'ACTUAL USAGE' : 'ESTIMATED USAGE'}
      </span>

      <span className="rounded-md bg-slate-800/90 px-2 py-0.5 font-mono text-slate-200 ring-1 ring-slate-700">
        {prefix}
        {effectiveInputTokens.toLocaleString()} in / {prefix}
        {effectiveOutputTokens.toLocaleString()} out ({prefix}
        {totalTokens.toLocaleString()} total)
      </span>

      <span className="rounded-md bg-indigo-500/10 px-2 py-0.5 font-mono text-indigo-300 ring-1 ring-indigo-500/30">
        {formatUsd(estimatedCostUsd)} est.
      </span>

      {latencyMs != null && (
        <span className="text-slate-400">{formatDurationMs(latencyMs)}</span>
      )}

      {!compact && isActual && (
        <span className="text-slate-400">
          (pre-call est: ~{estimatedInputTokens} in / ~{estimatedOutputTokens} out; provider:{' '}
          {actualInputTokens ?? '—'} in / {actualOutputTokens ?? '—'} out)
        </span>
      )}
    </div>
  );
}
