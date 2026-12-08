import { Link } from 'react-router-dom';
import { ArrowLeft, CalendarClock } from 'lucide-react';

interface ComingSoonPageProps {
  title: string;
  milestone: string;
  description: string;
}

export function ComingSoonPage({ title, milestone, description }: ComingSoonPageProps) {
  return (
    <div className="flex flex-1 flex-col items-center justify-center p-8 text-center">
      <div className="max-w-md rounded-2xl border border-slate-800 bg-slate-900/70 p-8 shadow-xl">
        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-indigo-500/15 text-indigo-300">
          <CalendarClock className="h-6 w-6" aria-hidden="true" />
        </div>
        <span className="mt-4 inline-block rounded-full bg-slate-800 px-3 py-0.5 text-xs font-semibold uppercase tracking-wide text-indigo-300">
          Scheduled: {milestone}
        </span>
        <h1 className="mt-3 text-xl font-bold text-white">{title}</h1>
        <p className="mt-2 text-sm leading-relaxed text-slate-400">{description}</p>
        <Link
          to="/"
          className="mt-6 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-500"
        >
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Back to Prompt Library
        </Link>
      </div>
    </div>
  );
}
