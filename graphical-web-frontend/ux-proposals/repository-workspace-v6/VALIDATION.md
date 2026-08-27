# Repository Workspace V6 validation evidence

## Boundary

- Baseline: `BL-REQWEB-V6-WIDGET-MORPHOLOGY-v1`
- Baseline receipt SHA-256: `fd2fc1314540223a3013300f8b22116cff9a0baab7f3535b3915c2b7f9709e40`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Accepted positional parent: V5 commit `427e5cb6511f8c5cc05b6d90cf91e80956ee8ff2`, tree `1b955174b3fe8daed01bef86f6951eef13fd8e9b`
- Positional parent proposal tree: `4b542e54d646f17cf7c04687b3054baad0c9913a`
- Fixed approved base: `7ac5ff27353f70dbfb512b53f465e04d8fde5661`
- Approved base tree: `eec4a98e3b952d5399218d9d4e5d8d1db76c07cf`
- Scope: `graphical-web-frontend/ux-proposals/repository-workspace-v6/**` only
- Requirement status: `REQ-WEB-003` remains **partial**
- Delivery status: **review-only; human approval required**

## Meaningful RED

Before implementation, the V6 directory was absent. The explicit presence checks produced:

```text
RED contract presence: exit=1
RED validator execution (expected absent):
python3: can't open file '.../repository-workspace-v6/validate-proposal.py': [Errno 2] No such file or directory
exit=2
```

The absent V6 contract and validator meant the approved widget-morphology behavior could not be bound or evaluated. No production behavior was changed to obtain RED.

### Cleanup reliability RED

At review commit `2b88c5a5d0e26df35221674985d4ca50b88e5168`, an independent first probe completed every assertion and capture but exited `1` because immediate temporary-profile removal encountered transient `ENOTEMPTY`; its immediate rerun passed. The focused lifecycle self-test was added before the cleanup implementation and produced:

```text
SyntaxError: The requested module './probe-layout.mjs' does not provide an export named 'combineFailures'
RED lifecycle self-test exit=1
```

This RED established that no testable bounded cleanup lifecycle existed. It did not alter visual or product behavior.

## Browser morphology GREEN

Command:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v6/probe-layout.mjs
```

Outcome: `10` consecutive invocations exited `0` with Chrome `151.0.7922.108` at device scale factor `1`. All ten regenerated the exact capture bytes listed below. Temporary `magrathea-workspace-v6-*` profile-directory counts were `0` before and `0` after the repeated run.

### Objective geometry

| Measure | Reference viewport `1311x790` | Desktop `1440x900` | Mobile `390x844` | Contract |
|---|---:|---:|---:|---|
| Visible toolbar control height | `31px` for every category | `31px` for every category | `31px` for every category | Desktop `30–32px`; compact mobile surface retained |
| Bordered-control edge | `1px` | `1px` | `1px` | `0.75–1.25px` |
| Control radius | `6px` | `6px` | `6px` | `4–8px` |
| Control horizontal padding | `6px` or `8px` | `6px` or `8px` | `6px` or `8px` | `6–10px` |
| Control label size | `13px` | `13px` | `13px` | `12–14px`, sentence case, no tracking |
| Designated adjacent gaps | `8px` | `8px` | `8px` | `6–10px` |
| Content top | `200px` | `200px` | `291.58px` | Informational |
| File rows top | `248px` | `248px` | `355.58px` | Informational |
| Commit row | `47px` | `47px` | `63px` for full-hash wrapping | Desktop `44–48px` |
| File rows | `37px` each | `37px` each | `44px` each | Desktop `36–40px`; mobile target at least `44px` |
| Toolbar-to-content gap | `0px` | `0px` | `0px` | At most `1px` |
| Commit-to-file-rows gap | `0px` | `0px` | `0px` | At most `1px` |
| Main/sidebar separation | `28px` | `28px` | Stacked | Desktop `20–32px` |
| Primary width ratio | `0.7681` | `0.7681` | Stacked | `0.72–0.78` |
| Sidebar width ratio | `0.2319` | `0.2319` | Stacked | `0.22–0.28` |
| Smallest active target | `74.45x31px` | `74.45x31px` | `88x44px` | Mobile dimensions at least `44px` |
| Horizontal overflow | None | None | `planned-toolbar-scroll` only | No page overflow; exactly one labelled mobile region |

The file frame has one-pixel edges and `6px` top radii. The sidebar has zero enclosing border, zero enclosing radius, a transparent enclosing background, no shadow, and one-pixel separators between ordinary sections. No fabricated file-history column exists.

The browser probe also passed exact widget-category matching, split-boundary ownership, active-center hit testing, active and widget label clipping, action/widget/sibling overlap, viewport escape, page width, flat effects, sentence-case typography, dashed-border absence, original sprite source and sizing, planned status/reason visibility, planned number-free inertness, false-enabled-style rejection, exact facts, file order, and primary-before-sidebar topology.

## Capture inventory

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-reference-1311x790.png` | `d4f8520d10bd775682c7c88828e96916d928c175689d88fed7e4331bf8fa0949` |
| `captures/repository-code-desktop-1440x900.png` | `8748de65d5b0b96bcc9a2af235f633fe3555b9800b8337a1894d3dfa1f7075eb` |
| `captures/repository-code-mobile-390x844.png` | `6e397a242f2d9fc0106831ab1755ab76d5dad0dc056e2f066a8ef2074658a011` |

