import type { ReactNode } from "react";

// A small Markdown renderer for chat answers and source previews.
// It builds React elements only (no raw HTML), so document text cannot inject markup.

function inline(text: string): ReactNode[] {
  return text.split(/(`[^`]+`|\*\*[^*]+\*\*)/g).map((part, i) => {
    if (part.startsWith("`") && part.endsWith("`") && part.length > 1) {
      return (
        <code key={i} className="break-all rounded bg-slate-100 px-1 py-0.5 font-mono text-[0.85em]">
          {part.slice(1, -1)}
        </code>
      );
    }
    if (part.startsWith("**") && part.endsWith("**") && part.length > 3) {
      return <strong key={i}>{part.slice(2, -2)}</strong>;
    }
    return part;
  });
}

export function AssistantMarkdown({ text }: { text: string }) {
  const lines = text
    .replace(/\r\n/g, "\n")
    .replace(/<!--[\s\S]*?-->/g, "")
    .split("\n");
  const blocks: ReactNode[] = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i] ?? "";

    if (line.trim().startsWith("```")) {
      const code: string[] = [];
      i++;
      while (i < lines.length && !(lines[i] ?? "").trim().startsWith("```")) {
        code.push(lines[i++] ?? "");
      }
      i++;
      blocks.push(
        <pre key={blocks.length} className="overflow-x-auto rounded-lg bg-slate-900 p-3 font-mono text-xs text-slate-100">
          {code.join("\n")}
        </pre>,
      );
      continue;
    }

    const heading = line.match(/^#{1,6}\s+(.*)/);
    if (heading) {
      blocks.push(
        <p key={blocks.length} className="font-semibold text-slate-950">
          {inline(heading[1] ?? "")}
        </p>,
      );
      i++;
      continue;
    }

    const bullet = /^\s*[-*+]\s+/;
    const numbered = /^\s*\d+[.)]\s+/;
    const marker = bullet.test(line) ? bullet : numbered.test(line) ? numbered : null;
    if (marker) {
      const items: string[] = [];
      const start = parseInt(line, 10);
      while (i < lines.length && marker.test(lines[i] ?? "")) {
        items.push((lines[i++] ?? "").replace(marker, ""));
      }
      const List = marker === numbered ? "ol" : "ul";
      blocks.push(
        <List
          key={blocks.length}
          {...(marker === numbered ? { start } : {})}
          className={`space-y-1 pl-5 ${marker === numbered ? "list-decimal" : "list-disc"}`}
        >
          {items.map((item, n) => (
            <li key={n}>{inline(item)}</li>
          ))}
        </List>,
      );
      continue;
    }

    if (line.trim()) {
      blocks.push(<p key={blocks.length}>{inline(line)}</p>);
    }
    i++;
  }

  return <div className="space-y-2 break-words">{blocks}</div>;
}
