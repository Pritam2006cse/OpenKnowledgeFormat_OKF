
import { useState, type FormEvent } from "react";
import { Bot, X, Send, Loader2, MessageCircle, FileText } from "lucide-react";

interface ChatMessage {
  role: "user" | "assistant";
  content: string;
  sourceMarkdownName?: string;
  sourceTitle?: string;
}

interface GlobalChatResponse {
  answer?: string;
  status?: string;
  sourceMarkdownName?: string;
  sourceTitle?: string;
}

export function GlobalAssistant() {
  const [isOpen, setIsOpen] = useState(false);
  const [input, setInput] = useState("");
  const [loading, setLoading] = useState(false);

  const [messages, setMessages] = useState<ChatMessage[]>([
    {
      role: "assistant",
      content:
        "Hello! I'm your OKF Knowledge Assistant. Ask me anything about your uploaded knowledge library.",
    },
  ]);

  async function handleSend(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();

    const question = input.trim();

    if (!question || loading) return;

    const userMessage: ChatMessage = {
      role: "user",
      content: question,
    };

    const previousMessages = messages;

    setMessages((prev) => [...prev, userMessage]);
    setInput("");
    setLoading(true);

    try {
      const history = previousMessages
        .filter((message) => message.role === "user" || message.role === "assistant")
        .map(({ role, content }) => ({ role, content }));

      const response = await fetch(
        "http://localhost:8080/api/chat/global",
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: question,
            history,
          }),
        }
      );

      if (!response.ok) {
        throw new Error(`Server error: ${response.status}`);
      }

      const data: GlobalChatResponse = await response.json();

      const assistantMessage: ChatMessage = {
        role: "assistant",
        content:
          data.answer ||
          "I couldn't find an answer in your knowledge library.",
        sourceMarkdownName: data.sourceMarkdownName,
        sourceTitle: data.sourceTitle,
      };

      setMessages((prev) => [...prev, assistantMessage]);
    } catch (error) {
      console.error("Global assistant error:", error);

      setMessages((prev) => [
        ...prev,
        {
          role: "assistant",
          content:
            "I'm unable to connect to the OKF server right now. Please check whether the backend is running and try again.",
        },
      ]);
    } finally {
      setLoading(false);
    }
  }

  return (
    <>
      {/* Floating launcher */}
      {!isOpen && (
        <button
          onClick={() => setIsOpen(true)}
          aria-label="Open OKF assistant"
          className="fixed bottom-6 right-6 z-50 flex h-14 w-14 items-center justify-center rounded-full bg-blue-600 text-white shadow-xl transition-all duration-200 hover:scale-110 hover:bg-blue-700"
        >
          <MessageCircle className="h-6 w-6" />
        </button>
      )}

      {/* Chat panel */}
      {isOpen && (
        <section className="fixed bottom-6 right-6 z-50 flex h-[min(600px,calc(100vh-48px))] w-[min(390px,calc(100vw-32px))] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl">
          {/* Header */}
          <div className="flex items-center justify-between bg-[#080d1b] px-5 py-4 text-white">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-full bg-blue-500/20">
                <Bot className="h-6 w-6 text-blue-300" />
              </div>

              <div>
                <h3 className="font-semibold">OKF Assistant</h3>
                <p className="text-xs text-slate-300">
                  Your knowledge library
                </p>
              </div>
            </div>

            <button
              onClick={() => setIsOpen(false)}
              aria-label="Close assistant"
              className="rounded-full p-2 transition hover:bg-white/10"
            >
              <X className="h-5 w-5" />
            </button>
          </div>

          {/* Messages */}
          <div className="flex-1 space-y-4 overflow-y-auto bg-slate-50 p-4">
            {messages.map((message, index) => (
              <div
                key={index}
                className={`flex ${
                  message.role === "user"
                    ? "justify-end"
                    : "justify-start"
                }`}
              >
                <div
                  className={`max-w-[88%] rounded-2xl px-4 py-3 text-sm leading-relaxed ${
                    message.role === "user"
                      ? "rounded-br-sm bg-blue-600 text-white"
                      : "rounded-bl-sm border border-slate-200 bg-white text-slate-800 shadow-sm"
                  }`}
                >
                  <p className="whitespace-pre-wrap">{message.content}</p>

                  {message.sourceMarkdownName && (
                    <div className="mt-3 flex items-start gap-2 border-t border-slate-200 pt-2 text-xs text-slate-500">
                      <FileText className="mt-0.5 h-4 w-4 shrink-0" />
                      <div>
                        <p className="font-semibold">Source</p>
                        <p>
                          {message.sourceTitle ||
                            message.sourceMarkdownName}
                        </p>
                        <p className="break-all opacity-75">
                          {message.sourceMarkdownName}
                        </p>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            ))}

            {loading && (
              <div className="flex justify-start">
                <div className="flex items-center gap-2 rounded-2xl border border-slate-200 bg-white px-4 py-3 text-sm text-slate-500">
                  <Loader2 className="h-4 w-4 animate-spin" />
                  Searching your knowledge...
                </div>
              </div>
            )}
          </div>

          {/* Input */}
          <form
            onSubmit={handleSend}
            className="flex items-center gap-2 border-t border-slate-200 bg-white p-3"
          >
            <input
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask your knowledge library..."
              disabled={loading}
              className="min-w-0 flex-1 rounded-full border border-slate-200 bg-slate-50 px-4 py-3 text-sm text-slate-800 outline-none transition focus:border-blue-500 focus:ring-2 focus:ring-blue-100"
            />

            <button
              type="submit"
              disabled={!input.trim() || loading}
              aria-label="Send message"
              className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-blue-600 text-white transition hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-40"
            >
              <Send className="h-4 w-4" />
            </button>
          </form>
        </section>
      )}
    </>
  );
}
