# ADR-007: Non-interactive error contract and diagnostics

## Status

Proposed

## Date

2026-12-02

## Context

The extractor is used by operators and by automation. It invokes external tools
that may ask for passwords, overwrite confirmation, or other input. A CLI that
can block on a prompt is unsafe for CI and scripts. The tool also needs a
predictable way to report failures so callers can react without parsing
free-form text.

The stakeholder selected safe defaults and a non-interactive model. The module
is a Nushell command, not a standalone executable, which constrains how process
exit codes can be produced.

## Decision Drivers

- Never hang waiting for input.
- Stable, machine-readable failure categories.
- Clear human-readable context for operators.
- No secrets in logs.
- Errors must not be confused with success output.
- The public contract must be implementable as a Nushell module.

## Considered Alternatives

### Alternative A — Non-interactive typed errors with stable codes (selected)

**Advantages**

- Safe for automation.
- Callers can branch on `MOCO-Exxxx` codes.
- Human-readable context remains available.
- No custom process termination from inside the module.
- Works with Nushell's `error make` and structured error data.

**Disadvantages**

- OS-level exit codes are limited to Nushell's non-zero behavior.
- Callers that only inspect exit codes cannot distinguish categories.
- Error codes become a compatibility surface.

**Risks**

- Code proliferation or inconsistent reuse.
- Callers may parse messages instead of codes.

**Operational implications**

- A wrapper can map codes to exit codes if needed.
- Errors include a remediation hint where possible.

### Alternative B — Interactive prompts

**Advantages**

- Flexible for interactive users.
- Can resolve conflicts case by case.

**Disadvantages**

- Blocks automation.
- Non-deterministic.
- Hard to test.

**Risks**

- CI jobs hang indefinitely.

**Operational implications**

- Unacceptable for the primary automation use case.

### Alternative C — Custom OS exit codes per category

**Advantages**

- Easy for shell scripts to branch on exit status.
- No message parsing.

**Disadvantages**

- A Nushell module command should not call `exit`, because that terminates the
  host shell.
- Requires a separate launcher executable to map errors.
- Exit-code assignments become another contract.

**Risks**

- Confusing behavior when the module is used interactively.
- Additional packaging.

**Operational implications**

- Better handled by an optional wrapper, not by the module itself.

### Alternative D — JSON errors on stdout

**Advantages**

- Easy for automation to parse.
- Rich structured context.

**Disadvantages**

- Pollutes stdout; conflicts with the success record.
- Nushell already provides structured errors.
- Requires a stable JSON schema in addition to error codes.

**Risks**

- Callers must distinguish success and error by inspecting content rather than
  the error channel.

**Operational implications**

- More contract surface than necessary.

### Alternative E — Generic errors with free-form messages

**Advantages**

- Fastest to implement.
- Flexible wording.

**Disadvantages**

- Automation must parse text.
- Messages change without notice.
- Hard to test.

**Risks**

- Fragile integrations; silent misinterpretation.

**Operational implications**

- Poor operability.

## Decision

### 1. Non-interactive behavior

The command must never prompt. Specifically:

- Pass an empty password switch to both archivers so a password request fails
  fast instead of waiting for input.
- Detect encrypted entries during listing when the adapter can see them and fail
  with `MOCO-E3001`.
- Header-encrypted archives that cannot be listed without a password fail during
  the listing phase. The adapter classifies the failure as `MOCO-E3001` when the
  tool output identifies encryption; otherwise it reports `MOCO-E2002` with the
  captured diagnostic.
- Do not read from stdin.
- Do not use interactive overwrite prompts; conflicts are handled by
  `--force` and preflight (ADR-006).

Password support is **not** part of v1. Adding `--password` requires a separate
decision because it changes the security and secret-handling model.

### 2. Success output

On success, the command returns a structured summary record:

```nu
{
  archive: string,
  destination: string,
  root: string | null,
  extracted_files: int,
  skipped_entries: int,
  overwritten_files: int,
  staging_removed: bool
}
```

Rules:

- The summary is the command's return value; it is not duplicated as ad-hoc
  prose on stdout.
- Archiver stdout is captured and is not forwarded to the caller's stdout.
- `--verbose` diagnostics go to stderr, not stdout.
- No log file is written.

### 3. Error shape

Failures use Nushell's `error make` with structured data:

```nu
error make {
  msg: "MOCO-E4001: destination conflicts prevent extraction",
  label: {
    text: "2 selected files already exist",
    span: (metadata $destination).span
  },
  data: {
    code: "MOCO-E4001",
    family: "conflict",
    context: {
      archive: "...",
      destination: "...",
      conflicts: ["a.txt", "b/c.txt"]
    }
  }
}
```

Rules:

- The message always starts with the stable code.
- `data.code` is the authoritative machine-readable value.
- `data.context` contains bounded, relevant context. Large lists are truncated
  with a count.
- The error does not contain passwords or full environment dumps.
- Unexpected internal failures are wrapped as `MOCO-E5000` with the original
  message in the context.

### 4. Error code catalog

Codes are grouped by family. New codes may be added within a family; existing
codes are not reused with a different meaning.