`screenshot-inventory.json` binds each capture to its viewport, browser provenance, per-control geometry, file-frame geometry, sidebar geometry, topology, planned states, exact facts, and zero-count overlap/clipping findings.

## Chrome lifecycle GREEN

Command:

```bash
node --test graphical-web-frontend/ux-proposals/repository-workspace-v6/test-probe-lifecycle.mjs
```

All `8` focused tests passed. They simulate transient and persistent `ENOTEMPTY`, prove initial-attempt-plus-`maxRetries` bounds and `100ms`-unit linear backoff semantics, reject immediate retry of non-retryable failures, prove `SIGTERM` wait and `SIGKILL` escalation/wait ordering, withhold profile removal while exit remains unconfirmed, avoid signalling an already stopped process, and retain cleanup failure without replacing an earlier browser/assertion failure. These are probe-lifecycle tests only; they launch no fake product behavior.

Production probe cleanup uses `1600ms` termination and kill waits, then up to five retries for `EBUSY`, `EMFILE`, `ENFILE`, `ENOTEMPTY`, or `EPERM`, with delays of `100ms`, `200ms`, `300ms`, `400ms`, and `500ms`. A retry-exhausted removal error is rethrown only after Chrome exit is confirmed.

## Static and negative GREEN

Commands:

```bash
python3 graphical-web-frontend/ux-proposals/repository-workspace-v6/validate-proposal.py
python3 graphical-web-frontend/ux-proposals/repository-workspace-v6/test_validate_proposal.py
```

The static validator binds the receipt, reference bytes and dimensions, V5 positional parent commit/tree/proposal tree, fixed approved base/tree, exact facts, exact widget categories, original sprite, geometry contract, source hygiene, capture bytes, artifact hashes, fixed-base ancestry, and V6-only committed/worktree scope. It does not require `HEAD` equality.

The Python self-test suite still contains `61` authority, source, DOM, inventory, geometry, capture, Git lifecycle, and artifact-hash tests; together with the `8` focused Node lifecycle tests, the bounded proposal has `69` executable self-tests. Its negative mutations reject:

- wrong baseline/reference hashes and changed source bytes;
- wrong approved base/tree and wrong V5 parent/tree/proposal tree;
- V5-style tall, tan, dashed planned cards;
- changed widget categories;
- controls outside `30–32px`;
- excessive control radius, border, padding contract, or adjacent gap;
- commit rows outside `44–48px` and desktop file rows outside `36–40px`;
- loose toolbar or detached commit-row adjacency;
- framed, rounded, surfaced sidebar panels;
- uppercase transformation or positive tracking;
- planned interactivity, pointer/active styling, missing status, and numbers;
- copied vendor marks, icon names, assets, repository data, and raster embedding;
- fabricated route, object ID, and file-history columns;
- overlap, clipping evidence, page overflow, extra horizontal overflow, and undersized mobile targets;
- committed or worktree scope escape.

The Git lifecycle test also proves that future V6-only descendants remain valid without requiring `HEAD` equality.

## Parser, path, secret, whitespace, and hash GREEN

Commands:

```bash
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v6/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/contract.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/widget-geometry-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/screenshot-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/artifact-hashes.json >/dev/null
node --check graphical-web-frontend/ux-proposals/repository-workspace-v6/probe-layout.mjs
node --check graphical-web-frontend/ux-proposals/repository-workspace-v6/test-probe-lifecycle.mjs
python3 - <<'PY'
import ast
from pathlib import Path
base = Path("graphical-web-frontend/ux-proposals/repository-workspace-v6")
for path in (base / "validate-proposal.py", base / "test_validate_proposal.py"):
    ast.parse(path.read_text(encoding="utf-8"))
print("Python parser checks passed")
PY
git diff --check
git status --short
```

`artifact-hashes.json` binds every bounded file except its own self-referential hash. The validator also rejects private absolute paths, suspicious credential material, non-UTF-8 text, carriage returns, tabs, trailing whitespace, missing final newlines, unexpected files, and copied reference raster formats.

## Morphology mapping summary

- **Preserved from V5:** content-first order, compact identity and workspace navigation, toolbar ownership, dominant file frame, integrated commit context, activity facts, and secondary sidebar placement.
- **Replaced from V5:** tall dashed tinted planned rectangles, bespoke current-ref block, oversized Refresh treatment, `64px` commit strip, `57.6px` file rows, and attached-looking sidebar composition.
- **Mapped to familiar categories:** branch selector, lightweight Branches and Tags destinations, input-like Go to file, Add file dropdown, muted-primary Clone / Code dropdown, and compact active Refresh.
- **Truthfully planned:** every unavailable silhouette or summary is muted, visibly `Planned`, inert, number-free, and paired with a concise external reason.
- **Omitted:** reference marks/assets/data, divergence notices, unsupported actions, numeric metrics, per-file history, descriptions, actors, timestamps, and ornamental treatment.

## Open human decisions

1. Approve or reject the compact familiar toolbar categories and grouping.
2. Approve or reject the muted planned silhouettes and concise external reasons.
3. Approve or reject the `28px` separation and unboxed sidebar treatment.
4. Approve or reject the mobile planned-control order in the sole labelled overflow.
5. If approved, explicitly authorize or decline a separate production implementation; V6 itself remains review-only.
