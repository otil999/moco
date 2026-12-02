# C1 — System Context

> **Status:** Proposed. See [ADR-001](../decisions/ADR-001-standalone-nushell-module.md) and
> [ADR-002](../decisions/ADR-002-external-archiver-integration.md).

## 1. Purpose

The system is **moco**, a standalone archive extractor implemented as a Nushell
module. It accepts one archive, applies an optional archive-internal root and an
optional exclude list, and extracts the selected content into a required
destination directory.

The system does **not** implement archive codecs. It orchestrates external
archiver applications and owns the surrounding safety, selection, and commit
logic.

## 2. System context diagram

```mermaid
C4Context
    title System Context — moco Archive Extractor

    Person(operator, "Operator / Automation", "Runs moco from a shell, script, or CI job")

    System(moco, "moco Archive Extractor", "Nushell module that validates, selects, extracts, and commits archive content")

    System_Ext(sevenzip, "7-Zip CLI", "External archiver for .zip and .7z archives")
    System_Ext(unrar, "UnRAR CLI", "External archiver for .rar archives")
    System_Ext(fs, "Local File System", "Source archive, transient staging area, and destination directory")

    Rel(operator, moco, "Runs moco extract <archive> <destination> ...", "CLI")
    Rel(moco, sevenzip, "Lists and extracts .zip/.7z entries", "Child process")
    Rel(moco, unrar, "Lists and extracts .rar entries", "Child process")
    Rel(moco, fs, "Reads archive metadata; creates staging; commits files", "Filesystem APIs")
    Rel(sevenzip, fs, "Reads the source archive; writes extracted files to staging", "Filesystem")
    Rel(unrar, fs, "Reads the source archive; writes extracted files to staging", "Filesystem")

    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

## 3. Actors

| Actor | Type | Responsibility |
|---|---|---|
| Operator | Primary person | Supplies the archive, destination, root, excludes, and archiver paths; reviews success/error output. |
| Automation / CI caller | Secondary system actor | Invokes the command non-interactively and consumes the structured result or error code. |

The operator and automation are shown as one context actor because they use the
same CLI contract. Their difference is operational: automation requires
non-interactive behavior, stable errors, and no prompts.

## 4. External systems

| External system | Purpose | Communication | Notes |
|---|---|---|---|
| 7-Zip CLI (`7za`/`7z`/`7zz`) | List and extract `.zip` and `.7z`. | Child process with argument array; stdout/stderr captured. | The bundled `7za.exe` 24.09 supports `.7z`/`.zip` but **not** `.rar`. |
| UnRAR CLI (`UnRAR`/`unrar`) | List and extract `.rar`. | Child process with argument array; stdout/stderr captured. | Required because the bundled 7-Zip build has no RAR support. |
| Local file system | Store the source archive, staging directory, manifest, and destination. | Filesystem APIs and archiver child processes. | The archive is untrusted input; the destination is user-controlled state. |
| Nushell runtime | Host and execute the module. | `nu` process. | A runtime prerequisite rather than an interacting system; detailed in the deployment view. |

## 5. System boundary

Inside the **moco** boundary:

- CLI argument parsing and contract validation.
- Format dispatch and archiver path resolution.
- Archive entry listing, normalization, and validation.
- Root selection and exclude matching.
- Conflict preflight.
- Staging, commit, cleanup, and overwrite policy.
- Error classification and user-facing diagnostics.

Outside the **moco** boundary:

- Archive decompression codecs (owned by 7-Zip and UnRAR).
- The operating system and file system semantics.
- The calling shell, scheduler, or CI system.
- The existing `gui/` application.

## 6. Key relationships

| Source | Target | Purpose | Mechanism |
|---|---|---|---|
| Operator / Automation | moco | Request an extraction. | `moco extract` command. |
| moco | 7-Zip CLI | Enumerate and extract `.zip`/`.7z` entries. | Child process; arguments passed without a shell. |
| moco | UnRAR CLI | Enumerate and extract `.rar` entries. | Child process; arguments passed without a shell. |
| moco | Local file system | Read the archive; write staging; commit the destination. | Filesystem APIs. |
| 7-Zip / UnRAR | Local file system | Read archive bytes; write selected files to staging. | Filesystem. |

## 7. Assumptions

- The caller has a Nushell `0.117.0` or newer runtime.
- The archive is a local file; no network or remote storage is involved.
- Format selection is by file extension; magic-byte detection is out of scope.
- One archive is processed per invocation.
- The caller supplies usable archiver paths, or the platform defaults resolve.
- The destination is on a writable volume with enough free space for the
  extracted content plus staging overhead.

## 8. Out of scope

- The existing Kotlin/JavaFX GUI under `gui/`.
- Creating, updating, testing, or repairing archives.
- Password or header-encrypted archives.
- Multi-volume, split, or self-extracting archives.
- Automatic download or installation of archivers.
- Preserving the archive's root directory level at the destination.
- Deleting destination files that are not part of the selected extraction.

## 9. Related decisions

- [ADR-001 — Standalone Nushell module and CLI contract](../decisions/ADR-001-standalone-nushell-module.md)
- [ADR-002 — External archiver integration and format dispatch](../decisions/ADR-002-external-archiver-integration.md)
- [ADR-007 — Non-interactive error contract](../decisions/ADR-007-error-contract.md)
