# ADR-001: Standalone Nushell module with a single-archive CLI contract

## Status

Proposed

## Date

2026-12-02

## Context

`docs/project.md` requires a universal archive extractor implemented in a
Nushell script. The repository already contains a Kotlin/JavaFX application
under `gui/`, but the requested tool is a separate command-line utility. The
stakeholder confirmed that the new extractor is standalone, processes exactly
one archive per invocation, and is packaged as a Nushell module.

The tool must be usable both interactively and from automation. That requires a
stable command surface, deterministic non-interactive behavior, and a
structured result that callers can consume. It must not depend on the GUI or
modify it.

## Decision Drivers

- Nushell is a hard requirement from `docs/project.md`.
- The extractor must be independent of the existing GUI.
- One archive per invocation keeps the contract and failure model simple.
- Automation needs a stable, non-interactive interface.
- The implementation should be maintainable and testable without a compiled
  build step.
- The architecture must avoid over-engineering for a single local CLI.

## Considered Alternatives

### Alternative A — Standalone Nushell module with `moco extract` (selected)

**Advantages**

- Meets the Nushell requirement directly.
- Provides a stable public command and a clear boundary for tests.
- Allows internal modules for path safety, selection, adapters, and staging.
- No compilation, packaging service, or daemon.
- Independent of `gui/`.

**Disadvantages**

- Nushell module conventions and error behavior must be learned and documented.
- Distribution is source-based rather than a single native executable.
- Some language/runtime limitations may require workarounds.

**Risks**

- Nushell version drift could break module imports or signatures.
- Callers may expect a standalone binary rather than a module.

**Operational implications**

- The caller needs a compatible `nu` runtime.
- The module can be versioned alongside the repository.
- Testing requires Nushell and fixture archives.

### Alternative B — Single Nushell script invoked as `nu extract.nu`

**Advantages**

- Simplest possible packaging.
- Easy to copy and run.

**Disadvantages**

- Weak public API and poor testability.
- Logic tends to become a monolith.
- Harder to expose a stable command surface or reusable internal functions.

**Risks**

- The script becomes difficult to maintain as safety and adapter logic grows.

**Operational implications**

- Callers invoke `nu extract.nu` instead of a module command.
- No clean contract for automation or future reuse.

### Alternative C — Integrate extraction into the existing GUI

**Advantages**

- Reuses the existing Kotlin extraction logic.
- One application for users.

**Disadvantages**

- Contradicts the standalone CLI requirement.
- Couples the new tool to JavaFX and the GUI release cycle.
- The GUI cannot be used from CI or shell automation.

**Risks**

- Scope creep and regression risk in the existing application.

**Operational implications**

- Requires JVM and GUI dependencies.
- Does not satisfy the CLI use case.

### Alternative D — Implement in another language and wrap it for Nushell

**Advantages**

- Stronger standard libraries for globbing or process control.
- Potentially easier packaging as a binary.

**Disadvantages**

- Violates the explicit Nushell implementation requirement.
- Adds a build toolchain and a second runtime.

**Risks**

- Rejection by the stakeholder; unnecessary complexity.

**Operational implications**

- Requires a compiler and binary distribution in addition to Nushell.

## Decision

Implement `moco` as a standalone Nushell module with a public `moco extract`
command.

The command accepts:

```text
moco extract <archive> <destination>
    [--root <path>]
    [--exclude <glob>[,<glob>...]]
    [--sevenzip <path>]
    [--unrar <path>]
    [--force]
    [--verbose]
```

Rules:

1. Exactly one archive is processed per invocation.
2. `<archive>` and `<destination>` are required positional arguments.
3. The command is non-interactive and returns either a structured summary
   record or a typed Nushell error with a `MOCO-Exxxx` code.
4. The module is the only public surface; internal modules are not a stable API.
5. The existing `gui/` application is out of scope and is not modified.
6. The initial target runtime is Nushell `0.117.0`, the version used for the
   initial architecture and probes; the final minimum version is an open
   question (OQ-10).

Detailed error and exit behavior is defined in ADR-007. Format dispatch and
archiver resolution are defined in ADR-002.

## Consequences

**Positive**

- Clear, scriptable interface for operators and automation.
- A single deployable unit with no service or database.
- Internal components can be tested independently through the module.
- The GUI remains unaffected.

**Negative**

- Callers need Nushell rather than a native executable.
- The public command signature becomes a compatibility surface.
- Nushell-specific constraints (error handling, module imports) shape the
  implementation.

**Trade-offs**

- Simplicity and directness are preferred over a multi-language or
  service-based design.
- One archive per invocation is less convenient than batch extraction, but it
  keeps conflict handling and error reporting unambiguous.

**New responsibilities**

- Maintain the public CLI contract and version it deliberately.
- Document the minimum Nushell version.
- Provide module-level tests and fixture-based integration tests.

**Operational impact**

- No daemon, no port, no service account, no network.
- Invocations are independent; callers manage concurrency and destination
  races.
- The module can be copied or installed as source files.

## Risks

| Risk | Mitigation |
|---|---|
| Nushell version drift breaks the module. | Pin the documented minimum; run tests on the supported version; keep imports simple. |
| The public command surface changes unintentionally. | Treat the signature as a contract; record changes in a new ADR. |
| Module distribution is awkward for non-Nushell users. | Document installation/use; optionally provide a thin launcher later through a separate decision. |
| Single-archive scope is too narrow. | Revisit only with a new requirement and ADR; do not silently add batch behavior. |

## C4 References

- [C1 — System Context](../c4/01-system-context.md): system boundary and actors.
- [C2 — Container Diagram](../c4/02-container-diagram.md): single `moco` container.
- [C3 — Component Diagrams](../c4/03-component-diagrams.md): CLI Facade.
- [Deployment Diagram](../c4/05-deployment-diagram.md): Nushell runtime.

## Related ADRs

- [ADR-002 — External archiver integration and format dispatch](ADR-002-external-archiver-integration.md)
- [ADR-007 — Non-interactive error contract](ADR-007-error-contract.md)
- [ADR-008 — Module structure and public API](ADR-008-module-structure.md)
