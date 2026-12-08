import type { ReactNode } from 'react';
import { NavLink } from 'react-router-dom';
import {
  Activity,
  Award,
  BookMarked,
  GitCompare,
  Layers,
  ListChecks,
  Sparkles,
} from 'lucide-react';
import type { ModelCatalog } from '../../types/domain';

interface AppShellProps {
  catalog: ModelCatalog | null;
  children: ReactNode;
}

const NAV_ITEMS = [
  { to: '/', label: 'Prompt Library', icon: BookMarked, badge: 'MVP' },
  { to: '/compare', label: 'Compare Prompts', icon: GitCompare, badge: 'Day 2' },
  { to: '/evaluations', label: 'AI Evaluations', icon: Award, badge: 'Day 2' },
  { to: '/analytics', label: 'Token Analytics', icon: Activity, badge: 'Day 3' },
  { to: '/tasks', label: 'Task Breakdown', icon: ListChecks, badge: 'Deferred' },
];

export function AppShell({ catalog, children }: AppShellProps) {
  const isMock = !catalog || catalog.activeProvider === 'mock';

  return (
    <div className="flex min-h-screen bg-slate-950 text-slate-100">
      <aside className="flex w-64 shrink-0 flex-col border-r border-slate-800/80 bg-slate-900/60">
        <div className="flex items-center gap-2.5 border-b border-slate-800/80 px-5 py-4">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-500 to-violet-600 shadow-lg shadow-indigo-500/20">
            <Layers className="h-5 w-5 text-white" aria-hidden="true" />
          </div>
          <div>
            <p className="text-sm font-bold tracking-tight text-white">PromptForge AI</p>
            <p className="text-xs text-slate-400">Prompt Optimization Studio</p>
          </div>
        </div>

        <nav aria-label="Primary" className="flex-1 space-y-1 p-3">
          {NAV_ITEMS.map(({ to, label, icon: Icon, badge }) => (
            <NavLink
              key={to}
              to={to}
              end={to === '/'}
              className={({ isActive }) =>
                `flex items-center justify-between rounded-xl px-3 py-2.5 text-sm font-medium transition ${
                  isActive
                    ? 'bg-indigo-500/15 text-indigo-300 ring-1 ring-indigo-500/30'
                    : 'text-slate-300 hover:bg-slate-800/70 hover:text-white'
                }`
              }
            >
              <span className="flex items-center gap-2.5">
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{label}</span>
              </span>
              <span
                className={`rounded-full px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide ${
                  badge === 'MVP'
                    ? 'bg-emerald-500/15 text-emerald-300'
                    : 'bg-slate-800 text-slate-400'
                }`}
              >
                {badge}
              </span>
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-slate-800/80 p-4">
          <div className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
            <div className="flex items-center gap-2 text-xs font-semibold text-slate-200">
              <Sparkles
                className={`h-3.5 w-3.5 ${isMock ? 'text-amber-400' : 'text-emerald-400'}`}
                aria-hidden="true"
              />
              <span>{isMock ? 'Mock LLM Mode' : 'Live OpenAI-Compatible'}</span>
            </div>
            <p className="mt-1 text-xs text-slate-400">
              Default model:{' '}
              <span className="font-mono text-slate-200">
                {catalog?.defaultModel ?? 'gpt-4o-mini'}
              </span>
            </p>
          </div>
        </div>
      </aside>

      <main className="flex min-w-0 flex-1 flex-col">{children}</main>
    </div>
  );
}
