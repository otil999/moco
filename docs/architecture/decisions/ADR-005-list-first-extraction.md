# ADR-005: List-first extraction with per-adapter include manifests

## Status

Proposed

## Date

2026-12-02

## Context

The extractor must apply a root filter and an exclude list before writing
content. The external archivers support different native filtering mechanisms:

- 7-Zip can include entries from a list file (`-i@<file>`).
- UnRAR can include entries from a list file (`@<file>`) or use exclude masks.

The legacy Kotlin implementation listed archive content, built an include set,
wrote a temporary include file, and invoked the extractor with that file. It
also extracted through a temporary directory and moved the selected root
contents into the destination.

Two broad strategies are possible:

1. **List first, then extract only selected entries.**
2. **Extract everything to staging, then move only selected entries.**

The second strategy is simpler but writes excluded content, consumes
unnecessary disk and I/O, and still asks the archiver to process potentially
malicious excluded entries. The stakeholder selected safe defaults and an
exclude switch that "skips" content, which favors the first strategy.

## Decision Drivers

- Honor the exclude requirement at extraction time, not just at commit time.
- Avoid unnecessary disk usage and I/O for excluded content.
- Keep selection semantics uniform across 7-Zip and UnRAR.
- Validate paths before any extraction process runs.
- Use list files to avoid command-line length limits for large selections.
- Keep archiver-specific include syntax inside adapters.

## Considered Alternatives

### Alternative A — List, validate, select, then extract with an include manifest (selected)

**Advantages**

- Excluded content is not extracted.
- Selection is computed and validated before extraction.
- One selection model serves both archivers.
- List files avoid command-line length limits.
- The selection plan can be inspected and tested.

**Disadvantages**

- Requires a reliable listing parser per archiver.
- Requires a temporary manifest file and its cleanup.
- Holds the entry list in memory.
- Adds a second archiver invocation per run (list + extract).

**Risks**

- Listing output or encoding changes between tool versions.
- Manifest path/encoding differences between tools.
- Very large archives may consume significant memory.

**Operational implications**

- Two child processes per extraction (list, extract).
- Temporary manifest and staging must be cleaned up.
- Archive listing must succeed before any destination work.

### Alternative B — Extract everything to staging, then filter on commit

**Advantages**

- Simplest extraction command.
- No listing parser or manifest.
- The archiver handles all paths itself.

**Disadvantages**

- Excluded content is still extracted to staging.
- Higher disk and I/O usage.
- Malicious excluded entries are still processed.
- A corrupted excluded entry can fail the whole extraction even though the user
  excluded it.

**Risks**

- Disk exhaustion from large excluded content.
- Violates the spirit of "skip" and safe defaults.

**Operational implications**

- Larger temporary footprint; slower selective extractions.

### Alternative C — Use archiver-native exclude switches

**Advantages**

- No selection manifest.
- One extractor invocation.

**Disadvantages**

- 7-Zip and UnRAR use different exclude syntax and path semantics.
- Root-relative matching differs.
- Harder to validate paths before extraction.
- Tool-specific behavior leaks into the public contract.

**Risks**

- Inconsistent results between formats.
- Exclude patterns may not behave like the documented globs.

**Operational implications**

- Two filter translations to test and maintain.

### Alternative D — Implement decompression in Nushell

**Advantages**

- Full control over streaming and validation.
- No external archiver.

**Disadvantages**

- Reimplements complex, security-sensitive codecs.
- Contradicts the requirement that archivers are external applications.
- Impractical for RAR, 7z, and zip fidelity.

**Risks**

- Severe correctness and security risk.

**Operational implications**

- Huge implementation and maintenance burden.

### Alternative E — Stream entries and extract one by one

**Advantages**

- Low memory.
- Fine-grained control.

**Disadvantages**

- External archivers are not designed for per-file streaming through this
  interface.
- Would spawn many processes or require a persistent protocol.
- Much slower and more fragile.

**Risks**

- Process explosion; poor performance; inconsistent behavior.

**Operational implications**

- Unacceptable for large archives.

## Decision

Use a two-phase, list-first extraction pipeline.

### Phase 1 — Inspect and select

1. Resolve the archiver adapter (ADR-002).
2. Invoke the adapter's listing command.
3. Parse entries into `{ path, isDirectory, isLink, encrypted }`.
4. Normalize and validate every entry path (ADR-004).
5. Apply the root filter (ADR-003).
6. Apply excludes to relative paths and ancestors (ADR-003).
7. Reject duplicate/colliding or file/directory-conflicting paths (ADR-004).
8. Build the selection plan:
   - **selected files:** archive paths of all selected non-excluded files;
   - **selected empty directories:** directories with no archive descendants
     that are themselves selected and not excluded;
   - **skipped count:** entries excluded by root or exclude rules;
   - **manifest:** a temporary file containing selected archive paths.
