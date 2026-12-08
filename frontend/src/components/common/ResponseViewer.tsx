import { useState } from 'react';
import { Check, Copy } from 'lucide-react';

interface ResponseViewerProps {
  content: string;
}

interface Segment {
  type: 'text' | 'code';
  language?: string;
  value: string;
}

function splitContentSegments(content: string): Segment[] {
  const segments: Segment[] = [];
  const fenceRegex = /```([a-zA-Z0-9_-]*)\n([\s\S]*?)```/g;
  let lastIndex = 0;
  let match: RegExpExecArray | null;

  while ((match = fenceRegex.exec(content)) !== null) {
    if (match.index > lastIndex) {
      const textChunk = content.slice(lastIndex, match.index).trim();
      if (textChunk) {
        segments.push({ type: 'text', value: textChunk });
      }
    }
    segments.push({
      type: 'code',
      language: match[1] || 'text',
      value: match[2].replace(/\n$/, ''),
    });
    lastIndex = fenceRegex.lastIndex;
  }

  const remaining = content.slice(lastIndex).trim();
  if (remaining) {
    segments.push({ type: 'text', value: remaining });
  }

  return segments.length > 0 ? segments : [{ type: 'text', value: content }];
}

export function ResponseViewer({ content }: ResponseViewerProps) {
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const segments = splitContentSegments(content);

  const handleCopy = async (text: string, key: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedKey(key);
      setTimeout(() => setCopiedKey(null), 1500);
    } catch {
      // Clipboard unavailable in restricted context
    }
  };

  return (
    <div className="space-y-3">
      <div className="flex justify-end">
        <button
          type="button"
          onClick={() => handleCopy(content, 'all')}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800/80 px-2.5 py-1 text-xs font-medium text-slate-300 transition hover:bg-slate-700 hover:text-white"
        >
          {copiedKey === 'all' ? (
            <>
              <Check className="h-3.5 w-3.5 text-emerald-400" aria-hidden="true" />
              Copied
            </>
          ) : (
            <>
              <Copy className="h-3.5 w-3.5" aria-hidden="true" />
              Copy Response
            </>
          )}
        </button>
      </div>

      <div className="space-y-3 text-sm leading-relaxed text-slate-200">
        {segments.map((segment, index) =>
          segment.type === 'code' ? (
            <div
              key={index}
              className="overflow-hidden rounded-xl border border-slate-700/80 bg-slate-950"
            >
              <div className="flex items-center justify-between border-b border-slate-800 bg-slate-900/90 px-3.5 py-1.5 text-xs text-slate-400">
                <span className="font-mono uppercase tracking-wider">{segment.language}</span>
                <button
                  type="button"
                  onClick={() => handleCopy(segment.value, `code-${index}`)}
                  className="inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-slate-300 hover:bg-slate-800 hover:text-white"
                >
                  {copiedKey === `code-${index}` ? 'Copied' : 'Copy'}
                </button>
              </div>
              <pre className="overflow-x-auto p-3.5 font-mono text-xs leading-relaxed text-slate-100">
                <code>{segment.value}</code>
              </pre>
            </div>
          ) : (
            <div key={index} className="whitespace-pre-wrap break-words text-slate-200">
              {segment.value}
            </div>
          )
        )}
      </div>
    </div>
  );
}
