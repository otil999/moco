# Dynamic Diagrams

> **Status:** Proposed. These flows follow [ADR-003](../decisions/ADR-003-selection-semantics.md),
> [ADR-004](../decisions/ADR-004-path-safety.md), [ADR-005](../decisions/ADR-005-list-first-extraction.md),
> [ADR-006](../decisions/ADR-006-staging-and-commit.md), and [ADR-007](../decisions/ADR-007-error-contract.md).

## 1. Successful extraction with root and excludes

This is the primary flow. The archive is listed before anything is written to
the destination. Only selected entries are extracted, into a staging directory,
and committed after a conflict preflight.

```mermaid
C4Dynamic
    title Successful extraction — root and excludes applied

    Person(operator, "Operator / Automation")
    Container(cli, "CLI Facade", "Nushell")
    Component(resolver, "Archiver Resolver", "Nushell")
    Component(inspector, "Archive Inspector", "Nushell")
    Component(pathguard, "Path Guard", "Nushell")
    Component(globmatcher, "Glob Matcher", "Nushell")
    Component(planner, "Selection Planner", "Nushell")
    Component(staging, "Staging and Commit Manager", "Nushell")
    Component(zip, "7-Zip Adapter", "Nushell")
    Component(runner, "Process Runner", "Nushell")
    System_Ext(sevenzip, "7-Zip CLI", "Process")
    System_Ext(fs, "Local File System", "Archive, staging, destination")

    RelIndex(1, operator, cli, "moco extract mod.7z ./out --root Data --exclude 'Textures/**/*.tmp,Meshes/**/*.bak'")
    RelIndex(2, cli, resolver, "Resolve .7z to the 7-Zip adapter; validate the archiver path")
    RelIndex(3, cli, inspector, "Inspect the archive")
    RelIndex(4, inspector, zip, "Request the raw entry list")
    RelIndex(5, zip, runner, "Run 7za list with UTF-8 output")
    RelIndex(6, runner, sevenzip, "Spawn the 7-Zip process with an argv array")
    RelIndex(7, sevenzip, fs, "Read the archive")
    RelIndex(8, inspector, pathguard, "Normalize and validate every entry path")
    RelIndex(9, cli, planner, "Plan the selection")
    RelIndex(10, planner, globmatcher, "Match excludes against root-relative paths")
    RelIndex(11, planner, staging, "Preflight destination conflicts")
    RelIndex(12, staging, fs, "Check selected target paths")
    RelIndex(13, planner, zip, "Build the include manifest and extract plan")
    RelIndex(14, zip, runner, "Run 7za extract with the include manifest")
    RelIndex(15, runner, sevenzip, "Spawn the 7-Zip process")
    RelIndex(16, sevenzip, fs, "Write only selected entries to staging")
    RelIndex(17, cli, staging, "Commit the selected root contents")
    RelIndex(18, staging, fs, "Move files to the destination; remove staging")
    RelIndex(19, cli, operator, "Return the structured summary")

    UpdateLayoutConfig($c4ShapeInRow="4", $c4BoundaryInRow="1")
```

### Error handling in this flow

| Failure point | Behavior |
|---|---|
| Archive missing or unreadable | Fail before listing; `MOCO-E1003`. |
| Archiver path missing/invalid | Fail before listing; `MOCO-E2001`. |
| Archive cannot be listed | Fail before selection; `MOCO-E2002`. |
| Unsafe entry path | Fail before extraction; `MOCO-E3002`. |
| Destination target traverses a symlink/junction | Fail before extraction; `MOCO-E3005`. |
| Path exceeds the platform limit | Fail before extraction; `MOCO-E3006`. |
| Root not found or not a directory | Fail before extraction; `MOCO-E3003`. |
| Selection is empty | Fail before extraction; `MOCO-E3004`. |
| Destination conflict | Fail before extraction; `MOCO-E4001`. |
| Extraction failure | Remove staging; destination unchanged; `MOCO-E2003`. |
| Disk space exhausted | Remove staging where possible; `MOCO-E5001`. |
| Commit failure | Attempt rollback; preserve staging if rollback is incomplete; `MOCO-E4002`. |

## 2. Conflict detected without `--force`

The safe default is to leave the destination untouched when a selected file
already exists.

