# Architecture Risks

> **Status:** Proposed architecture. Review date: 2026-12-02.
>
> This register covers risks that remain after the proposed design. Risks that
> are fully eliminated by the design are not listed as open risks; their
> controls are referenced instead.

## 1. Risk summary

| ID | Risk | Likelihood | Impact | Status |
|---|---|---|---|---|
| R-01 | Archiver output parsing breaks across tool versions. | Medium | High | Open — mitigate with fixtures and defensive parsing. |
| R-02 | 7-Zip/UnRAR licensing or redistribution constraints. | Medium | High | Open — legal review required before bundling. |
| R-03 | Archive traversal or link escape. | Low | Critical | Mitigated by design — path guard, link rejection, staging. |
| R-04 | Commit into an existing destination is partially applied. | Medium | High | Open — rollback and staging retention reduce impact. |
| R-05 | Glob semantics differ from user expectations. | High | Medium | Open — document the subset and examples. |
| R-06 | Case sensitivity and Unicode normalization cause collisions or misses. | Medium | Medium | Open — platform-aware matching and tests. |
| R-07 | Encrypted archives are unsupported in v1. | Medium | Medium | Accepted limitation — fail closed; future ADR. |
| R-08 | Large archives exhaust memory or temporary disk. | Medium | High | Open — document limits; future streaming/spooling. |
| R-09 | Destination symlinks/junctions are rejected. | Medium | Medium | Accepted limitation — future opt-in ADR. |
| R-10 | Long paths exceed OS limits. | Medium | Medium | Open — detect and fail with `MOCO-E3006`. |
| R-11 | A tool hangs waiting for input. | Low | High | Mitigated by design — non-interactive switches and encryption detection. |
| R-12 | Non-Windows archivers are missing or named differently. | Medium | Medium | Open — explicit paths and PATH lookup; document. |
| R-13 | Concurrent writers invalidate conflict preflight. | Medium | Medium | Open — re-check at move time; report conflicts. |
| R-14 | Disk space is insufficient for staging. | Medium | High | Open — fail and clean up; document space requirement. |
| R-15 | Nushell runtime version drift breaks the module. | Medium | Medium | Open — pin minimum version and test. |
| R-16 | 32-bit `7za.exe` limits very large archive handling. | Low | Medium | Open — document; allow a different 7-Zip binary via `--sevenzip`. |
| R-17 | Scope creep into the GUI or archive creation. | Low | Medium | Controlled — ADR-001 and README state out-of-scope items. |
| R-18 | The name `moco` conflicts with the existing GUI project identity. | Medium | Low | Open — naming question. |

## 2. Risk details

### R-01 — Archiver output parsing breaks across tool versions

- **Description:** The adapters parse 7-Zip `-slt` output and UnRAR technical
  listings. Vendors may change formatting, encoding, or field names.
- **Affected elements:** Archive Inspector, 7-Zip Adapter, UnRAR Adapter.
- **Mitigation:**
  - Pin supported tool versions and record them in the README.
  - Keep parsers defensive: required fields only, clear failure when absent.
  - Maintain captured-output fixtures for each supported version.
  - Fail closed with `MOCO-E2002` rather than guessing.
- **Residual risk:** A user-supplied newer tool may fail until the adapter is
  updated.

### R-02 — Archiver licensing or redistribution constraints

- **Description:** The repository contains `UnRAR.exe` and `7za.exe`. Their
  licenses may restrict redistribution or require notices. The architecture
  allows explicit paths, but bundling still needs review.
- **Affected elements:** Distribution, deployment.
- **Mitigation:**
  - Review 7-Zip and UnRAR licenses before distributing binaries.
  - Keep archiver paths configurable so users can supply their own tools.
  - Include required notices if binaries are shipped.
- **Residual risk:** Legal review is outside the engineering scope; it must be
  completed before release.

### R-03 — Archive traversal or link escape

- **Description:** A malicious archive could try to write outside the staging or
  destination directory, or create links that escape later.
- **Affected elements:** Path Guard, Archive Inspector, Staging Manager.
- **Mitigation:**
  - Validate every entry before extraction (ADR-004).
  - Reject absolute paths, `..`, links, invalid Windows names, and collisions.
  - Extract into staging; commit with containment checks.
  - UnRAR `-ol-`; exclude link entries from 7-Zip manifests.
- **Residual risk:** Parser gaps or platform-specific path rules could miss a
  variant; keep the path-safety test suite adversarial.

### R-04 — Commit into an existing destination is partially applied

- **Description:** Merging into an existing directory requires per-file moves.
  A failure midway can leave some files committed and others not.
- **Affected elements:** Staging and Commit Manager.
- **Mitigation:**
  - Preflight conflicts before extraction.
  - Move files one at a time with no-clobber semantics.
  - Back up overwritten files in force mode.
  - Attempt rollback; preserve staging and report its path if rollback is
    incomplete.
- **Residual risk:** A hard process kill or disk failure can prevent rollback.
  The staging directory is the recovery artifact.

### R-05 — Glob semantics differ from user expectations

- **Description:** Users may expect `*.tmp` to match recursively or expect full
  regex/Nushell glob behavior.
- **Affected elements:** Glob Matcher, CLI help.
- **Mitigation:**
  - Document the supported subset and the requirement for `**`.
  - Provide examples in `--help` and the README.
  - Test every supported token and edge case.
- **Residual risk:** Some users will still be surprised; clear errors help.

### R-06 — Case sensitivity and Unicode normalization

- **Description:** Archive paths may use different case or Unicode normalization
  forms. Windows is case-insensitive by default; Linux is case-sensitive.
