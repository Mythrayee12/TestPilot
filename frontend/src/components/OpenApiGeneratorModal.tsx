import { useState } from 'react';
import { api } from '../api/client';
import { Button } from './ui/Button';
import { Modal } from './Modal';
import { useToast } from '../context/ToastContext';

const SAMPLE_OPENAPI = `{
  "openapi": "3.0.1",
  "security": [{ "bearerAuth": [] }],
  "paths": {
    "/api/v1/orders": {
      "post": {
        "summary": "Create order",
        "tags": ["Orders"],
        "requestBody": {
          "content": {
            "application/json": {
              "schema": {
                "properties": {
                  "amount": { "type": "number" },
                  "currency": { "type": "string" }
                }
              }
            }
          }
        },
        "responses": { "201": { "description": "Created" } }
      }
    }
  }
}`;

const SAMPLE_DISCOVERY = `{
  "pages": [
    {
      "url": "http://localhost:3000/login",
      "title": "Sign in",
      "forms": [
        { "name": "Sign in", "fields": ["email", "password"] }
      ],
      "buttons": ["Sign in", "Forgot password"]
    }
  ]
}`;

const SAMPLE_AI_PROMPT = `Checkout coupon feature:
- Users can enter a percentage or fixed-amount coupon code during checkout.
- Valid coupons reduce the order total immediately.
- Expired or unknown coupons show an inline error message.
- Only one coupon can be applied per order.`;

type GeneratorMode = 'openapi' | 'discovery' | 'ai';

interface Props {
  open: boolean;
  projectId: string;
  onClose: () => void;
  onGenerated: () => void;
}

