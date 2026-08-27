# Repository Workspace V4 flat-icon grammar

## Status and provenance

This is an original, review-only icon set for `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`. Every symbol was authored for this V4 proposal in [`icons.svg`](./icons.svg). No V3 icon geometry, third-party asset, vendor mark, or proprietary silhouette was copied or traced.

[`icon-inventory.json`](./icon-inventory.json) is the exact machine-readable inventory. It binds the sprite SHA-256, every symbol ID, every role, and every size used in the two proposal pages.

## Drawing rules

- **Grid:** every symbol uses `viewBox="0 0 24 24"`.
- **Registered sizes:** icons render only at `16`, `20`, or `24` CSS pixels.
- **Stroke:** `1.75` units, rounded caps, and rounded joins.
- **Color:** `currentColor`; page context supplies the Magrathea palette.
- **Fill:** normally none. Restrained solid circles are used only as waypoints or endpoints.
- **Shape:** open paths and simple geometry; no decorative tile, badge frame, dimensional edge, or enclosing app-icon plate.
- **Effects:** no gradient, SVG filter, CSS filter, shadow, texture, raster image, mask, or animation.
- **Meaning:** icons supplement visible words. Every nontrivial action and navigation destination keeps a visible text label at every viewport.
- **State:** status is always written in text. Color and icon shape never carry status alone.

## Size registration

| Size | Use |
|---|---|
| `16px` | planned-slot wayfinding and compact location context |
| `20px` | navigation, state, and action labels |
| `24px` | identity and factual-summary anchors |

Arbitrary intermediate sizes are not permitted. Mobile does not shrink action icons or remove their labels; layout capacity is handled by wrapping active controls and a clearly labelled horizontal roadmap for inert planned slots.

## Symbol inventory

| Semantic ID | Symbol ID | Geometry | Used sizes |
|---|---|---|---|
| `orbit` | `icon-orbit` | open orbital paths with waypoints | `24` |
| `collection` | `icon-collection` | collection folder and content rules | `16`, `20`, `24` |
| `repository` | `icon-repository` | repository document and spine | `24` |
| `code` | `icon-code` | code chevrons and slash | `20` |
| `commit` | `icon-commit` | history line and commit node | `20`, `24` |
| `pull-request` | `icon-pull-request` | directed review path and nodes | `20`, `24` |
| `contributors` | `icon-contributors` | two person outlines | `16` |
| `issue` | `icon-issue` | issue ring and endpoint | `16` |
| `pipeline` | `icon-pipeline` | connected process nodes | `16` |
| `release` | `icon-release` | release tag | `16` |
| `artifact` | `icon-artifact` | wireframe package | `16` |
| `branch` | `icon-branch` | diverging ref path | `16`, `20` |
| `clone` | `icon-clone` | transfer arrow and open tray | `16` |
| `settings` | `icon-settings` | governance sliders | `16` |
| `refresh` | `icon-refresh` | open directional arcs | `20` |
| `file` | `icon-file` | document and content rules | `20` |
| `folder` | `icon-folder` | folder outline | `20` |
| `add` | `icon-add` | add cross and open contextual corners | `20` |

## Automated enforcement

`validate-proposal.py` parses the SVG and rejects forbidden effect elements or attributes, noncanonical view boxes, inconsistent stroke grammar, unknown symbols, unregistered render sizes, inventory/hash drift, and icon-only actions. `probe-layout.mjs` verifies the rendered icon instances and visible labels in desktop and mobile Chrome captures.
