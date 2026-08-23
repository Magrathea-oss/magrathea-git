import { readFile } from 'node:fs/promises';
import { describe, expect, it } from 'vitest';

const harnessRoot = new URL('../../test-results/req-web-001-003-browser-e2e/', import.meta.url);

const RETAINED_CHECK_NAMES = Object.freeze([
  'harnessRejectsSyntheticActivation',
  'harnessRequiredActionInventoriesComplete',
  'desktopPhysicalPointerAdmission',
  'narrowPhysicalPointerAdmission',
  'allPointerEventsTrusted',
  'brandReturnsHomeFromNonRoot',
  'catalogReturnsHomeFromNonRoot',
  'rootGroupsBreadcrumbCorrect',
  'groupsNeverRequestsSyntheticRepositoryCollection',
  'canonicalNamespaceJourneyDesktop',
  'canonicalNamespaceJourneyNarrow',
  'repositoryCodeShowsMainLatestCommitAndProjectFile',
  'commitsDestinationUsable',
  'latestCommitControlUsable',
  'projectFileDestinationUsable',
  'pullRequestsCollectionUsable',
  'pullRequest42Usable',
  'canonicalRepositoryBreadcrumbPreserved',
  'fullRepositoryTitlePreserved',
  'repositoryCollectionPreservesFullNamespace',
  'canonicalDeepLinkRoutes',
  'distinctBrowserLocations',
  'currentCodeInspectionKeepsSingleSemanticDestination',
  'activationChangesVisibleContextAndUrl',
  'perActionConsoleAndNetworkGate',
  'browserBackRestoresPreviousDestination',
  'browserForwardRestoresNextDestination',
  'directOpenRestoresEveryDestination',
  'reloadRestoresEveryDestination',
  'harnessFreshDocumentEvidenceComplete',
  'repositoryWorkSurfaceHasNoGenericCapabilityGrid',
  'repositoryWorkSurfaceHasNoUnrelatedCreateAnotherControl',
  'narrowCanonicalContextVisible',
  'narrowControlsUnobscured',
  'keyboardJourneyOperable',
  'visibleKeyboardFocus',
  'accessibleActionNamesRolesAndStates',
  'realBackendRepositoryResourcesAvailable',
  'harnessBackendResponseBodiesCaptured',
  'originalMagratheaIdentityWithoutVendorMarks',
  'v3WidgetMatrixExact',
  'v3HierarchyMatchesApprovedSemantics',
  'v3LiveRepositoryIdentityRefCommitAndFilesTruthful',
  'v3LiveProjectDocumentAndAboutTruthful',
  'v3LiveRepositoryCollectionAndRefreshTruthful',
  'v3DerivedLiveCountsAndBoundariesTruthful',
  'v3UnavailableResponseClearsStaleValues',
  'v3PlannedWidgetInventoryVisible',
  'v3PlannedWidgetsInertNumberFreeWithReasons',
  'v3IconInventoryExactAndLocallyServed',
  'v3IconsProvenanceBound',
  'v3LabelsVisibleAndStateNotIconOnly',
  'v3OriginalLocalResourceAndVendorBoundary',
  'v3Desktop1440x900Layout',
  'v3Narrow390x844Layout',
  'v3MobileJourneyTargetsAtLeast44Px',
  'v3ContrastAndFocusIndicators',
  'v3IconsLegibleAtRegisteredSizesAndZoom',
  'v3PrimaryBeforeSecondarySourceOrder',
  'v3MagratheaTokensRetained',
  'v3DynamicBearerEphemeralAndBundleContentHashed',
]);

