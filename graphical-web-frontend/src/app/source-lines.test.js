import { describe, expect, it } from 'vitest';
import { sourceLines, sourceWindow, SOURCE_PAGE_SIZE } from './source-lines.js';

describe('numbered Git text', () => {
  it('counts LF and CRLF, preserves blank lines and omits a phantom trailing line', () => {
    expect(sourceLines('').count).toBe(0);
    expect(sourceWindow(sourceLines('\n\r\nend\n'), 0).map(line => line.text)).toEqual(['\n', '\r\n', 'end\n']);
    expect(sourceWindow(sourceLines('a\rb'), 0)).toEqual([{ number: 1, text: 'a␍b' }]);
    for (const value of [null, 'a\0b', 'a\u0001b']) expect(sourceLines(value)).toBeNull();
  });

  it('indexes at most one position per hundred lines, including a 1 MiB newline-only source', () => {
    const text = '\n'.repeat(1024 * 1024 - 1) + 'z';
    const source = sourceLines(text);
    expect(source.count).toBe(text.length);
    expect(source.pages).toHaveLength(Math.ceil(source.count / SOURCE_PAGE_SIZE));
    expect(sourceWindow(source, 2)[0]).toEqual({ number: 201, text: '\n' });
    expect(sourceWindow(source, source.pages.length - 1).at(-1)).toEqual({ number: text.length, text: 'z' });
  });
});
