import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  ArrowLeft,
  Bot,
  FileText,
  Loader2,
  Maximize2,
  MessageCircle,
  Minimize2,
  RotateCcw,
  Send,
  Square,
  Trash2,
  X,
} from "lucide-react";
import { fetchMarkdown } from "@/lib/okf/api";
import { AssistantMarkdown } from "./AssistantMarkdown";

const ENDPOINT = "http://localhost:8080/api/chat/global";
// Longer than the backend's own limit, so its clearer error message arrives first.
const REQUEST_TIMEOUT_MS = 130_000;
const SLOW_AFTER_MS = 12_000;
const STORAGE_KEY = "okf-assistant-messages";

const CAPABILITIES = [
  ["Explore your knowledge", "Search and understand your uploaded Markdown documents."],
  ["Learn how to use OKF", "Upload PDFs, convert them to Markdown and manage your knowledge."],
  ["Ask questions", "Get grounded answers with source references."],
] as const;

const SUGGESTIONS = [
  "How does OKF work?",
  "How do I upload a PDF?",
  "How is a document converted into Markdown?",
  "What is the difference between semantic search and keyword search?",
  "What are the main topics in my knowledge library?",
];

interface ChatMessage {
  role: "user" | "assistant";
  content: string;
  status?: string | undefined;
  sourceMarkdownName?: string | undefined;
  sourceTitle?: string | undefined;
  failedQuestion?: string | undefined;
}

interface GlobalChatResponse {
  answer?: string;
  status?: string;
  sourceMarkdownName?: string | null;
  sourceTitle?: string | null;
}

interface SourcePreview {
  name: string;
  markdown?: string;
  error?: string;
}

function loadMessages(): ChatMessage[] {
  try {
    const saved: unknown = JSON.parse(sessionStorage.getItem(STORAGE_KEY) ?? "[]");
    return Array.isArray(saved) ? (saved as ChatMessage[]) : [];
  } catch {
    return [];
  }
}

