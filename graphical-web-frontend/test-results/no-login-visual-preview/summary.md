# No-login visual-preview validation

- **Status:** validated
- **Baseline:** BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1 (a52de8bf307b02a662ab5de29e12ad46b2c71b0efca46b604e307653c6e75ae6)
- **Source:** commit 04e709253dd0e4ce36bdac9d862e04a9508edfb2, tree 549ecfa597dc4fcc9c32f08c1874586d19a44ac3
- **Entry:** http://192.168.5.161:8083/app/index.html#/groups
- **Browser:** Chrome/151.0.7922.108
- **Scope:** accelerated test-only preview; REQ-WEB-003 and REQ-WEB-020 remain partial; product security behavior is out of scope.

## Counts

- 1 scenario, 2 viewports, 79 assertions (79 passed, 0 failed).
- 31 pointer actions and 18 keyboard actions.
- 7 canonical destinations direct-opened and reloaded.
- 186 required API requests; 14 screenshots.

## No-login boundary

- Browser HTTP requests audited: 514.
- Authorization headers: 0; Cookie headers: 0; credential queries: 0.
- Set-Cookie responses: 0; credential response material: 0.
- Browser credential snapshots: 4/4 captured.
- Mutation requests: 0; authentication endpoint requests: 0.
- Failed required requests: 0; incomplete requests without a successful equivalent: 0; unexpected console/page errors: 0.
- Planned-widget observations: 18; failed inert/number-free/reason checks: 0.

## Real-data provenance

- Root HAL body SHA-256: 0204212adf23a9e4945f3304a8d5406b6d43a71097b38b0ef571df8d3dbd04f7.
- Repository: manticore/magrathea/git (19603148-a46d-45fc-90dd-6ca40ac254cf), ref refs/heads/main, commit 91a23c964cfa832e77e648598177706663ded758.
- Bounded commits: 2; root entries: pom.xml, project.md, src.
- Pull request #42 response SHA-256: 15823be120b8dff5494aae55a6af423ddf8b1586f59813487bb065fac2c38f5c; rendered status: Status: OPEN.

## Accessibility and responsive results

- keyboardJourneyOperable: PASS
- visibleKeyboardFocus: PASS
- accessibleActionNamesRolesAndStates: PASS
- desktop1440x900Layout: PASS
- mobile390x844Layout: PASS
- mobileHitTargetsAtLeast44Px: PASS
- contrastAndFocusIndicators: PASS
- nonOverlapAndViewportBounds: PASS

Report validation: PASS (26 structural/integrity checks).
