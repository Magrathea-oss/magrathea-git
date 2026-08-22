import { readFile } from 'node:fs/promises';
import { describe, expect, it } from 'vitest';

const harnessRoot = new URL('../../test-results/req-web-001-003-browser-e2e/', import.meta.url);

async function harnessSource(name) {
  return readFile(new URL(name, harnessRoot), 'utf8');
}

function forbiddenJourneyActivation(source) {
  return {
    domActivationCalls: [...source.matchAll(/\.\s*click\s*\(|HTMLElement\.prototype\.click|\[['"]click['"]\]\s*\(/g)],
    syntheticPointerDispatches: [...source.matchAll(/dispatchEvent\s*\(\s*new\s+(?:MouseEvent|PointerEvent|Event)\s*\(\s*['"]click['"]/g)],
    directLocationAssignments: [...source.matchAll(/\b(?:window\.)?location(?:\.href)?\s*=(?!=)/g)],
    directLocationMethods: [...source.matchAll(/\b(?:window\.)?location\.(?:assign|replace)\s*\(/g)],
  };
}

describe('REQ-WEB-003 browser harness source boundary', () => {
  it('keeps all browser journey activation on trusted CDP pointer input', async () => {
    for (const name of ['browser-e2e-live.mjs', 'browser-e2e.mjs']) {
      const source = await harnessSource(name);
      const forbidden = forbiddenJourneyActivation(source);

      expect(forbidden.domActivationCalls, `${name} must not invoke DOM activation`).toHaveLength(0);
      expect(forbidden.syntheticPointerDispatches, `${name} must not dispatch synthetic pointer activation`).toHaveLength(0);
      expect(forbidden.directLocationAssignments, `${name} must not assign location for activation`).toHaveLength(0);
      expect(forbidden.directLocationMethods, `${name} must not call location methods for activation`).toHaveLength(0);
      expect(source, `${name} must dispatch a physical press`).toContain("type: 'mousePressed'");
      expect(source, `${name} must dispatch a physical release`).toContain("type: 'mouseReleased'");
      expect(source, `${name} must verify trusted browser events`).toContain('isTrusted');
      expect(source, `${name} must inspect rendered geometry`).toContain('getBoundingClientRect');
      expect(source, `${name} must perform browser hit testing`).toContain('elementFromPoint');
    }
  });

  it('keeps the live acceptance journey free of synthetic submits and response interception', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');

    expect(source.match(/\.(?:requestSubmit|submit)\s*\(/g) ?? []).toHaveLength(0);
    expect(source.match(/dispatchEvent\s*\(\s*new\s+(?:Event|SubmitEvent)\s*\(\s*['"]submit['"]/g) ?? [])
      .toHaveLength(0);
    expect(source).not.toContain('Fetch.enable');
    expect(source).not.toContain('Fetch.fulfillRequest');
    expect(source).toContain('Network.responseReceived');
    expect(source).toContain('Runtime.exceptionThrown');
    expect(source).toContain('BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1');
  });
});
