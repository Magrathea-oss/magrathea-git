import { format } from './route-codec.js';
import { projectDocumentHeadings } from './project-document-headings.js';

// A page offset is enough to locate any bounded window without allocating a DOM row or string per file line.
export const SOURCE_PAGE_SIZE = 100;

export function sourceLines(text, path) {
  if (typeof text !== 'string' || /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/u.test(text)) return null;
  const pages = [];
  let count = 0;
  let offset = 0;
  while (offset < text.length) {
    if (count % SOURCE_PAGE_SIZE === 0) pages.push(offset);
    count++;
    const newline = text.indexOf('\n', offset);
    if (newline < 0) break;
    offset = newline + 1;
  }
  return { text, pages, count, headings: path ? fileHeadings(path, text) : [] };
}

function fileHeadings(path, text) {
  let line = 1;
  let newline = text.indexOf('\n');
  // CommonMark recognizes a bare CR as a break. Git source lines are delimited by LF.
  return projectDocumentHeadings(path, text).map(heading => {
    while (newline >= 0 && newline < heading.start) {
      line++;
      newline = text.indexOf('\n', newline + 1);
    }
    return { line, label: heading.label, level: heading.level };
  });
}

export function sourceWindow(source, page) {
  const lines = [];
  let offset = source.pages[page];
  const first = page * SOURCE_PAGE_SIZE + 1;
  for (let n = first; n <= Math.min(source.count, first + SOURCE_PAGE_SIZE - 1); n++) {
    const newline = source.text.indexOf('\n', offset);
    const end = newline < 0 ? source.text.length : newline + 1;
    lines.push({ number: n, text: source.text.slice(offset, end).replace(/\r(?!\n)/gu, '␍') });
    offset = end;
  }
  return lines;
}

export function fileLineHref(route, start, end) {
  const blob = { kind: 'repository-blob', repositoryId: route.repositoryId, commitId: route.commitId, pathSegments: route.pathSegments };
  if (start != null) blob.lineStart = start;
  if (end != null && end !== start) blob.lineEnd = end;
  return format(blob);
}
