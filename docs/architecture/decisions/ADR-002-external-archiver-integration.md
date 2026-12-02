# ADR-002: External archiver integration and format dispatch

## Status

Proposed

## Date

2026-12-02

## Context

`docs/project.md` requires extraction of `.zip`, `.7z`, and `.rar` using
external archiver applications whose locations are supplied as CLI arguments.
The repository contains:

- `7za.exe` 24.09 (x86), which lists `.7z` and `.zip` formats but **does not
  support RAR**.
- `UnRAR.exe` 7.11 (x64), which supports RAR.

The legacy Kotlin extractor (`gui/.../Archives.kt`) used `.rar` → UnRAR and
`.zip`/`.7z` → 7-Zip. The stakeholder confirmed two explicit archiver paths and
format dispatch.

The architecture must avoid shell injection, handle tool-specific output, and
remain non-interactive. It must also work when the bundled Windows binaries are
not available.

## Decision Drivers

- Correct format support with the binaries already present.
- Explicit, overridable archiver locations per the requirement.
- No shell interpolation or command injection.
- Predictable behavior in automation.
- Isolate tool-specific quirks behind adapters.
- Keep platform defaults convenient without hiding configuration.

## Considered Alternatives

### Alternative A — Two adapters with extension dispatch (selected)

`.zip`/`.7z` → 7-Zip adapter; `.rar` → UnRAR adapter.

**Advantages**

- Matches the actual capabilities of the bundled tools.
- Keeps each tool's flags, encoding, and output parsing isolated.
- Allows independent replacement or version updates.
- Mirrors the proven legacy dispatch.

**Disadvantages**

- Two command builders and two output parsers to maintain.
- Two tools to resolve and validate.
- Format support may differ between tool versions.

**Risks**

- Parsing output from two tools is more brittle.
- A future 7-Zip build with RAR support could make the split unnecessary, but
  that is not the current reality.

**Operational implications**

- Users may need to supply two paths.
- `.zip`/`.7z` and `.rar` invocations exercise different code paths.
- Tests need fixtures for both tools.

### Alternative B — One 7-Zip binary for all formats

**Advantages**

- One tool and one parser.
- Simplest user configuration.

**Disadvantages**

- The bundled `7za.exe` cannot extract RAR.
- Replacing it with a RAR-capable build changes the distribution and licensing
  assumptions.
- A single parser must handle format-specific differences anyway.

**Risks**

- Users would receive "unsupported format" failures for `.rar` despite the
  requirement.
- Bundling a different binary may have licensing implications.

**Operational implications**

- The distribution must ship or require a RAR-capable 7-Zip build.

### Alternative C — Per-format CLI arguments

Separate `--zip`, `--sevenzip`, and `--rar` arguments.

**Advantages**

- Maximum explicit control.
- Allows different binaries for `.zip` and `.7z`.

**Disadvantages**

- Larger public surface.
- More validation and documentation.
- Most users only have one 7-Zip binary.

**Risks**

- Accidental misconfiguration; confusing help output.

**Operational implications**

- More arguments for automation to manage.

### Alternative D — Configuration file

**Advantages**

- No repeated CLI arguments.
- Central configuration for many invocations.

**Disadvantages**

- Adds hidden state and a file format.
- Contradicts the requirement that locations are set by CLI arguments.
- Creates precedence questions (CLI vs file vs environment).

**Risks**

- Misconfiguration is harder to see in a single invocation.

**Operational implications**

- Requires configuration file discovery, validation, and documentation.

### Alternative E — Shell command strings

**Advantages**

- Easiest to prototype.

**Disadvantages**

- Command injection risk from archive and destination paths.
- Quoting differences across platforms.
- Harder to test deterministically.

**Risks**

- Security vulnerability; rejected.

**Operational implications**

- Unacceptable for untrusted paths.

## Decision

Use two external archiver adapters with extension-based dispatch:

| Format | Adapter | Tool |
|---|---|---|
| `.zip` | 7-Zip Adapter | `7za`, `7z`, or `7zz` |
| `.7z` | 7-Zip Adapter | `7za`, `7z`, or `7zz` |
| `.rar` | UnRAR Adapter | `UnRAR` or `unrar` |
| other | none | Fail with `MOCO-E1002` |

### Path resolution

1. `--sevenzip <path>` and `--unrar <path>` always take precedence.
2. On Windows, if an argument is omitted, use a sibling binary next to the
   module if present (`7za.exe`, `UnRAR.exe`).
3. On non-Windows, if an argument is omitted, look up `7z`/`7zz` and `unrar` on
   `PATH`; if not found, fail with an actionable `MOCO-E2001`.
4. Validate that the resolved path exists and is a file before invoking it.
5. Do not download, install, or silently substitute a different tool.

### Invocation rules

- Invoke tools through the Process Runner using an argument array; never build a
  shell command string.