export function OpenApiGeneratorModal({ open, projectId, onClose, onGenerated }: Props) {
  const toast = useToast();
  const [mode, setMode] = useState<GeneratorMode>('openapi');
  const [payloadText, setPayloadText] = useState('');
  const [includeNegative, setIncludeNegative] = useState(true);
  const [maxItems, setMaxItems] = useState(25);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<{
    totalEndpointsScanned: number;
    createdCount: number;
    created: { id: string; caseKey: string; title: string; method: string; path: string; category: string }[];
  } | null>(null);

  const handleClose = () => {
    setError('');
    setResult(null);
    onClose();
  };

  const handleSwitchMode = (next: GeneratorMode) => {
    setMode(next);
    setPayloadText('');
    setError('');
    setResult(null);
    if (next === 'ai') setMaxItems(5);
    else setMaxItems(25);
  };

  const loadSample = () => {
    if (mode === 'openapi') setPayloadText(SAMPLE_OPENAPI);
    else if (mode === 'discovery') setPayloadText(SAMPLE_DISCOVERY);
    else setPayloadText(SAMPLE_AI_PROMPT);
  };

  const handleGenerate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setResult(null);
    setLoading(true);
    try {
      const res =
        mode === 'openapi'
          ? await api.testCases.generateFromOpenApi(projectId, {
              openApiJson: payloadText,
              includeNegativeCases: includeNegative,
              maxEndpoints: maxItems,
            })
          : mode === 'discovery'
            ? await api.testCases.generateFromDiscovery(projectId, {
                ...JSON.parse(payloadText),
                includeNegativeCases: includeNegative,
                maxPages: maxItems,
              })
            : await api.testCases.generateFromAi(projectId, {
                prompt: payloadText,
                maxCases: Math.min(15, Math.max(1, maxItems)),
              });
      setResult(res);
      toast.success(`Generated ${res.createdCount} draft test cases`);
      onGenerated();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to generate test cases');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal open={open} title="Generate Workflows" onClose={handleClose}>
      <form onSubmit={handleGenerate} className="space-y-4">
        <div className="inline-flex rounded-xl border border-tp-border/80 bg-tp-sidebar/80 p-1">
          {(
            [
              { id: 'openapi', label: 'OpenAPI Spec' },
              { id: 'discovery', label: 'URL Crawl Map' },
              { id: 'ai', label: 'AI Prompt' },
            ] as const
          ).map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => handleSwitchMode(tab.id)}
              className={`rounded-lg px-3.5 py-1.5 text-xs font-medium transition ${
                mode === tab.id ? 'bg-tp-card text-tp-text shadow-sm' : 'text-tp-muted hover:text-tp-text'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="flex items-center justify-between gap-2">
          <p className="text-xs text-tp-muted">
            {mode === 'openapi' ? (
              <>
                Paste an OpenAPI 3.x JSON spec to auto-create <span className="font-mono text-tp-text">DRAFT</span> API cases.
              </>
            ) : mode === 'discovery' ? (
              <>
                Run <span className="font-mono text-tp-blue">node e2e/discover.mjs &lt;url&gt;</span> and paste the output JSON.
              </>
            ) : (
              <>
                Describe a feature or user story — uses your configured OpenAI-compatible LLM (<span className="font-mono text-tp-text">LLM_API_KEY</span>).
              </>
            )}
          </p>
          <Button type="button" variant="secondary" size="sm" onClick={loadSample}>
            Load sample
          </Button>
        </div>

        <textarea
          className={`input min-h-[180px] text-xs ${mode === 'ai' ? 'font-sans leading-relaxed' : 'font-mono'}`}
          placeholder={
            mode === 'openapi'
              ? '{"openapi": "3.0.1", "paths": { ... }}'
              : mode === 'discovery'
                ? '{"pages": [{ "url": "...", "title": "...", "forms": [...] }]}'
                : 'Describe the feature, user flows, validation rules, and edge cases...'
          }
          value={payloadText}
          onChange={(e) => setPayloadText(e.target.value)}
          required
        />

        <div className="flex flex-wrap items-center justify-between gap-4">
          {mode !== 'ai' ? (
            <label className="flex cursor-pointer items-center gap-2 text-sm text-tp-text">
              <input
                type="checkbox"
                checked={includeNegative}
                onChange={(e) => setIncludeNegative(e.target.checked)}
                className="h-4 w-4 rounded border-tp-border accent-tp-blue"
              />
              {mode === 'openapi' ? 'Include negative & auth cases' : 'Include negative form validation cases'}
            </label>
          ) : (
            <span className="text-xs text-tp-dim">Generates happy-path + edge cases as DRAFT</span>
          )}
          <label className="flex items-center gap-2 text-sm text-tp-muted">
            {mode === 'openapi' ? 'Max endpoints' : mode === 'discovery' ? 'Max pages' : 'Max cases'}
            <input
              type="number"
              min={1}
              max={mode === 'ai' ? 15 : 50}
              value={maxItems}
              onChange={(e) =>
                setMaxItems(Math.max(1, Math.min(mode === 'ai' ? 15 : 50, Number(e.target.value) || 1)))
              }
              className="input w-20 py-1 text-center font-mono text-xs"
            />
          </label>
        </div>

        {error && (
          <div className="rounded-lg border border-tp-danger/35 bg-tp-danger/10 px-3 py-2 text-xs text-tp-danger">
            {error}
          </div>
        )}

        {result && (
          <div className="max-h-40 space-y-1.5 overflow-y-auto rounded-lg border border-tp-success/30 bg-tp-success/10 p-3 text-xs">
            <p className="font-semibold text-tp-success">
              Created {result.createdCount} draft case(s)
            </p>
            <ul className="space-y-1 font-mono text-[11px] text-tp-text">
              {result.created.map((item) => (
                <li key={item.id}>
                  <span className="text-tp-blue">{item.caseKey}</span> · {item.category} · {item.title}
                </li>
              ))}
            </ul>
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={handleClose}>
            {result ? 'Done' : 'Cancel'}
          </Button>
          <Button type="submit" disabled={loading || !payloadText.trim()}>
            {loading ? 'Generating...' : 'Generate Draft Cases'}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
