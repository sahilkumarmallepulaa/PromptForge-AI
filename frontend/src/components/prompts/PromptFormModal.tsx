import { useEffect, useId, useRef, useState } from 'react';
import { X } from 'lucide-react';
import type {
  CreatePromptPayload,
  ModelInfo,
  PromptCategory,
  PromptDetail,
  UpdatePromptPayload,
} from '../../types/domain';
import {
  PROMPT_CATEGORIES,
  estimateChatPromptTokensClient,
  estimateInputCostUsd,
  formatUsd,
  parseTemperature,
} from '../../utils/formatters';

interface PromptFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  initialPrompt?: PromptDetail | null;
  models: ModelInfo[];
  defaultModel: string;
  onClose: () => void;
  onCreate: (payload: CreatePromptPayload) => Promise<void>;
  onUpdate: (id: number, payload: UpdatePromptPayload) => Promise<void>;
}

export function PromptFormModal({
  open,
  mode,
  initialPrompt,
  models,
  defaultModel,
  onClose,
  onCreate,
  onUpdate,
}: PromptFormModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const pointerStartedOutsideRef = useRef(false);
  const headingId = useId();
  const titleInputId = useId();
  const descInputId = useId();
  const categoryInputId = useId();
  const tagsInputId = useId();
  const modelInputId = useId();
  const tempInputId = useId();
  const maxTokensInputId = useId();
  const sysInputId = useId();
  const userInputId = useId();
  const noteInputId = useId();

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<PromptCategory>('CODE_GENERATION');
  const [tags, setTags] = useState('');
  const [archived, setArchived] = useState(false);

  const [systemPrompt, setSystemPrompt] = useState('');
  const [userTemplate, setUserTemplate] = useState('');
  const [modelName, setModelName] = useState(defaultModel);
  const [temperature, setTemperature] = useState('0.3');
  const [maxTokens, setMaxTokens] = useState('1500');
  const [changeNote, setChangeNote] = useState('Initial version');

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setError(null);
    if (mode === 'edit' && initialPrompt) {
      setTitle(initialPrompt.title);
      setDescription(initialPrompt.description ?? '');
      setCategory(initialPrompt.category);
      setTags(initialPrompt.tags ?? '');
      setArchived(initialPrompt.archived);
    } else {
      setTitle('');
      setDescription('');
      setCategory('CODE_GENERATION');
      setTags('');
      setArchived(false);
      setSystemPrompt(
        'You are a staff software engineer. Provide clear, production-ready guidance.'
      );
      setUserTemplate('Implement {{feature}} in {{language}} with clean error handling.');
      setModelName(defaultModel);
      setTemperature('0.3');
      setMaxTokens('1500');
      setChangeNote('Initial version');
    }
  }, [open, mode, initialPrompt, defaultModel]);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;

    if (open && !dialog.open) {
      dialog.returnValue = '';
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  const isOutsideDialog = (e: React.PointerEvent<HTMLDialogElement>, dialog: HTMLDialogElement) => {
    const rect = dialog.getBoundingClientRect();
    return (
      e.clientX < rect.left ||
      e.clientX > rect.right ||
      e.clientY < rect.top ||
      e.clientY > rect.bottom
    );
  };

  const estimatedTokens = estimateChatPromptTokensClient(systemPrompt, userTemplate);
  const estimatedCost = estimateInputCostUsd(estimatedTokens, modelName, models);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setError('Title is required.');
      return;
    }
    if (mode === 'create' && !userTemplate.trim()) {
      setError('User template is required.');
      return;
    }

    setSubmitting(true);
    setError(null);
    try {
      if (mode === 'edit' && initialPrompt) {
        await onUpdate(initialPrompt.id, {
          title: title.trim(),
          description: description.trim() || undefined,
          category,
          tags: tags.trim() || undefined,
          archived,
        });
      } else {
        await onCreate({
          title: title.trim(),
          description: description.trim() || undefined,
          category,
          tags: tags.trim() || undefined,
          systemPrompt: systemPrompt.trim() || undefined,
          userTemplate: userTemplate.trim(),
          modelName,
          temperature: parseTemperature(temperature, 0.3),
          maxTokens: Number(maxTokens) || 1500,
          changeNote: changeNote.trim() || undefined,
        });
      }
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save prompt');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={headingId}
      onCancel={(e) => {
        e.preventDefault();
        if (!submitting) onClose();
      }}
      onClose={() => {
        if (dialogRef.current) {
          dialogRef.current.returnValue = '';
        }
      }}
      onPointerDown={(e) => {
        if (dialogRef.current) {
          pointerStartedOutsideRef.current = isOutsideDialog(e, dialogRef.current);
        }
      }}
      onPointerUp={(e) => {
        if (
          !submitting &&
          dialogRef.current &&
          pointerStartedOutsideRef.current &&
          isOutsideDialog(e, dialogRef.current)
        ) {
          onClose();
        }
        pointerStartedOutsideRef.current = false;
      }}
      className="m-auto max-h-[90vh] w-full max-w-2xl overflow-hidden rounded-2xl border border-slate-700/80 bg-slate-900 p-0 text-slate-100 shadow-2xl"
    >
      <div className="flex items-center justify-between border-b border-slate-800 px-6 py-4">
        <div>
          <h2 id={headingId} className="text-lg font-semibold text-white">
            {mode === 'create' ? 'Create New Prompt' : 'Edit Prompt Metadata'}
          </h2>
          <p className="text-xs text-slate-400">
            {mode === 'create'
              ? 'Creates the prompt and its immutable v1 template.'
              : 'Updates metadata only. Template changes create a new immutable version.'}
          </p>
        </div>
        <button
          type="button"
          aria-label="Close modal"
          disabled={submitting}
          onClick={onClose}
          className="rounded-lg p-1.5 text-slate-400 transition hover:bg-slate-800 hover:text-white"
        >
          <X className="h-5 w-5" aria-hidden="true" />
        </button>
      </div>

      <form onSubmit={handleSubmit} className="overflow-y-auto p-6 space-y-4">
        {error && (
          <div
            role="alert"
            className="rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-sm text-rose-200"
          >
            {error}
          </div>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label htmlFor={titleInputId} className="block text-xs font-medium text-slate-300">
              Prompt Title *
            </label>
            <input
              id={titleInputId}
              type="text"
              autoFocus
              required
              maxLength={150}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g., Spring Boot Exception Audit"
              className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label htmlFor={categoryInputId} className="block text-xs font-medium text-slate-300">
              Category *
            </label>
            <select
              id={categoryInputId}
              value={category}
              onChange={(e) => setCategory(e.target.value as PromptCategory)}
              className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
            >
              {PROMPT_CATEGORIES.map((item) => (
                <option key={item.value} value={item.value}>
                  {item.label}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label htmlFor={tagsInputId} className="block text-xs font-medium text-slate-300">
              Tags (comma-separated)
            </label>
            <input
              id={tagsInputId}
              type="text"
              maxLength={255}
              value={tags}
              onChange={(e) => setTags(e.target.value)}
              placeholder="java, spring-boot, api"
              className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor={descInputId} className="block text-xs font-medium text-slate-300">
              Description
            </label>
            <textarea
              id={descInputId}
              rows={2}
              maxLength={2000}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Briefly describe what this prompt optimizes for..."
              className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white placeholder-slate-500 focus:border-indigo-500 focus:outline-none"
            />
          </div>
        </div>

        {mode === 'edit' ? (
          <label className="flex items-center gap-2.5 rounded-xl border border-slate-800 bg-slate-950/60 px-3.5 py-2.5 text-sm text-slate-300">
            <input
              type="checkbox"
              checked={archived}
              onChange={(e) => setArchived(e.target.checked)}
              className="h-4 w-4 rounded border-slate-600 bg-slate-900 text-indigo-500"
            />
            Archive this prompt (hide from default library list)
          </label>
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-3">
              <div>
                <label htmlFor={modelInputId} className="block text-xs font-medium text-slate-300">
                  Model
                </label>
                <select
                  id={modelInputId}
                  value={modelName}
                  onChange={(e) => setModelName(e.target.value)}
                  className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                >
                  {models.map((m) => (
                    <option key={m.name} value={m.name}>
                      {m.displayName}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor={tempInputId} className="block text-xs font-medium text-slate-300">
                  Temperature
                </label>
                <input
                  id={tempInputId}
                  type="number"
                  min={0}
                  max={2}
                  step={0.05}
                  value={temperature}
                  onChange={(e) => setTemperature(e.target.value)}
                  className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                />
              </div>
              <div>
                <label
                  htmlFor={maxTokensInputId}
                  className="block text-xs font-medium text-slate-300"
                >
                  Max Output Tokens
                </label>
                <input
                  id={maxTokensInputId}
                  type="number"
                  min={64}
                  max={32000}
                  step={50}
                  value={maxTokens}
                  onChange={(e) => setMaxTokens(e.target.value)}
                  className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
                />
              </div>
            </div>

            <div>
              <label htmlFor={sysInputId} className="block text-xs font-medium text-slate-300">
                System Prompt
              </label>
              <textarea
                id={sysInputId}
                rows={2}
                value={systemPrompt}
                onChange={(e) => setSystemPrompt(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 font-mono text-xs text-white focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <div className="flex items-center justify-between">
                <label htmlFor={userInputId} className="block text-xs font-medium text-slate-300">
                  User Template * (use {'{{variable}}'} placeholders)
                </label>
                <span className="font-mono text-xs text-amber-300">
                  Est. template: ~{estimatedTokens} tokens (~{formatUsd(estimatedCost)})
                </span>
              </div>
              <textarea
                id={userInputId}
                rows={4}
                required
                value={userTemplate}
                onChange={(e) => setUserTemplate(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 font-mono text-xs text-white focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div>
              <label htmlFor={noteInputId} className="block text-xs font-medium text-slate-300">
                v1 Change Note
              </label>
              <input
                id={noteInputId}
                type="text"
                maxLength={255}
                value={changeNote}
                onChange={(e) => setChangeNote(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
              />
            </div>
          </>
        )}

        <div className="flex items-center justify-end gap-3 border-t border-slate-800 pt-4">
          <button
            type="button"
            disabled={submitting}
            onClick={onClose}
            className="rounded-xl border border-slate-700 bg-slate-800 px-4 py-2 text-sm font-medium text-slate-200 transition hover:bg-slate-700"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-lg shadow-indigo-500/20 transition hover:bg-indigo-500 disabled:opacity-50"
          >
            {submitting
              ? 'Saving...'
              : mode === 'create'
                ? 'Create Prompt (v1)'
                : 'Save Metadata'}
          </button>
        </div>
      </form>
    </dialog>
  );
}
