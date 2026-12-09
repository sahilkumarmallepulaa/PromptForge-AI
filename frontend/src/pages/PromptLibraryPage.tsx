import { useCallback, useEffect, useId, useRef, useState } from 'react';
import { BookOpen, Plus, Search } from 'lucide-react';
import {
  activatePromptVersion,
  createPrompt,
  createPromptVersion,
  deletePrompt,
  fetchPromptDetail,
  fetchPromptExecutions,
  fetchPrompts,
  runPromptVersion,
  updatePrompt,
} from '../api/prompts';
import { ConfirmDialog } from '../components/common/ConfirmDialog';
import { PromptFormModal } from '../components/prompts/PromptFormModal';
import { PromptPlayground } from '../components/prompts/PromptPlayground';
import type {
  CreatePromptPayload,
  CreateVersionPayload,
  ExecutionResult,
  ModelCatalog,
  PromptCategory,
  PromptDetail,
  PromptSummary,
  RunPromptPayload,
  UpdatePromptPayload,
} from '../types/domain';
import { PROMPT_CATEGORIES, formatCategoryLabel } from '../utils/formatters';

interface PromptLibraryPageProps {
  catalog: ModelCatalog | null;
}

export function PromptLibraryPage({ catalog }: PromptLibraryPageProps) {
  const [prompts, setPrompts] = useState<PromptSummary[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [selectedDetail, setSelectedDetail] = useState<PromptDetail | null>(null);
  const [executions, setExecutions] = useState<ExecutionResult[]>([]);

  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<PromptCategory | ''>('');
  const [showArchived, setShowArchived] = useState(false);

  const [loadingList, setLoadingList] = useState(true);
  const [listError, setListError] = useState<string | null>(null);

  const [modalMode, setModalMode] = useState<'create' | 'edit' | null>(null);
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);

  const searchInputId = useId();
  const categorySelectId = useId();
  const listRequestSeqRef = useRef(0);
  const detailRequestSeqRef = useRef(0);
  const detailAbortRef = useRef<AbortController | null>(null);

  const loadPrompts = useCallback(async () => {
    const reqSeq = ++listRequestSeqRef.current;
    setLoadingList(true);
    setListError(null);
    try {
      const data = await fetchPrompts({
        search,
        category: categoryFilter,
        archived: showArchived ? undefined : false,
      });
      if (reqSeq !== listRequestSeqRef.current) return;
      setPrompts(data);
      setSelectedId((prev) => {
        if (prev && data.some((p) => p.id === prev)) return prev;
        return data[0]?.id ?? null;
      });
    } catch (err) {
      if (reqSeq !== listRequestSeqRef.current) return;
      setListError(err instanceof Error ? err.message : 'Unable to load prompts from backend');
    } finally {
      if (reqSeq === listRequestSeqRef.current) {
        setLoadingList(false);
      }
    }
  }, [search, categoryFilter, showArchived]);

  useEffect(() => {
    const timer = setTimeout(() => {
      void loadPrompts();
    }, 150);
    return () => clearTimeout(timer);
  }, [loadPrompts]);

  const loadSelectedPrompt = useCallback(async (promptId: number) => {
    detailAbortRef.current?.abort();
    const controller = new AbortController();
    detailAbortRef.current = controller;
    const reqSeq = ++detailRequestSeqRef.current;

    try {
      const [detail, execList] = await Promise.all([
        fetchPromptDetail(promptId, controller.signal),
        fetchPromptExecutions(promptId, 15, controller.signal),
      ]);
      if (reqSeq !== detailRequestSeqRef.current || controller.signal.aborted) {
        return;
      }
      setSelectedDetail(detail);
      setExecutions(execList);
    } catch (err) {
      if (
        reqSeq !== detailRequestSeqRef.current ||
        controller.signal.aborted ||
        (err instanceof DOMException && err.name === 'AbortError')
      ) {
        return;
      }
      setListError(err instanceof Error ? err.message : 'Unable to load prompt details');
    }
  }, []);

  useEffect(() => {
    if (selectedId == null) {
      detailAbortRef.current?.abort();
      detailRequestSeqRef.current++;
      setSelectedDetail(null);
      setExecutions([]);
      return;
    }
    setSelectedDetail(null);
    setExecutions([]);
    void loadSelectedPrompt(selectedId);
    return () => {
      detailAbortRef.current?.abort();
    };
  }, [selectedId, loadSelectedPrompt]);

  const handleCreate = async (payload: CreatePromptPayload) => {
    const created = await createPrompt(payload);
    await loadPrompts();
    setSelectedId(created.id);
    setSelectedDetail(created);
    setExecutions([]);
  };

  const handleUpdate = async (id: number, payload: UpdatePromptPayload) => {
    const updated = await updatePrompt(id, payload);
    setSelectedDetail(updated);
    await loadPrompts();
  };

  const handleDelete = async () => {
    if (!selectedDetail) return;
    setDeleting(true);
    try {
      await deletePrompt(selectedDetail.id);
      setConfirmDeleteOpen(false);
      setSelectedDetail(null);
      setSelectedId(null);
      await loadPrompts();
    } catch (err) {
      setListError(err instanceof Error ? err.message : 'Failed to delete prompt');
    } finally {
      setDeleting(false);
    }
  };

  const handleCreateVersion = async (promptId: number, payload: CreateVersionPayload) => {
    const version = await createPromptVersion(promptId, payload);
    await Promise.all([loadSelectedPrompt(promptId), loadPrompts()]);
    return version;
  };

  const handleActivateVersion = async (promptId: number, versionId: number) => {
    const detail = await activatePromptVersion(promptId, versionId);
    setSelectedDetail(detail);
    await loadPrompts();
  };

  const handleRunVersion = async (
    promptId: number,
    versionId: number,
    payload: RunPromptPayload
  ) => {
    const result = await runPromptVersion(promptId, versionId, payload);
    const updatedExecs = await fetchPromptExecutions(promptId, 15);
    setExecutions(updatedExecs);
    return result;
  };

  return (
    <div className="flex h-screen flex-col">
      {/* Top Bar */}
      <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800/80 bg-slate-900/40 px-6 py-4">
        <div>
          <h1 className="text-lg font-bold text-white">Prompt Library & Playground</h1>
          <p className="text-xs text-slate-400">
            Create prompts, maintain immutable versions, and inspect actual vs. estimated token usage.
          </p>
        </div>

        <button
          type="button"
          onClick={() => setModalMode('create')}
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-lg shadow-indigo-500/20 transition hover:bg-indigo-500"
        >
          <Plus className="h-4 w-4" aria-hidden="true" />
          New Prompt
        </button>
      </header>

      {listError && (
        <div
          role="alert"
          className="mx-6 mt-4 rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-sm text-rose-200"
        >
          {listError}
        </div>
      )}

      {/* Master-Detail Split */}
      <div className="grid min-h-0 flex-1 lg:grid-cols-[360px_1fr]">
        {/* Left: Prompt Catalog */}
        <section className="flex min-h-0 flex-col border-r border-slate-800/80 bg-slate-900/25">
          <div className="space-y-3 border-b border-slate-800/80 p-4">
            <div className="relative">
              <label htmlFor={searchInputId} className="sr-only">
                Search prompts
              </label>
              <Search
                className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-500"
                aria-hidden="true"
              />
              <input
                id={searchInputId}
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search title, tags..."
                className="w-full rounded-xl border border-slate-700 bg-slate-950 py-2 pl-9 pr-3 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2">
              <label htmlFor={categorySelectId} className="sr-only">
                Filter by category
              </label>
              <select
                id={categorySelectId}
                value={categoryFilter}
                onChange={(e) => setCategoryFilter(e.target.value as PromptCategory | '')}
                className="flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200 focus:border-indigo-500 focus:outline-none"
              >
                <option value="">All categories</option>
                {PROMPT_CATEGORIES.map((c) => (
                  <option key={c.value} value={c.value}>
                    {c.label}
                  </option>
                ))}
              </select>

              <label className="flex items-center gap-1.5 text-xs text-slate-400">
                <input
                  type="checkbox"
                  checked={showArchived}
                  onChange={(e) => setShowArchived(e.target.checked)}
                  className="h-3.5 w-3.5 rounded border-slate-600 bg-slate-950"
                />
                Archived
              </label>
            </div>
          </div>

          <div className="flex-1 overflow-y-auto p-3">
            {loadingList ? (
              <p className="p-4 text-sm text-slate-400">Loading prompts...</p>
            ) : prompts.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-800 p-6 text-center">
                <BookOpen className="mx-auto h-7 w-7 text-slate-500" aria-hidden="true" />
                <p className="mt-2 text-sm font-medium text-slate-300">No prompts found</p>
                <p className="mt-1 text-xs text-slate-500">
                  Create a new prompt or clear your active search filters.
                </p>
              </div>
            ) : (
              <ul className="space-y-2">
                {prompts.map((item) => {
                  const isSelected = item.id === selectedId;
                  return (
                    <li key={item.id}>
                      <button
                        type="button"
                        onClick={() => setSelectedId(item.id)}
                        className={`w-full rounded-xl border p-3.5 text-left transition ${
                          isSelected
                            ? 'border-indigo-500/60 bg-indigo-500/10 shadow-sm'
                            : 'border-slate-800/80 bg-slate-900/50 hover:border-slate-700 hover:bg-slate-900'
                        }`}
                      >
                        <div className="flex items-start justify-between gap-2">
                          <h2 className="text-sm font-semibold text-white">{item.title}</h2>
                          <span className="shrink-0 rounded-md bg-slate-800 px-1.5 py-0.5 font-mono text-[11px] text-indigo-300">
                            v{item.activeVersionNumber ?? 1}
                          </span>
                        </div>
                        {item.description && (
                          <p className="mt-1 line-clamp-2 text-xs text-slate-400">
                            {item.description}
                          </p>
                        )}
                        <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-400">
                          <span className="rounded bg-slate-800/90 px-2 py-0.5 text-slate-300">
                            {formatCategoryLabel(item.category)}
                          </span>
                          <span className="font-mono">
                            {item.activeModelName} · {item.versionCount} ver
                          </span>
                        </div>
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}
          </div>
        </section>

        {/* Right: Active Prompt Workspace */}
        <section className="min-h-0 overflow-hidden bg-slate-950/60">
          {selectedDetail ? (
            <PromptPlayground
              prompt={selectedDetail}
              catalog={catalog}
              executions={executions}
              onEditMetadata={() => setModalMode('edit')}
              onDeletePrompt={() => setConfirmDeleteOpen(true)}
              onCreateVersion={handleCreateVersion}
              onActivateVersion={handleActivateVersion}
              onRunVersion={handleRunVersion}
            />
          ) : (
            <div className="flex h-full flex-col items-center justify-center p-8 text-center">
              <p className="text-base font-medium text-slate-300">
                Select a prompt from the library or create a new one.
              </p>
              <button
                type="button"
                onClick={() => setModalMode('create')}
                className="mt-4 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500"
              >
                <Plus className="h-4 w-4" aria-hidden="true" />
                Create First Prompt
              </button>
            </div>
          )}
        </section>
      </div>

      <PromptFormModal
        open={modalMode !== null}
        mode={modalMode ?? 'create'}
        initialPrompt={selectedDetail}
        models={catalog?.models ?? []}
        defaultModel={catalog?.defaultModel ?? 'gpt-4o-mini'}
        onClose={() => setModalMode(null)}
        onCreate={handleCreate}
        onUpdate={handleUpdate}
      />

      <ConfirmDialog
        open={confirmDeleteOpen}
        title="Delete prompt?"
        description={`This will permanently delete "${selectedDetail?.title ?? ''}" and all of its immutable prompt versions. Execution telemetry history will remain intact.`}
        busy={deleting}
        onCancel={() => setConfirmDeleteOpen(false)}
        onConfirm={handleDelete}
      />
    </div>
  );
}