- **Affected elements:** Path Guard, Glob Matcher, Selection Planner, Commit.
- **Mitigation:**
  - Match case-insensitively on Windows and case-sensitively elsewhere.
  - Reject case-insensitive collisions on Windows.
  - Test non-ASCII names and common Unicode normalization cases.
- **Residual risk:** Exotic normalization or filesystem-specific behavior may
  still cause false collisions.

### R-07 — Encrypted archives are unsupported in v1

- **Description:** Users may expect password support. Header-encrypted archives
  cannot be listed without a password.
- **Affected elements:** Adapters, error contract.
- **Mitigation:**
  - Fail fast with `MOCO-E3001`; never prompt.
  - Document the limitation.
  - Add password support only through a new ADR covering secret handling.
- **Residual risk:** Some users cannot use the tool for encrypted archives.

### R-08 — Large archives exhaust memory or temporary disk

- **Description:** The selection plan holds all entries in memory and writes a
  manifest. Large archives may consume significant memory; staging doubles the
  selected content footprint.
- **Affected elements:** Selection Planner, Staging Manager.
- **Mitigation:**
  - Document the memory/disk requirements.
  - Bound error output and avoid unnecessary copies.
  - Consider streaming/spooling in a future ADR.
- **Residual risk:** Very large archives may fail due to resource limits.

### R-09 — Destination symlinks/junctions are rejected

- **Description:** The v1 path guard rejects destination targets whose existing
  ancestors are symlinks, junctions, or reparse points.
- **Affected elements:** Path Guard, Staging Manager.
- **Mitigation:**
  - Clear `MOCO-E3005` error with the offending path.
  - Document the limitation.
  - Revisit with an opt-in policy that validates link targets.
- **Residual risk:** Some legitimate deployment layouts are unsupported.

### R-10 — Long paths exceed OS limits

- **Description:** Deep archive paths or long destination paths may exceed
  Windows limits or filesystem limits.
- **Affected elements:** Path Guard, Commit.
- **Mitigation:**
  - Detect and fail with `MOCO-E3006`; do not truncate.
  - Document OS configuration requirements.
- **Residual risk:** Users may need to enable long-path support or choose a
  shorter destination.

### R-11 — A tool hangs waiting for input

- **Description:** Password prompts or confirmation prompts can block an
  automated job.
- **Affected elements:** Process Runner, Adapters.
- **Mitigation:**
  - Empty-password/non-interactive switches.
  - Detect encrypted entries during listing.
  - Capture output; never attach the terminal to the tool.
- **Residual risk:** A tool version may ignore the flags; a timeout policy is a
  future improvement.

### R-12 — Non-Windows archivers are missing or named differently

- **Description:** The bundled binaries are Windows-only. Linux/macOS users may
  have `7z`, `7zz`, or `unrar` with different names or behavior.
- **Affected elements:** Archiver Resolver, Deployment.
- **Mitigation:**
  - Explicit `--sevenzip`/`--unrar`.
  - PATH lookup for common names.
  - Actionable `MOCO-E2001` with the attempted paths.
- **Residual risk:** Some platforms may require custom tool builds.

### R-13 — Concurrent writers invalidate conflict preflight

- **Description:** Another process can create or modify a destination file
  between preflight and commit.
- **Affected elements:** Staging Manager.
- **Mitigation:**
  - Re-check at move time.
  - Use no-clobber moves in no-force mode.
  - Report a commit conflict instead of overwriting silently.
- **Residual risk:** Callers must coordinate concurrent writes to the same
  destination.

### R-14 — Disk space is insufficient for staging

- **Description:** Staging requires roughly the selected content size in
  addition to the archive.
- **Affected elements:** Staging Manager.
- **Mitigation:**
  - Fail with `MOCO-E5001` when the filesystem reports exhaustion.
  - Clean up staging on failure.
  - Document the space requirement.
- **Residual risk:** Space can be consumed by other processes after preflight.

### R-15 — Nushell runtime version drift

- **Description:** Module syntax, imports, error shaping, or external-command
  behavior may change between Nushell versions.
- **Affected elements:** Entire module.
- **Mitigation:**
  - Document and test against Nushell `0.117.0`.
  - Keep imports and signatures simple.
  - Review version upgrades deliberately.
- **Residual risk:** A future Nushell release may require changes.

### R-16 — 32-bit 7-Zip limits very large archive handling

- **Description:** The bundled `7za.exe` is x86. Very large archives or memory-
  intensive codecs may hit 32-bit limits.
- **Affected elements:** 7-Zip Adapter, Deployment.
- **Mitigation:**
  - Allow `--sevenzip` to point to a 64-bit build.
  - Document the bundled binary's architecture.
- **Residual risk:** Default Windows users may hit limits on huge archives.

### R-17 — Scope creep into the GUI or archive creation

- **Description:** The repository contains an existing GUI and archiver
  binaries; it may be tempting to extend the tool into those areas.
- **Affected elements:** Scope, release.
- **Mitigation:**
  - README and ADR-001 state out-of-scope items.
  - Any expansion requires a new ADR and approval.
- **Residual risk:** Low, with explicit boundaries.

### R-18 — The name `moco` conflicts with the existing GUI identity

- **Description:** `moco` currently refers to the mod-coordinator application.
  Reusing the name for the extractor may confuse users and documentation.
- **Affected elements:** Naming, CLI help, distribution.
- **Mitigation:**
  - Treat the name as a working name; see open questions.
  - If renamed, update the module, command, and docs consistently.
- **Residual risk:** Low; naming does not affect the architecture.

## 3. Risk review triggers

Re-review this register when:

- an ADR is accepted or superseded;
- an archiver version is upgraded;
- a new platform is supported;
- password, symlink, multi-volume, or batch support is proposed;
- the commit or staging strategy changes;
- the module is packaged for distribution.
