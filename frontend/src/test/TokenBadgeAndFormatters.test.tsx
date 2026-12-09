import { render, screen } from '@testing-library/react';
import { TokenBadge } from '../components/common/TokenBadge';
import {
  estimateTokensClient,
  formatUsd,
  parseTemperature,
  renderTemplatePreview,
} from '../utils/formatters';

describe('TokenBadge & formatters', () => {
  it('renders ACTUAL usage clearly without approximation tildes', () => {
    render(
      <TokenBadge
        tokenSource="ACTUAL"
        effectiveInputTokens={42}
        effectiveOutputTokens={150}
        estimatedInputTokens={40}
        estimatedOutputTokens={145}
        actualInputTokens={42}
        actualOutputTokens={150}
        estimatedCostUsd={0.000096}
        latencyMs={19}
      />
    );

    expect(screen.getByText('ACTUAL USAGE')).toBeInTheDocument();
    expect(screen.getByText(/42 in \/ 150 out \(192 total\)/)).toBeInTheDocument();
    expect(screen.getByText('$0.000096 est.')).toBeInTheDocument();
  });

  it('renders ESTIMATED usage clearly with tilde prefix when actual tokens are null', () => {
    render(
      <TokenBadge
        tokenSource="ESTIMATED"
        effectiveInputTokens={35}
        effectiveOutputTokens={120}
        estimatedInputTokens={35}
        estimatedOutputTokens={120}
        actualInputTokens={null}
        actualOutputTokens={null}
        estimatedCostUsd={0.000077}
        latencyMs={25}
      />
    );

    expect(screen.getByText('ESTIMATED USAGE')).toBeInTheDocument();
    expect(screen.getByText(/~35 in \/ ~120 out \(~155 total\)/)).toBeInTheDocument();
  });

  it('computes client-side token estimates and formats USD', () => {
    expect(estimateTokensClient('')).toBe(0);
    expect(estimateTokensClient('public class Demo {}')).toBeGreaterThan(3);
    expect(formatUsd(0.0001234)).toBe('$0.000123');
  });

  it('preserves 0 temperature and expands whitespace-padded placeholders', () => {
    expect(parseTemperature('0', 0.3)).toBe(0);
    expect(parseTemperature('0.0', 0.3)).toBe(0);
    expect(parseTemperature('', 0.3)).toBe(0.3);
    expect(
      renderTemplatePreview('Review {{ language }}:\n{{  code  }}', {
        language: 'Java 21',
        code: 'record Item(int id) {}',
      })
    ).toBe('Review Java 21:\nrecord Item(int id) {}');
  });
});
