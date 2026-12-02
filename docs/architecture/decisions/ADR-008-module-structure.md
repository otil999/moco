# ADR-008: Module structure, public API, and test seams

## Status

Proposed

## Date

2026-12-02

## Context

The extractor is a Nushell module, not a single throwaway script. The
architecture defines distinct responsibilities: CLI validation, path safety,
glob matching, selection, archiver adapters, process execution, staging, commit,
and diagnostics. Putting all of that in one file would make the security-critical
path guard and the tool-specific adapters difficult to test and evolve.

The public surface must stay small: callers should depend on `moco extract`, not
on internal functions. The module must remain easy to copy, review, and test
without a build step.

## Decision Drivers

- Separate security-critical pure logic from I/O and external processes.
- Keep tool-specific quirks inside adapters.
- Make the public contract explicit and stable.
- Enable unit tests without spawning archivers.
- Enable integration tests with fixture archives.
- Avoid a compiled plugin or a second language.
- Keep the module understandable for a small tool.

## Considered Alternatives

### Alternative A — Facade plus internal modules (selected)

**Advantages**

- Clear boundaries matching the C3 component view.
- Pure path/glob/selection logic is easy to test.
- Adapters isolate tool-specific flags and parsers.
- The public command stays small.
- No build step.

**Disadvantages**

- More files and imports.
- Nushell module paths and export rules must be followed carefully.
- Internal refactoring must preserve the facade.

**Risks**

- Import cycles or module-loading quirks.
- Over-fragmentation for a small tool.

**Operational implications**

- The module is distributed as a directory, not a single file.
- Tests can import internal modules directly.

### Alternative B — Single-file module

**Advantages**

- Easiest to copy.
- No import graph.

**Disadvantages**

- Becomes a monolith as safety and adapter logic grows.
- Hard to test pure functions in isolation.
- Tool-specific code mixes with CLI and staging.

**Risks**

- Security regressions in a large file.
- Difficult code review.

**Operational implications**

- Simple distribution, poor maintainability.

### Alternative C — Multiple independent scripts

**Advantages**

- Each script is small.
- Easy to run individually.

**Disadvantages**

- No single public command.
- Duplicated argument parsing and error handling.
- Weak contract for automation.

**Risks**

- Inconsistent behavior between scripts.

**Operational implications**

- Callers must know which script to invoke.

### Alternative D — Compiled Nushell plugin

**Advantages**

- Potentially faster.
- Strong typing in Rust.

**Disadvantages**

- Requires Rust toolchain and binary distribution.
- Overkill for a local CLI.
- Contradicts the simple Nushell requirement.

**Risks**

- Build and distribution complexity.

**Operational implications**

- Platform-specific binaries.

## Decision

### 1. Proposed layout

```text
moco.nu                     # Public facade: exports "moco extract"
lib/
  args.nu                   # Argument validation and normalized options
  errors.nu                 # Error codes, error construction, redaction
  process.nu                # Process Runner: argv-based external execution
  archive.nu                # Entry model, inspection orchestration
  path-guard.nu             # Normalization, traversal/link/collision checks
  glob.nu                   # Glob parsing and matching
  selection.nu              # Root/exclude selection and manifest planning
  staging.nu                # Staging, preflight, commit, rollback, cleanup
  archivers/
    mod.nu                  # Adapter registry and format dispatch
    sevenzip.nu             # 7-Zip adapter
    unrar.nu                # UnRAR adapter
tests/
  fixtures/                 # Small archive fixtures and expected results
  unit/                     # Path guard, glob, selection tests
  integration/              # End-to-end CLI tests
```

This is a proposal. File names may change during implementation as long as the
component boundaries and public command remain intact.

### 2. Public API

- The only supported public command is `moco extract`.
- `moco --help` or a `moco` help command may be added for discoverability.
- Internal modules are **not** a stable API. Callers must not import
  `lib/*` directly.
- The public command signature is defined in ADR-001.
- The success record and error codes are defined in ADR-007.
- A module version constant and the minimum Nushell version are exposed in help
  output.

### 3. Dependency rules

1. `moco.nu` (facade) may import all internal modules.
2. Internal modules must not import `moco.nu`.
3. `path-guard.nu`, `glob.nu`, and selection calculations are pure: no process
   spawning, no filesystem writes.
4. `process.nu` is the only module that starts external processes.
5. `archivers/*` build argv arrays and parse captured output; they do not write
   to the destination or choose staging paths.
