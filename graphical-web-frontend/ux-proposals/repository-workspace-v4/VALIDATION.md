# Repository Workspace V4 validation evidence

## Boundary

- Receipt: `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`
- Receipt SHA-256: `30bb96a97f8cfacd13bd0a25af140596107c1a34400d12bfbfd1761ffe65b90c`
- Approved clean base commit: `8894c36dab6032d982c61aba7dac29dd0624fd8a`
- Approved clean base tree: `ab80c486cee5852be7dd871fce65e0975cccbbec`
- Reviewed HEAD: `f628b52a5ea3f3d548bcfd24f8095c99fca93ddc`
- Reviewed HEAD tree: `d290a8c0f28f173227937e581a180eaa82b876fd`
- Result: **`V4-FACT-001` corrected and non-boundary proposal checks pass; the separately owned `V4-VAL-001` committed-boundary validator failure remains; production is not approved; `REQ-WEB-003` remains partial**

## Meaningful RED

Before the V4 directory existed, this proposal-level gate was run:

```bash
proposal='graphical-web-frontend/ux-proposals/repository-workspace-v4'
test -f "$proposal/index.html" \
  && test -f "$proposal/validate-proposal.py" \
  && python3 "$proposal/validate-proposal.py"
```

Result: exit `1` after printing `RED gate: V4 proposal contract must exist and expose its validator target`. The approved V4 page and validator target were absent. No production file was changed to obtain RED.

For `V4-FACT-001`, a targeted pre-edit assertion compared `control-inventory.json` with the receipt:

```text
RED V4-FACT-001: control inventory ref is 'main', expected 'refs/heads/main'
```

Result: exit `1`. The same shorthand was present in the visible state and both validation oracles.

## GREEN browser probe and captures

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v4/probe-layout.mjs
```

Result with Chrome `151.0.7922.108`:

- PASS `index.html` at `1440x900`: document `1440x1011`, twelve labelled active controls, eight inert planned slots.
- PASS `index.html` at `390x844`: document `390x1641`, twelve labelled active controls, eight inert planned slots.
- PASS `collection.html` at `1440x900`: document `1440x900`, five labelled active controls, no unrelated planned slots.
- PASS `collection.html` at `390x844`: document `390x950`, five labelled active controls, no unrelated planned slots.
- PASS both visible canonical-ref facts equal `refs/heads/main`; neither is shortened, hidden, clipped, outside its fact container, or outside the viewport.
- PASS: no unintended page overflow, overlap, clipped labels, blocked controls, wrong palette/data, active planned slots, numeric planned content, or sub-`44px` mobile active target.

The planned mobile roadmaps are the only intentional horizontal overflow containers. Each is visibly labelled, remains in its owning control zone, and contains structurally inert slots.

## Static validation and separately owned boundary failure

At the reviewed committed boundary:

```bash
python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py
```

Result: expected exit `1` with `FAIL: proposal is not based on the approved clean commit`. The validator reaches its final repository-scope call only after the corrected fact, visible canonical ref, inventories, HTML, SVG, CSS, captures, documentation, and hygiene checks have passed. This is the existing `V4-VAL-001` finding owned by `frontend-tester`; its Git-boundary logic was not changed here.

A corrected V4 overlay in an external temporary detached worktree at approved base `8894c36dab6032d982c61aba7dac29dd0624fd8a` passes the validator in full, including its unchanged clean-base oracle. That overlay result verifies the V4 proposal facts without misreporting the reviewed-HEAD result as PASS.

## Markup, SVG, JSON, and script parsing

```bash
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/icons.svg
xmllint --html --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/index.html
xmllint --html --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/collection.html
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/screenshot-inventory.json >/dev/null
PYTHONPYCACHEPREFIX=/tmp/magrathea-v4-final-pycache \
  python3 -m py_compile graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py
node --check graphical-web-frontend/ux-proposals/repository-workspace-v4/probe-layout.mjs
```

Result: PASS with no parser output or generated repository cache. The full validator's expected `V4-VAL-001` exit is reported separately above.

## Screenshot inventory

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-desktop-1440x900.png` | `5fb6c100794a1865f43f25964ad2eb4ed453dab3f73bc8e4571b74e682debf61` |
| `captures/repository-code-mobile-390x844.png` | `215b756b1c119e4ef31a78f31f58c8db62c6d730da905c3cf00468a87c1a1bf9` |
| `captures/repository-collection-desktop-1440x900.png` | `8ed2eb0bf6e8c36f9209d3e914fa44ffd498606aa688e4d4fdd150767898ea71` |
| `captures/repository-collection-mobile-390x844.png` | `f822a5ae3f9fbbd676667bb68071e8ae2ac91f202e26fbe2ee039ea145f3118d` |

The machine-readable authority is [`screenshot-inventory.json`](./screenshot-inventory.json).

## Scope, whitespace, and hygiene

- `git status --short --untracked-files=all`: only tracked changes under `graphical-web-frontend/ux-proposals/repository-workspace-v4/**` are present.
- `git diff --check`: PASS for tracked content.
- `git diff --no-index --check /dev/null <each changed V4 text artifact>`: no whitespace errors.
- Private-path and credential-pattern scan across non-PNG V4 artifacts: PASS before the expected final boundary check.
- No production, documentation tree, Gherkin, backend, deployment, V3, or other proposal path changed.
- No commit was created.

`datasetRecordingRequested:false`