```mermaid
C4Dynamic
    title Conflict preflight — no overwrite without --force

    Person(operator, "Operator / Automation")
    Container(cli, "CLI Facade", "Nushell")
    Component(planner, "Selection Planner", "Nushell")
    Component(staging, "Staging and Commit Manager", "Nushell")
    System_Ext(fs, "Local File System", "Destination")

    RelIndex(1, operator, cli, "moco extract mod.zip ./out")
    RelIndex(2, cli, planner, "Build the selection plan")
    RelIndex(3, planner, staging, "Preflight target paths")
    RelIndex(4, staging, fs, "Check whether selected files already exist")
    RelIndex(5, staging, planner, "Return the conflict list")
    RelIndex(6, planner, cli, "Abort before extraction")
    RelIndex(7, cli, operator, "MOCO-E4001 with conflicts; no destination writes")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

Notes:

- `--force` changes the preflight result from an error to an allowed overwrite
  for the selected files. It never deletes unrelated destination files.
- The preflight is advisory with respect to concurrent writers. The commit
  re-checks at move time and reports a conflict if the destination changed.

## 3. Unsafe archive entry rejected

An archive entry that could escape the staging directory is rejected before any
extraction command runs.

```mermaid
C4Dynamic
    title Unsafe entry — fail closed before extraction

    Person(operator, "Operator / Automation")
    Container(cli, "CLI Facade", "Nushell")
    Component(inspector, "Archive Inspector", "Nushell")
    Component(pathguard, "Path Guard", "Nushell")
    System_Ext(sevenzip, "7-Zip CLI", "Process")

    RelIndex(1, operator, cli, "moco extract untrusted.7z ./out")
    RelIndex(2, cli, inspector, "Inspect the archive")
    RelIndex(3, inspector, sevenzip, "List entries")
    RelIndex(4, inspector, pathguard, "Validate each entry path")
    RelIndex(5, pathguard, inspector, "Reject traversal, absolute path, link, or collision")
    RelIndex(6, inspector, cli, "Return a safety error")
    RelIndex(7, cli, operator, "MOCO-E3002 with the offending entry; nothing extracted")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

The guard rejects, at minimum:

- Absolute paths, drive-letter paths, and UNC paths.
- `..` path segments that would escape the root.
- Empty, NUL-containing, or control-character paths.
- Symbolic-link and hard-link entries.
- Duplicate normalized paths and case-insensitive collisions on Windows.
- Windows-invalid names, alternate data streams, and reserved device names.

## 4. Archiver failure and cleanup

```mermaid
C4Dynamic
    title Extraction failure — staging cleanup, destination unchanged

    Person(operator, "Operator / Automation")
    Container(cli, "CLI Facade", "Nushell")
    Component(planner, "Selection Planner", "Nushell")
    Component(zip, "7-Zip Adapter", "Nushell")
    Component(runner, "Process Runner", "Nushell")
    Component(staging, "Staging and Commit Manager", "Nushell")
    System_Ext(sevenzip, "7-Zip CLI", "Process")
    System_Ext(fs, "Local File System", "Archive, staging, destination")

    RelIndex(1, operator, cli, "moco extract corrupt.7z ./out")
    RelIndex(2, cli, planner, "Build the selection plan")
    RelIndex(3, planner, zip, "Extract selected entries to staging")
    RelIndex(4, zip, runner, "Run the extraction command")
    RelIndex(5, runner, sevenzip, "Spawn the 7-Zip process")
    RelIndex(6, sevenzip, fs, "Read archive; write partial staging output")
    RelIndex(7, sevenzip, runner, "Non-zero exit code and stderr")
    RelIndex(8, runner, zip, "Return the process result")
    RelIndex(9, zip, cli, "Translate to MOCO-E2003")
    RelIndex(10, cli, staging, "Clean up staging")
    RelIndex(11, staging, fs, "Remove the staging directory")
    RelIndex(12, cli, operator, "Report failure; destination unchanged")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

If the failure happens during **commit** rather than extraction, the staging
directory is retained when rollback cannot be completed, and the error includes
the staging path. This is the documented exception to cleanup, chosen to avoid
data loss.

## 5. Flow invariants

1. No destination writes occur before inspection, validation, selection, and
   conflict preflight.
2. Only validated, selected entries are passed to the archiver.
3. The archiver never receives the destination path; it receives the staging
   path.
4. External processes are non-interactive and are invoked without a shell.
5. Any unsafe entry aborts the whole invocation; the tool does not silently
   skip it.
6. A successful invocation removes staging; an extraction failure removes
   staging; an incomplete commit preserves staging for recovery.
