import { useEffect, useState } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { fetchModelCatalog } from './api/prompts';
import { AppShell } from './components/layout/AppShell';
import { AnalyticsPage } from './pages/AnalyticsPage';
import { ComingSoonPage } from './pages/ComingSoonPage';
import { EvaluationsPage } from './pages/EvaluationsPage';
import { PromptComparePage } from './pages/PromptComparePage';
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
          <Route path="/compare" element={<PromptComparePage catalog={catalog} />} />
          <Route path="/evaluations" element={<EvaluationsPage catalog={catalog} />} />
          <Route path="/analytics" element={<AnalyticsPage />} />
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
