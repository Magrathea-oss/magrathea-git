# Approved-change receipt — repository workspace V3 implementation

- Receipt ID: `BL-REQWEB-FORGE-UX-V3-APPROVAL-v1`
- Parent baseline: `BL-REQWEB-FORGE-UX-WIDGETS-ICONS-v1`
- Requirement: `REQ-WEB-003`
- Approved proposal revision: `49fad00`
- Recorded: 2026-08-22
- Status: approved for production implementation; validation and live acceptance pending

## Bounded user approval

> semantic icon è un mio progetto quindi la licenza c'è, procedi

The user identifies themself as the Semantic Icons project owner, confirms that the icon project is licensed, authorizes its use for Magrathea, and directs implementation to proceed. This removes the design-stage internal-use blocker recorded in the parent baseline for the approved V3 assets.

The inspected Semantic Icons checkout currently does not expose a repository-level license file or SPDX identifier. That metadata gap does not block this owner-authorized Magrathea implementation, but exact public-package license metadata remains `needs-review` until the license identifier/text is present in the source checkout or supplied separately. No third-party trademark-reviewed icon is admitted by this approval; V3 uses only generic original Semantic Icons artwork plus original Magrathea custom icons.

## Approved implementation boundary

Implement the review-only V3 repository workspace in the production graphical frontend, preserving its validated responsive hierarchy and exact truthful status distinctions:

- 8 live widgets;
- 4 derived-live widgets;
- 7 planned and non-interactive widgets;
- 5 byte-identical generic Semantic Icons assets;
- 12 original Magrathea forge icons;
- desktop 1440×900 and narrow 390×844 layouts;
- Magrathea tokens `#eef3ef`, `#0c776e`, and `#08282d`.

Live and derived values must come from the authorized repository detail, exact tree snapshot, complete bounded commit history, current pull-request collection, and exact project document. If a response is missing, incomplete, forbidden, stale, or unavailable, the corresponding widget must disclose that state and must not retain a stale number.

Planned widgets remain visibly labelled `Planned`, number-free, non-link, and non-button until an approved requirement and advertised backend relation exist. They include clone/access, branch/tag management, contributors/membership, Releases, external Jenkins-like checks, external Nexus-like artifacts, and governance/settings.

## Interaction clarification

- Following a repository opens its default Code workspace. The repository destination and active Code surface are one semantic browser destination, not two fabricated pages.
- The active current tab may be rendered non-interactive or may idempotently refresh; it is not required to invent a different URL or view.
- Every other active destination must use a trusted physical pointer and keyboard path, update to its canonical deep link, restore through Back/Forward/reload/direct open, and produce no related console or HTTP failure.

## Evidence and completion gates

Implementation is not complete until all of the following are satisfied at one pinned revision and deployed bundle:

1. the V3 production DOM, icons, provenance, responsive layout, and status semantics match the approved proposal;
2. current Cucumber glue executes the single refreshed `REQ-WEB-003` scenario without undefined steps;
3. frontend unit/build checks pass;
4. the strict live harness uses trusted physical input and destination-specific readiness without synthetic-click or early-settle false results;
5. live/derived widget values are verified against real HAL/JGit/SQLite responses;
6. planned widgets are proven inert and honest;
7. keyboard, focus, accessible naming, contrast, hit targets, and responsive non-overlap pass;
8. live screenshots are presented as implementation evidence;
9. ARC42 and the derived requirements appendix are reconciled;
10. an independent requirements-quality review returns PASS.