9. If no files and no empty directories are selected, fail with `MOCO-E3004`.

### Phase 2 — Extract selected content

1. Create the staging directory and the manifest file in controlled locations.
2. Invoke the adapter's extract command with the manifest:
   - 7-Zip: `-i@<manifest>` with a UTF-8 manifest and `-scsUTF-8`;
   - UnRAR: `@<manifest>` with the encoding/switch required by the supported
     UnRAR version (the legacy reference used UTF-16LE with `-scu`).
3. The adapter translates normalized paths back to the separator form expected
   by the tool. The manifest contains archive paths (including the root
   prefix), not destination-relative paths.
4. Create selected empty directories explicitly after extraction, because list
   files primarily select files.
5. Do not pass directory paths recursively when a directory contains excluded
   descendants; select the individual files instead. This prevents an excluded
   child from being re-included by a parent directory include.
6. Verify that every selected file exists in staging after extraction. Missing
   files are an extraction failure (`MOCO-E2003`), not a silent skip.

### Manifest rules

- The manifest is generated by moco from validated archive paths; it is never
  taken directly from user input.
- It is written with the encoding required by the adapter.
- It is created in a controlled temporary location with a unique name.
- It is removed on success and on extraction failure.
- If commit fails and staging is preserved for recovery, the manifest may also
  be preserved and reported for diagnostics, or removed if it contains no
  sensitive data. The default is to remove it after use.
- The manifest format is one archive path per line. Paths containing newlines
  are impossible after path validation; newline/control characters are rejected
  by the path guard.

### Empty directories

- A directory is selected as an empty directory only when it has no archive
  descendants.
- A directory whose children are all excluded is not created.
- Empty directories are created in staging after extraction and then committed
  with the rest of the content.

## Consequences

**Positive**

- Excluded content is not extracted.
- The selection plan is explicit and testable.
- Root and exclude behavior is identical for both formats.
- Path validation happens before extraction.
- Manifest files avoid command-line length limits.

**Negative**

- Two archiver invocations per run.
- Listing parsers are version-sensitive.
- Entry lists and manifests add memory and temporary disk usage.
- Empty-directory handling needs explicit code.

**Trade-offs**

- Performance and I/O efficiency for selective extraction are preferred over
  the simplicity of full extraction and post-filtering.
- Uniform semantics are preferred over archiver-native exclude switches.
- The design accepts a listing parser risk in exchange for pre-extraction
  validation.

**New responsibilities**

- Maintain fixture tests for listing output of every supported tool version.
- Test manifest encoding and separator translation, including non-ASCII paths.
- Test empty-directory selection and excluded-descendant behavior.
- Clean up manifests and staging reliably.

**Operational impact**

- Selective extraction is faster and uses less temporary disk space.
- A listing failure prevents extraction and leaves the destination untouched.
- Large archives may use more memory during selection.

## Risks

| Risk | Mitigation |
|---|---|
| Listing output changes between tool versions. | Pin supported versions; parse defensively; fixture tests; fail closed. |
| Manifest encoding is wrong for a tool. | Adapter-specific tests; UTF-8 for 7-Zip, UTF-16LE/`-scu` for UnRAR; verify with non-ASCII paths. |
| Manifest paths use the wrong separator. | Adapter translates normalized paths; tests on Windows and non-Windows. |
| A selected directory include re-includes excluded children. | Select files individually; use directory includes only for genuinely empty directories. |
| Very large archives consume too much memory. | Document the limitation; consider streaming/spooling in a future ADR. |
| Solid 7z archives make selective extraction slower. | Accept; document that extraction time depends on the archive's block layout. |
| A missing selected file is silently ignored. | Compare selected files with staging after extraction; fail with `MOCO-E2003`. |
| Temporary manifest leaks sensitive names. | Use a controlled temp location; remove after use; do not log contents. |
| Empty directories are lost. | Track selected empty directories explicitly and create them in staging. |

## C4 References

- [C3 — Component Diagrams](../c4/03-component-diagrams.md): Archive Inspector, Selection Planner, Adapters, Process Runner.
- [Dynamic — Successful extraction](../c4/04-dynamic-diagrams.md): list → select → manifest → extract.
- [C2 — Container Diagram](../c4/02-container-diagram.md): child-process interactions.

## Related ADRs

- [ADR-002 — External archiver integration and format dispatch](ADR-002-external-archiver-integration.md)
- [ADR-003 — Root and exclude selection semantics](ADR-003-selection-semantics.md)
- [ADR-004 — Path safety and traversal protection](ADR-004-path-safety.md)
- [ADR-006 — Staging, commit, and conflict policy](ADR-006-staging-and-commit.md)