6. `staging.nu` is the only module that mutates the destination.
7. `errors.nu` has no feature dependencies; every module may use it.
8. Adapters share a common conceptual contract:
   - `list <archive> -> raw entries`
   - `extract <archive> <staging> <manifest> -> process result`
   The exact Nushell signatures may use records/closures, but the contract must
   remain consistent across adapters.

### 4. Data contracts

Shared records are passed between modules instead of loose tuples:

| Record | Fields (conceptual) |
|---|---|
| Options | `archive`, `destination`, `root`, `excludes`, `sevenzip`, `unrar`, `force`, `verbose` |
| Entry | `archive_path`, `relative_path`, `kind` (`file`, `directory`, `link`), `encrypted` |
| Selection | `files`, `empty_directories`, `skipped`, `manifest_path`, `conflicts` |
| ProcessResult | `exit_code`, `stdout`, `stderr`, `duration_ms` |
| Summary | Fields defined in ADR-007 |

The exact field names may be refined during implementation, but the concepts
and ownership must remain.

### 5. Test seams

- **Pure unit tests:** path normalization and rejection, glob parsing/matching,
  root stripping, ancestor exclusion, duplicate/collision detection, selection
  empty rules.
- **Adapter unit tests:** command construction and parsing from captured
  listing output. No archiver process is needed for parser tests.
- **Process Runner tests:** use a controlled helper process (for example, a
  small Nushell script) to verify argv handling, captured streams, and non-zero
  exit codes.
- **Integration tests:** invoke `nu -c 'use moco.nu *; moco extract ...'` against
  fixture archives. Cover:
  - `.zip`, `.7z`, `.rar`;
  - root stripping;
  - comma-separated excludes, `**`, ancestor matching;
  - empty directories;
  - non-ASCII paths;
  - conflicts and `--force`;
  - unsafe entries;
  - encrypted archives;
  - missing archiver;
  - extraction failure cleanup.
- **Manual/platform tests:** Windows primary; one Linux/macOS smoke test with
  platform archivers.

### 6. Error and version ownership

- `lib/errors.nu` owns the error-code catalog and message formatting.
- Adapters translate tool failures into the appropriate `MOCO-Exxxx` code but do
  not define new public codes without updating the catalog.
- The facade is responsible for the top-level error boundary and the success
  summary.
- The minimum Nushell version is documented and tested; a version bump requires
  a review of module syntax and imports.

## Consequences

**Positive**

- Clear separation between pure validation, tool adapters, and filesystem
  mutation.
- Security-critical logic can be tested exhaustively without spawning tools.
- The public API stays small.
- Tool-specific changes are localized.
- No build or compiled-plugin dependency.

**Negative**

- More files and imports than a single script.
- Nushell module loading and export behavior must be handled carefully.
- Internal refactoring has a small coordination cost.

**Trade-offs**

- Maintainability and testability are preferred over a single-file distribution.
- Source-based distribution is accepted; a compiled plugin is rejected as
  overkill.
- The facade remains thin so the public contract is easy to audit.

**New responsibilities**

- Keep the public command signature stable.
- Enforce dependency rules in review.
- Maintain fixture archives and integration tests.
- Keep `errors.nu` as the single source of error codes.
- Document the proposed layout and any deviations.

**Operational impact**

- Distribution includes a module directory.
- Users import the module and call `moco extract`.
- Internal modules can be inspected and tested without a build step.

## Risks

| Risk | Mitigation |
|---|---|
| Nushell module import cycles. | Enforce the dependency rules; keep the facade as the only top-level importer. |
| Over-fragmentation slows development. | Merge files if a boundary proves unnecessary, but preserve component responsibilities. |
| Public callers import internal modules. | Document internals as unsupported; keep the facade sufficient. |
| Nushell version changes break imports. | Pin the minimum version; test on it; review changes. |
| Test fixtures become stale or platform-specific. | Keep fixtures small; generate them deterministically; document tool versions. |
| Error codes spread across modules. | Centralize in `errors.nu`; review new codes. |
| Pure functions accidentally perform I/O. | Code review and dependency rules; keep process/filesystem modules separate. |

## C4 References

- [C2 — Container Diagram](../c4/02-container-diagram.md): the single module container.
- [C3 — Component Diagrams](../c4/03-component-diagrams.md): component responsibilities and dependency rules.
- [C1 — System Context](../c4/01-system-context.md): public actor interaction.

## Related ADRs

- [ADR-001 — Standalone Nushell module and CLI contract](ADR-001-standalone-nushell-module.md)
- [ADR-005 — List-first extraction with include manifests](ADR-005-list-first-extraction.md)
- [ADR-007 — Non-interactive error contract](ADR-007-error-contract.md)