const LOCAL_LABEL_CAPABILITY_DEPTH_CHECK_NAMES = Object.freeze([
  'retained61ChecksAndSeparatedLocalLabelEvidence',
  'localGroupCardsAndHeadingsUseLocalSlugsAtBothViewports',
  'localRepositoryCardHeadingAndOwningNamespaceAtBothViewports',
  'localBreadcrumbsAreExactSegmentsWithoutAncestorPrefixesAtBothViewports',
  'localLabelsRestoreAcrossHistoryReloadAndDirectOpen',
  'accessibleNamesContainRatherThanReplaceVisibleLocalLabels',
  'plannedWidgetsDiscloseGapsWithoutImplementingCapabilities',
]);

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

  it('locks navigation semantics to dedicated tab labels, metrics, and destination readiness', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');

    expect(source).toContain('parseCanonicalHash');
    expect(source).toContain('canonical lowercase UUID');
    expect(source).toContain('SAME_DESTINATION_ACTION_NAMES');
    expect(source).toContain('SEMANTIC_DESTINATION_KEYS');
    expect(source).toContain("expectedBackKey: 'pull-request-42'");
    expect(source).toContain("expectedForwardKey: 'repository-collection'");
    expect(source).toContain('tabSemanticLabel');
    expect(source).toContain('activeTabMetric');
    expect(source).toContain('latestCommitMetricMatches');
    expect(source).toContain('destinationReadyExpression');
    expect(source).toContain('canonicalDestinationHashExpression');
    expect(source).toContain("document.querySelector('.file-blob-heading')");
    expect(source).toContain("document.querySelector('.file-blob')");
    expect(source).toContain('blobContentLength');
    expect(source).toContain('waitForFreshDocument');
    expect(source).toContain('loaderId');
    expect(source).toContain('freshDocument');
    expect(source).toContain('requiredInventory');
    expect(source).toContain('restoration.length === SEMANTIC_DESTINATION_KEYS.length');
  });

  it('re-admits a stable semantic pointer target and binds the trusted event to it', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');

    expect(source).toContain('LAYOUT_STABILITY_TIMEOUT_MS');
    expect(source).toContain('waitForStablePointerAdmission');
    expect(source).toContain('sameSemanticActionableTarget');
    expect(source).toContain('stableSampleCount');
    expect(source).toContain('eventMatchesAdmission');
    expect(source).toContain('eventTargetMatchesHitTest');
    expect(source).toContain('eventActionableMatchesAdmission');
    expect(source).toContain('finalAdmission');
    expect(source).not.toContain('target.click(');
  });

  it('requires an explicit same-origin, approved-hash icon provenance link', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');

    expect(source).toContain('EXPECTED_ICON_PROVENANCE_SHA256');
    expect(source).toContain('provenanceReference');
    expect(source).toContain('provenanceSameOrigin');
    expect(source).toContain('manifestSha256');
    expect(source).toContain('explicitProvenanceReference');
    expect(source).not.toContain("surface.provenanceHref ?? `${LIVE_ORIGIN}/app/icon-provenance.json`");
  });

  it('pins the approved V3 widget, unavailable-state, deployment, mobile, and evidence boundaries', async () => {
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
    expect(source).toContain('mobileJourneyInventory');
    expect(source).toContain('selected-current-inert');
    expect(source).toContain('requiredActionableCount');
    expect(source).toContain('undersizedJourneyTargets');
    expect(source).toContain('focusContrast');
    expect(source).toContain('pageScaleFactor');
    expect(source).toContain('desktopV3Surface.widgetIds.length === 19');
    expect(source).toContain('iconProvenance.assets.length === 17');
    expect(source).toContain('narrowV3Surface.mobileJourneyInventory.length === 9');
    expect(source).toContain('initialDerivedPresent');
    expect(source).toContain('finalizeScreenshotArtifacts');
    expect(source).toContain("outcome === 'GREEN' ? 'live-v3' : 'live-red'");
    expect(source).toContain('live-pending-repository-code-1440x900.png');
    expect(source).toContain('live-pending-repository-code-390x844.png');
    expect(source).toContain('req-web-003-local-labels-capability-depth-live-browser-validation-v1');
    expect(source).not.toContain('BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1');
  });

  it('retains 61 prior checks and pins the local-label and capability-depth evidence contract', async () => {
    const source = await harnessSource('browser-e2e-live.mjs');
    const recordedCheckNames = [...source.matchAll(/recordCheck\(\s*'([^']+)'/g)]
      .map((match) => match[1]);

    expect(recordedCheckNames.slice(0, RETAINED_CHECK_NAMES.length)).toEqual(RETAINED_CHECK_NAMES);
    expect(recordedCheckNames.slice(RETAINED_CHECK_NAMES.length))
      .toEqual(LOCAL_LABEL_CAPABILITY_DEPTH_CHECK_NAMES);
    expect(recordedCheckNames).toHaveLength(68);
    expect(new Set(recordedCheckNames).size).toBe(68);

    expect(source).toContain('BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1');
    expect(source).toContain("const RETAINED_CHECK_COUNT = 61");
    expect(source).toContain("const LOCAL_LABEL_CATEGORY = 'local-labels-capability-depth'");
    expect(source).toContain('createLocalLabelJourneyEvidence');
    expect(source).toContain('desktop-1440x900');
    expect(source).toContain('narrow-390x844');
    expect(source).toContain('visibleLabel');
    expect(source).toContain('accessibleName');
    expect(source).toContain('canonicalHref');
    expect(source).toContain('resourceHref');
    expect(source).toContain('dataIdentity');
    expect(source).toContain('repositoryCanonicalPath');
    expect(source).toContain('owningNamespaceContext');
    expect(source).toContain("['Groups', 'manticore', 'magrathea', 'git']");
    expect(source).toContain("label.includes('/')");
    expect(source).toContain('localLabelsRestored');
    expect(source).toContain('localLabelEvidence');
    expect(source).toContain('capabilityDepthEvidence');
    expect(source).toContain('Seven visible Planned widgets are gap disclosure only; they are not implemented capabilities.');
    expect(source).toContain('datasetRecordingRequested: false');
    expect(source).toContain("datasetWriterStatus: 'NOT_APPLICABLE_FRONTEND'");
  });
});
