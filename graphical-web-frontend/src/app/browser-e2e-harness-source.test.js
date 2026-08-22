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
    expect(source).toContain('BL-REQWEB-FORGE-UX-V3-APPROVAL-v1');
  });

  it('locks the repaired navigation semantics against identity-route and early-settle regressions', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');

    expect(source).toContain('parseCanonicalHash');
    expect(source).toContain('canonical lowercase UUID');
    expect(source).toContain('SAME_DESTINATION_ACTION_NAMES');
    expect(source).toContain('SEMANTIC_DESTINATION_KEYS');
    expect(source).toContain("expectedBackKey: 'pull-request-42'");
    expect(source).toContain("expectedForwardKey: 'repository-collection'");
    expect(source).toContain('destinationReadyExpression');
    expect(source).toContain('waitForFreshDocument');
    expect(source).toContain('loaderId');
    expect(source).toContain('freshDocument');
    expect(source).toContain('requiredInventory');
    expect(source).toContain('restoration.length === SEMANTIC_DESTINATION_KEYS.length');
  });

  it('pins the approved V3 widget, icon, unavailable-state, and deployment boundaries', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');

    expect(source).toContain('EXPECTED_WIDGETS');
    expect(source).toContain('repository-identity');
    expect(source).toContain('repository-pulse');
    expect(source).toContain('planned-governance-settings');
    expect(source).toContain('EXPECTED_SEMANTIC_ICON_IDS');
    expect(source).toContain('EXPECTED_FORGE_ICON_IDS');
    expect(source).toContain('plannedActionableCount');
    expect(source).toContain('missingRelationReason');
    expect(source).toContain('unavailableProbe');
    expect(source).toContain('staleDerivedValues');
    expect(source).toContain('tokenTtlSeconds');
    expect(source).toContain('contentHashedBundle');
    expect(source).toContain('primaryBeforeSecondary');
    expect(source).toContain('undersizedJourneyTargets');
    expect(source).toContain('focusContrast');
    expect(source).toContain('pageScaleFactor');
    expect(source).toContain('desktopV3Surface.widgetIds.length === 19');
    expect(source).toContain('iconProvenance.assets.length === 17');
    expect(source).toContain('narrowV3Surface.controls.length === 9');
    expect(source).toContain('initialDerivedPresent');
    expect(source).not.toContain('BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1');
  });
});
