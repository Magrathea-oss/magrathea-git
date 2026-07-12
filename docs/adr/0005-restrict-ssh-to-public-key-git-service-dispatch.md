# ADR 0005 — Restrict SSH to public-key Git service dispatch

## Status
Accepted

## Context
Git clients invoke server-side Git services through SSH exec requests. The required transport username is always `git`, so it cannot identify the application principal. Passing the exec string to a shell would create command- and path-injection risks.

## Decision
Accept only the exact SSH username `git`. Authenticate using an active SSH public key and map the accepted key to one application principal. Disable password and `none` authentication.

After authentication, accept only a strict grammar for:
- `git-upload-pack '<repository-path>'`; and
- `git-receive-pack '<repository-path>'`.

Never invoke a shell or concatenate a command line. Reject interactive shell, PTY, arbitrary exec, subsystems, forwarding, environment injection, and every unallowlisted Git service.

For each request: validate the username, authenticate key and session signature, parse the allowlisted command, canonicalize and resolve the repository path to a stable identity, authorize the current principal and operation, then execute the Git service. Default deny, and do not disclose a private repository or advertise its refs before read authorization.

Path handling must reject traversal, absolute paths, control/NUL characters, unsafe separators or normalization, and symlink escape. Mutations must be reauthorized at execution time.

## Consequences
Clone, fetch, and push work with standard SSH Git clients while the endpoint exposes no general shell. Key enrollment, revocation, host-key management, algorithm policy, rate limiting, and audit are mandatory operational concerns. The web-authentication bootstrap used to manage keys remains undecided.

## Alternatives Considered
- Use SSH username as application identity: rejected because the username is fixed to `git`.
- Dispatch through an operating-system shell: rejected because it expands the endpoint into a command-injection boundary.
- Permit password authentication or interactive SSH: rejected because neither is required for Phase 1 Git transport.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/concepts/ssh-public-key-identity.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/ssh-git-command-dispatch.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/authorization-boundaries.md`