export function GlobalAssistant() {
  const [isOpen, setIsOpen] = useState(false);
  const [expanded, setExpanded] = useState(false);
  const [input, setInput] = useState("");
  const [loading, setLoading] = useState(false);
  const [slow, setSlow] = useState(false);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [restored, setRestored] = useState(false);
  const [preview, setPreview] = useState<SourcePreview | null>(null);
  const controller = useRef<AbortController | null>(null);
  const end = useRef<HTMLDivElement>(null);

  // Restore after mounting so server and browser render the same first frame.
  useEffect(() => {
    setMessages(loadMessages());
    setRestored(true);
  }, []);

  useEffect(() => {
    if (!restored) return;
    try {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(messages.slice(-50)));
    } catch {
      // Storage full or unavailable: the chat still works for this page view.
    }
  }, [messages, restored]);

  useEffect(() => {
    end.current?.scrollIntoView?.({ block: "end" });
  }, [messages, loading, isOpen, preview]);

  async function ask(question: string) {
    if (!question || controller.current) return;

    // Failed exchanges are left out of the history sent to the server.
    const history = messages
      .filter((m) => !m.failedQuestion)
      .slice(-10)
      .map(({ role, content }) => ({ role, content }));

    setMessages((prev) => [
      ...prev.filter((m) => !m.failedQuestion),
      ...(prev.at(-1)?.failedQuestion === question ? [] : [{ role: "user" as const, content: question }]),
    ]);
    setLoading(true);
    setSlow(false);

    const abort = new AbortController();
    controller.current = abort;
    let timedOut = false;
    const slowTimer = setTimeout(() => setSlow(true), SLOW_AFTER_MS);
    const timeout = setTimeout(() => {
      timedOut = true;
      abort.abort();
    }, REQUEST_TIMEOUT_MS);

    const fail = (content: string) =>
      setMessages((prev) => [...prev, { role: "assistant", content, failedQuestion: question }]);

    try {
      const response = await fetch(ENDPOINT, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ message: question, history }),
        signal: abort.signal,
      });

      if (!response.ok) {
        const body = (await response.json().catch(() => null)) as { message?: string } | null;
        fail(body?.message || `The OKF server returned an error (${response.status}).`);
        return;
      }

      const data = (await response.json()) as GlobalChatResponse;

      setMessages((prev) => [
        ...prev,
        {
          role: "assistant",
          content: data.answer || "I couldn't find an answer in your knowledge library.",
          status: data.status,
          sourceMarkdownName: data.sourceMarkdownName ?? undefined,
          sourceTitle: data.sourceTitle ?? undefined,
        },
      ]);
    } catch (error) {
      console.error("Global assistant error:", error);
      if (timedOut) {
        fail("The request took too long and was stopped. Check that Ollama is running, then try again.");
      } else if (abort.signal.aborted) {
        fail("Request cancelled.");
      } else {
        fail("I can't reach the OKF server. Check that the backend is running on port 8080, then try again.");
      }
    } finally {
      clearTimeout(slowTimer);
      clearTimeout(timeout);
      controller.current = null;
      setLoading(false);
    }
  }

  function handleSend(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const question = input.trim();
    if (!question || loading) return;
    setInput("");
    void ask(question);
  }

  async function openSource(name: string) {
    setPreview({ name });
    try {
      const markdown = await fetchMarkdown(name);
      setPreview((current) => (current?.name === name ? { name, markdown } : current));
    } catch {
      setPreview((current) =>
        current?.name === name ? { name, error: "This document could not be opened." } : current,
      );
    }
  }

  if (!isOpen) {
    return (
      <button
        onClick={() => setIsOpen(true)}
        aria-label="Open OKF assistant"
        className="fixed bottom-6 right-6 z-50 flex h-14 w-14 items-center justify-center rounded-full bg-blue-600 text-white shadow-xl transition-all duration-200 hover:scale-110 hover:bg-blue-700"
      >
        <MessageCircle className="h-6 w-6" />
      </button>
    );
  }

  const headerButton = "rounded-full p-2 transition hover:bg-white/10 disabled:opacity-40";

  return (
    <section
      role="dialog"
      aria-label="OKF Assistant"
      onKeyDown={(e) => e.key === "Escape" && setIsOpen(false)}
      className={`fixed z-50 flex flex-col overflow-hidden bg-white shadow-2xl ${
        expanded ? "inset-0" : "inset-y-0 right-0 w-full border-l border-slate-200 sm:w-[420px]"
      }`}
    >
      <div className="flex items-center justify-between bg-[#080d1b] px-5 py-4 text-white">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-full bg-blue-500/20">
            <Bot className="h-6 w-6 text-blue-300" />
          </div>
          <div>
            <h3 className="font-semibold">OKF Assistant</h3>
            <p className="text-xs text-slate-300">Your knowledge library</p>
          </div>
        </div>

        <div className="flex items-center gap-1">
          <button
            onClick={() => {
              setMessages([]);
              setPreview(null);
            }}
            disabled={loading || !messages.length}
            aria-label="Clear conversation"
            title="Clear conversation"
            className={headerButton}
          >
            <Trash2 className="h-4 w-4" />
          </button>
          <button
            onClick={() => setExpanded((v) => !v)}
            aria-label={expanded ? "Collapse assistant" : "Expand assistant"}
            title={expanded ? "Collapse" : "Expand"}
            className={headerButton}
          >
            {expanded ? <Minimize2 className="h-4 w-4" /> : <Maximize2 className="h-4 w-4" />}
          </button>
          <button onClick={() => setIsOpen(false)} aria-label="Close assistant" className={headerButton}>
            <X className="h-5 w-5" />
          </button>
        </div>
      </div>

      {preview ? (
        <div className="flex-1 overflow-y-auto bg-white p-5 text-sm leading-relaxed text-slate-800">
          <div className={expanded ? "mx-auto max-w-3xl" : ""}>
            <button
              onClick={() => setPreview(null)}
              className="mb-3 flex items-center gap-2 font-medium text-blue-700 hover:underline"
            >
              <ArrowLeft className="h-4 w-4" /> Back to chat
            </button>
            <p className="mb-4 break-all font-mono text-xs text-slate-500">{preview.name}</p>
            {preview.error ? (
              <p role="alert">{preview.error}</p>
            ) : preview.markdown === undefined ? (
              <p>Loading document...</p>
            ) : (
              <AssistantMarkdown text={preview.markdown.replace(/^\s*---\r?\n[\s\S]*?\r?\n---\r?\n/, "")} />
            )}
          </div>
        </div>
      ) : (
        <div className="flex-1 overflow-y-auto bg-slate-50 p-4" aria-live="polite">
          <div className={`space-y-4 ${expanded ? "mx-auto max-w-3xl" : ""}`}>
            {!messages.length && (
              <div className="space-y-4 text-sm text-slate-700">
                <p className="leading-relaxed">
                  Hello! I'm your OKF Knowledge Assistant. I can help you explore your knowledge library and
                  understand how to use OKF.
                </p>
                <ul className="space-y-2">
                  {CAPABILITIES.map(([title, text]) => (
                    <li key={title} className="rounded-xl border border-slate-200 bg-white p-3">
                      <p className="font-semibold text-slate-900">{title}</p>
                      <p className="text-slate-600">{text}</p>
                    </li>
                  ))}
                </ul>
                <div className="flex flex-col items-start gap-2">
                  <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">Try asking</p>
                  {SUGGESTIONS.map((suggestion) => (
                    <button
                      key={suggestion}
                      onClick={() => void ask(suggestion)}
                      className="rounded-full border border-blue-200 bg-white px-3 py-2 text-left text-blue-700 transition hover:bg-blue-50"
                    >
                      {suggestion}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {messages.map((message, index) => (
              <div key={index} className={`flex ${message.role === "user" ? "justify-end" : "justify-start"}`}>
                <div
                  className={`max-w-[88%] rounded-2xl px-4 py-3 text-sm leading-relaxed ${
                    message.role === "user"
                      ? "rounded-br-sm bg-blue-600 text-white"
                      : message.failedQuestion
                        ? "rounded-bl-sm border border-red-200 bg-red-50 text-red-800"
                        : message.status === "NO_EVIDENCE"
                          ? "rounded-bl-sm border border-amber-200 bg-amber-50 text-slate-800"
                          : "rounded-bl-sm border border-slate-200 bg-white text-slate-800 shadow-sm"
                  }`}
                >
                  {message.role === "user" ? (
                    <p className="whitespace-pre-wrap break-words">{message.content}</p>
                  ) : (
                    <AssistantMarkdown text={message.content} />
                  )}

                  {message.failedQuestion && index === messages.length - 1 && (
                    <button
                      onClick={() => void ask(message.failedQuestion!)}
                      className="mt-2 flex items-center gap-1 font-semibold underline"
                    >
                      <RotateCcw className="h-3.5 w-3.5" /> Try again
                    </button>
                  )}

                  {(message.sourceMarkdownName || message.sourceTitle) && (
                    <div className="mt-3 flex items-start gap-2 border-t border-slate-200 pt-2 text-xs text-slate-500">
                      <FileText className="mt-0.5 h-4 w-4 shrink-0" />
                      <div className="min-w-0">
                        <p className="font-semibold">
                          {message.status === "NO_EVIDENCE" ? "Closest document" : "Source"}
                        </p>
                        {message.sourceMarkdownName ? (
                          <button
                            onClick={() => void openSource(message.sourceMarkdownName!)}
                            className="break-all text-left text-blue-700 underline"
                          >
                            {message.sourceTitle || message.sourceMarkdownName} ({message.sourceMarkdownName})
                          </button>
                        ) : (
                          <p>{message.sourceTitle}</p>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              </div>
            ))}

            {loading && (
              <div className="flex justify-start">
                <div className="flex items-center gap-2 rounded-2xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-500">
                  <Loader2 className="h-4 w-4 shrink-0 animate-spin" />
                  {slow ? "Still working. The local AI model can be slow..." : "Searching your knowledge..."}
                </div>
              </div>
            )}
            <div ref={end} />
          </div>
        </div>
      )}

      <form onSubmit={handleSend} className="border-t border-slate-200 bg-white p-3">
        <div className={`flex items-center gap-2 ${expanded ? "mx-auto max-w-3xl" : ""}`}>
          <input
            autoFocus
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onFocus={() => setPreview(null)}
            aria-label="Your question"
            placeholder="Ask about your knowledge or OKF..."
            className="min-w-0 flex-1 rounded-full border border-slate-200 bg-slate-50 px-4 py-3 text-sm text-slate-800 outline-none transition focus:border-blue-500 focus:ring-2 focus:ring-blue-100"
          />
          {loading ? (
            <button
              type="button"
              onClick={() => controller.current?.abort()}
              aria-label="Cancel request"
              className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-slate-700 text-white transition hover:bg-slate-800"
            >
              <Square className="h-4 w-4" />
            </button>
          ) : (
            <button
              type="submit"
              disabled={!input.trim()}
              aria-label="Send message"
              className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-blue-600 text-white transition hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-40"
            >
              <Send className="h-4 w-4" />
            </button>
          )}
        </div>
      </form>
    </section>
  );
}
