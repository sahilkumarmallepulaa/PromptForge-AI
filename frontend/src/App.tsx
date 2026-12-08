import { useEffect, useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { fetchModelCatalog } from './api/prompts';
import { AppShell } from './components/layout/AppShell';
import { ComingSoonPage } from './pages/ComingSoonPage';
import { PromptLibraryPage } from './pages/PromptLibraryPage';
import type { ModelCatalog } from './types/domain';

export function App() {
  const [catalog, setCatalog] = useState<ModelCatalog | null>(null);

  useEffect(() => {
    fetchModelCatalog()
      .then(setCatalog)
      .catch(() => {
        // Keep functional fallback model metadata if backend is starting up
      });
  }, []);

  return (
    <BrowserRouter>
      <AppShell catalog={catalog}>
        <Routes>
          <Route path="/" element={<PromptLibraryPage catalog={catalog} />} />
          <Route
            path="/compare"
            element={
              <ComingSoonPage
                title="Prompt A/B Comparison"
                milestone="Day 2"
                description="Run two immutable prompt versions side-by-side on the same software task, compare latency and token costs, and record a winning version."
              />
            }
          />
          <Route
            path="/evaluations"
            element={
              <ComingSoonPage
                title="AI Rubric Evaluations"
                milestone="Day 2"
                description="Score generated developer outputs on correctness, completeness, adherence, and clarity using an LLM-as-a-judge rubric."
              />
            }
          />
          <Route
            path="/analytics"
            element={
              <ComingSoonPage
                title="Token & Cost Analytics"
                milestone="Day 3"
                description="Track actual vs. estimated token usage, model spend, and usage trends across prompt runs, comparisons, and evaluations."
              />
            }
          />
          <Route
            path="/tasks"
            element={
              <ComingSoonPage
                title="Requirement Task Breakdown"
                milestone="Post-Core Modules"
                description="Convert software feature requirements into structured development tasks once the four core prompt optimization modules are complete."
              />
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AppShell>
    </BrowserRouter>
  );
}

export default App;