| Code | Family | Meaning |
|---|---|---|
| `MOCO-E1001` | Usage | Missing or invalid argument; invalid `--root` or `--exclude` shape. |
| `MOCO-E1002` | Usage | Unsupported archive format (extension). |
| `MOCO-E1003` | Input | Archive does not exist, is not a file, or is not readable. |
| `MOCO-E1004` | Input | Destination is invalid, is a file, or its parent is not writable. |
| `MOCO-E1005` | Usage | Invalid exclude pattern. |
| `MOCO-E2001` | Tool | Archiver path missing, not executable, or not the expected tool. |
| `MOCO-E2002` | Tool | Archive listing failed. |
| `MOCO-E2003` | Tool | Extraction failed or selected files are missing after extraction. |
| `MOCO-E3001` | Safety | Archive is encrypted; password support is not available. |
| `MOCO-E3002` | Safety | Unsafe archive entry (traversal, absolute path, link, invalid name, collision). |
| `MOCO-E3003` | Selection | Root is missing, is not a directory, or selects no entries. |
| `MOCO-E3004` | Selection | Selection is empty after root and excludes. |
| `MOCO-E3005` | Safety | Destination target traverses a symlink, junction, or reparse point. |
| `MOCO-E3006` | Safety | Path exceeds a platform limit. |
| `MOCO-E4001` | Conflict | Destination conflict without `--force`. |
| `MOCO-E4002` | Commit | Commit failed; rollback may have completed or staging may be preserved. |
| `MOCO-E5000` | Internal | Unexpected internal failure. |
| `MOCO-E5001` | Environment | Disk space or filesystem capacity failure during staging/commit. |

### 5. Process and channel behavior

- External processes are invoked with captured stdout/stderr.
- On a non-zero exit code, the adapter reports:
  - the tool name and resolved path;
  - the exit code;
  - a bounded stderr excerpt (for example, the last 20 lines or 4 KiB);
  - the failing phase (list, extract, commit).
- The command does not print a progress bar by default. Verbose output is
  opt-in and goes to stderr.
- The Nushell process exits non-zero on any error. The module does not call
  `exit`; a wrapper may map `data.code` to a custom OS exit code.
- Failure is fail-fast: the first phase that fails aborts the invocation. The
  only aggregation is the conflict list, which is collected during preflight.

### 6. Redaction and logging

- No passwords are accepted in v1, so no password redaction path is required
  yet; this must be revisited if password support is added.
- Do not log the manifest contents by default.
- Verbose output may include file names but must not dump full archive listings
  or environment variables.
- Error context may include the archive path, destination path, and conflicting
  target names; these are necessary for diagnosis.

## Consequences

**Positive**

- Automation never blocks on a prompt.
- Failures are categorized consistently.
- Success output is separate from diagnostics.
- Operators get actionable context without exposing secrets.
- A wrapper can translate codes to OS exit codes if needed.

**Negative**

- Callers that only use OS exit codes cannot distinguish failures.
- Error codes become a compatibility surface.
- Nushell error shaping is less familiar than plain stderr text.
- Header-encrypted archives may be classified as a generic listing failure when
  the tool output is ambiguous.

**Trade-offs**

- Structured errors are preferred over custom exit codes because the module
  must not terminate the host shell.
- Fail-fast is preferred over collecting and reporting multiple unrelated
  errors.
- A bounded diagnostic excerpt is preferred over dumping full tool output.

**New responsibilities**

- Maintain the error-code catalog and tests for representative messages.
- Keep adapter output parsing defensive and bounded.
- Document how wrappers can map `data.code` to exit codes.
- Revisit the model if password support is ever added.

**Operational impact**

- CI can treat any non-zero exit as failure and optionally inspect the code.
- Interactive users see a concise error with context.
- Verbose mode is available for diagnosing tool failures.

## Risks

| Risk | Mitigation |
|---|---|
| Error codes change meaning. | Treat them as stable; add new codes instead of reusing; record changes in an ADR. |
| Header-encrypted archives are misclassified. | Match known tool diagnostics; otherwise report listing failure with context. |
| Error messages leak sensitive paths. | Include only necessary paths; do not dump manifests or environments. |
| A future password option creates a secret-handling risk. | Require a new ADR covering secret input, redaction, and process arguments. |
| Callers parse messages instead of codes. | Document `data.code` as authoritative; provide examples. |
| Archiver stderr is huge or binary. | Bound the excerpt; sanitize control characters. |
| Nushell error behavior changes. | Pin the minimum version; test the error shape. |

## C4 References

- [C3 — Component Diagrams](../c4/03-component-diagrams.md): Diagnostics and Error Reporter, Process Runner, Adapters.
- [Dynamic — Extraction failure](../c4/04-dynamic-diagrams.md): error propagation and cleanup.
- [C2 — Container Diagram](../c4/02-container-diagram.md): public interfaces and safety responsibilities.

## Related ADRs

- [ADR-001 — Standalone Nushell module and CLI contract](ADR-001-standalone-nushell-module.md)
- [ADR-002 — External archiver integration and format dispatch](ADR-002-external-archiver-integration.md)
- [ADR-006 — Staging, commit, and conflict policy](ADR-006-staging-and-commit.md)
