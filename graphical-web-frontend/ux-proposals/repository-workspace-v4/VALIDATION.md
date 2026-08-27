# Repository Workspace V4 validation evidence

## Boundary

- Receipt: `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`
- Receipt SHA-256: `30bb96a97f8cfacd13bd0a25af140596107c1a34400d12bfbfd1761ffe65b90c`
- Base commit: `8894c36dab6032d982c61aba7dac29dd0624fd8a`
- Base tree: `ab80c486cee5852be7dd871fce65e0975cccbbec`
- Result: **review-only proposal validated; production not approved; `REQ-WEB-003` remains partial**

## Meaningful RED

Before the V4 directory existed, this proposal-level gate was run:

```bash
proposal='graphical-web-frontend/ux-proposals/repository-workspace-v4'
test -f "$proposal/index.html" \
  && test -f "$proposal/validate-proposal.py" \
  && python3 "$proposal/validate-proposal.py"
```

Result: exit `1` after printing `RED gate: V4 proposal contract must exist and expose its validator target`. The approved V4 page and validator target were absent. No production file was changed to obtain RED.

## GREEN browser probe and captures

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v4/probe-layout.mjs
```

Result:

- PASS `index.html` at `1440x900`: document `1440x1011`, twelve labelled active controls, eight inert planned slots.
- PASS `index.html` at `390x844`: document `390x1641`, twelve labelled active controls, eight inert planned slots.
- PASS `collection.html` at `1440x900`: document `1440x900`, five labelled active controls, no unrelated planned slots.
- PASS `collection.html` at `390x844`: document `390x950`, five labelled active controls, no unrelated planned slots.
- PASS: no unintended page overflow, overlap, clipped labels, blocked controls, wrong palette/data, active planned slots, numeric planned content, or sub-`44px` mobile active target.

The planned mobile roadmaps are the only intentional horizontal overflow containers. Each is visibly labelled, remains in its owning control zone, and contains structurally inert slots.

## GREEN static validation

```bash
python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py
```

Result:

- PASS receipt hash, base commit, and base tree.
- PASS two static HTML pages and exact control inventory.
- PASS eighteen original flat SVG symbols at registered `16`/`20`/`24` pixel sizes.
- PASS eight visibly `Planned`, reasoned, number-free, inert slots.
- PASS exact captured facts, Magrathea palette, contrast, exclusions, path hygiene, and secret hygiene.
- PASS screenshot dimensions and SHA-256 inventory.
- PASS V4-only repository scope and tracked diff check.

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

Result: PASS with no parser output or generated repository cache.

## Screenshot inventory

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-desktop-1440x900.png` | `4f5856612fc728ba906054505a5633c06dc417629b5e3a94917ea3609f5f3c29` |
| `captures/repository-code-mobile-390x844.png` | `f427170db706fdcb436f4be0bc17ca6a2a2b6b6145965b7266d5492bdb26da1f` |
| `captures/repository-collection-desktop-1440x900.png` | `8ed2eb0bf6e8c36f9209d3e914fa44ffd498606aa688e4d4fdd150767898ea71` |
| `captures/repository-collection-mobile-390x844.png` | `f822a5ae3f9fbbd676667bb68071e8ae2ac91f202e26fbe2ee039ea145f3118d` |

The machine-readable authority is [`screenshot-inventory.json`](./screenshot-inventory.json).

## Scope, whitespace, and hygiene

- `git status --short --untracked-files=all`: only `graphical-web-frontend/ux-proposals/repository-workspace-v4/**` is present.
- `git diff --check`: PASS for tracked content.
- `git diff --no-index --check /dev/null <each V4 text artifact>`: no whitespace errors.
- Private-path and credential-pattern scan across non-PNG V4 artifacts: PASS.
- No commit was created.

`datasetRecordingRequested:false`
