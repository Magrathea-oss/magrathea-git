import { fromMarkdown } from 'mdast-util-from-markdown';

// Use Markdown source positions while leaving the preview's literal text intact.
export function projectDocumentHeadings(path, content) {
  if (!/\.(?:md|markdown)$/iu.test(path)) return [];
  const headings = [];
  const pending = [fromMarkdown(content)];
  while (pending.length) {
    const node = pending.pop();
    if (node.type === 'heading') {
      const { start, end } = node.position;
      const firstLine = content.slice(start.offset, end.offset).split(/\r\n?|\n/u, 1)[0];
      headings.push({
        line: start.line,
        start: start.offset,
        end: end.offset,
        level: node.depth,
        label: firstLine.trim().replace(/^#{1,6}(?:[ \t]+|$)/u, ''),
      });
    } else if (node.children) {
      for (let index = node.children.length - 1; index >= 0; index -= 1) pending.push(node.children[index]);
    }
  }
  return headings;
}