- Capture stdout, stderr, and the exit code.
- Pass non-interactive switches, including an empty password switch, so a
  password-protected or header-encrypted archive fails instead of prompting.
- Do not pass the destination path to the archiver; pass the staging path only.
- Do not forward archiver output to stdout by default. Forward selected
  diagnostics to stderr only with `--verbose`.
- Translate non-zero exit codes into `MOCO-E2003` (extraction) or
  `MOCO-E2002` (listing), retaining a bounded, redacted stderr excerpt.

### Adapter command intent

The exact flags must be verified by adapter tests against the supported tool
versions. The intended commands are:

**7-Zip list**

```text
7za l -ba -slt -sccUTF-8 -p <archive>
```

- `-slt` provides technical entry blocks.
- `-sccUTF-8` requests UTF-8 console output.
- `-p` with no password suppresses an interactive password prompt and causes
  encrypted headers to fail fast.

**7-Zip extract**

```text
7za x -y -bd -p -scsUTF-8 -o<staging> -i@<manifest> <archive>
```

- `-i@<manifest>` limits extraction to the selected entries.
- `-scsUTF-8` declares the manifest encoding.
- `-bd` disables progress output.
- Verbose mode may add a bounded output level; it must not interfere with
  parsing.

**UnRAR list**

```text
UnRAR lt -scu -p <archive>
```

- Technical listing is used to obtain path and type information, including
  directory entries.
- `-scu` selects Unicode output.
- `-p` with no password suppresses the password prompt.

**UnRAR extract**

```text
UnRAR x -y -o+ -ol- -scu -p -op<staging> <archive> @<manifest>
```

- `@<manifest>` limits extraction to selected entries.
- `-ol-` skips symbolic links.
- `-o+` overwrites within the controlled staging directory only.
- `-p` with no password suppresses the password prompt.
- Manifest encoding must be compatible with the adapter; the legacy reference
  used UTF-16LE for UnRAR and UTF-8 for 7-Zip. Fixture tests must confirm the
  exact behavior of the supported versions.

## Consequences

**Positive**

- Correct RAR support with the available tools.
- Tool-specific behavior is contained in adapters.
- CLI overrides are explicit and testable.
- No shell injection surface.

**Negative**

- Higher implementation and test effort than a single tool.
- Two version-dependent parsers.
- Users may need two archiver paths.

**Trade-offs**

- Adapter duplication is accepted in exchange for isolation and correctness.
- Platform defaults are convenient but secondary to explicit CLI paths.
- Tool output parsing remains a risk; the architecture chooses fail-closed
  translation rather than guessing.

**New responsibilities**

- Maintain adapter fixtures and version compatibility notes.
- Keep the include-manifest encoding and command flags correct per tool.
- Document the `--sevenzip`/`--unrar` resolution order.
- Review archiver licensing before distributing binaries.

**Operational impact**

- A missing or incompatible archiver prevents only the formats that need it.
- Tool errors surface as stable `MOCO-Exxxx` codes with context.
- No interactive prompts can block an automated job.

## Risks

| Risk | Mitigation |
|---|---|
| Archiver output format changes between versions. | Pin supported versions in tests; parse defensively; fail with a clear error instead of guessing. |
| The bundled 7-Zip cannot handle RAR. | Mandatory UnRAR adapter for `.rar`; document clearly. |
| Archiver licensing restricts redistribution. | Review licenses before packaging; allow explicit external paths. |
| Manifest encoding is wrong for a tool. | Fixture tests for UTF-8/UTF-16LE and non-ASCII paths; fail closed on encoding errors. |
| A tool hangs waiting for input. | Empty-password/non-interactive switches; detect encryption during listing; document timeout as a future improvement. |
| Non-Windows tool names differ. | Explicit `--sevenzip`/`--unrar`; PATH lookup for common names; actionable error. |
| Archiver writes a link that escapes staging. | Reject link entries before extraction; UnRAR `-ol-`; link entries are never added to the 7-Zip manifest. |

## C4 References

- [C1 — System Context](../c4/01-system-context.md): 7-Zip and UnRAR external systems.
- [C2 — Container Diagram](../c4/02-container-diagram.md): child-process communication.
- [C3 — Component Diagrams](../c4/03-component-diagrams.md): Archiver Resolver, 7-Zip Adapter, UnRAR Adapter, Process Runner.
- [Deployment Diagram](../c4/05-deployment-diagram.md): external tool processes.

## Related ADRs

- [ADR-001 — Standalone Nushell module and CLI contract](ADR-001-standalone-nushell-module.md)
- [ADR-004 — Path safety and traversal protection](ADR-004-path-safety.md)
- [ADR-005 — List-first extraction with include manifests](ADR-005-list-first-extraction.md)
- [ADR-007 — Non-interactive error contract](ADR-007-error-contract.md)
