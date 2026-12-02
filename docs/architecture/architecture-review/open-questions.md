# Open Questions

> **Status:** Proposed architecture. Last updated: 2026-12-02.
>
> Answered questions are recorded here for traceability. Open questions must be
> resolved before the related ADR is accepted or before the affected feature is
> implemented.

## 1. Answered during discovery

| ID | Question | Answer | Date | Reflected in |
|---|---|---|---|---|
| AQ-01 | Is the extractor standalone or integrated with the GUI? | Standalone CLI only; `gui/` is out of scope. | 2026-12-02 | ADR-001 |
| AQ-02 | How many archives per invocation? | Exactly one. | 2026-12-02 | ADR-001 |
| AQ-03 | How are archivers located and selected? | `--sevenzip` and `--unrar`; `.rar` → UnRAR, `.zip`/`.7z` → 7-Zip. | 2026-12-02 | ADR-002 |
| AQ-04 | What is the exclude syntax? | Comma-separated glob list. | 2026-12-02 | ADR-003 |
| AQ-05 | What does the root folder do? | Strip the root and move its contents to the destination. | 2026-12-02 | ADR-003 |
| AQ-06 | What are the safety defaults? | No overwrite without `--force`; staging; cleanup; traversal protection. | 2026-12-02 | ADR-004, ADR-006 |
| AQ-07 | How is the tool packaged? | Nushell module. | 2026-12-02 | ADR-001, ADR-008 |

## 2. Open questions

| ID | Question | Impact | Proposed default | Status |
|---|---|---|---|---|
| OQ-01 | Should the public command be `moco extract`, or a more specific name such as `moco-extract` or `unpack`? | Naming, docs, distribution; no architecture impact. | Keep `moco extract` as the working name. | Open |
| OQ-02 | Should v1 include `--dry-run` to print the selection without extracting? | Improves safety and testability; adds CLI surface. | Not in v1; consider immediately after the selection planner exists. | Open |
| OQ-03 | Should password-protected archives be supported? | Security, secret handling, CLI surface. | No; encrypted archives fail with `MOCO-E3001`. Requires a future ADR. | Open |
| OQ-04 | Should symlink/hardlink extraction be supported with an explicit opt-in? | Compatibility with link-heavy archives; security. | No; reject links in v1. Future ADR. | Open |
| OQ-05 | Should one invocation accept multiple archives or a glob? | Batch convenience vs conflict/error complexity. | No; one archive per invocation. | Open |
| OQ-06 | Should multi-volume or self-extracting archives be supported? | Format support and tool invocation complexity. | No; fail with unsupported format. | Open |
| OQ-07 | Should format detection use magic bytes instead of the extension? | Robustness for misnamed archives; adds parsing. | No; extension-based dispatch in v1. | Open |
| OQ-08 | What are the exact non-Windows archiver names and discovery rules (`7z`, `7zz`, `unrar`)? | Cross-platform usability. | PATH lookup for `7z`, `7zz`, `unrar`; explicit paths always win. Confirm during implementation. | Open |
| OQ-09 | How is the module distributed/installed? | User onboarding, versioning. | Copy the module directory; document `use`/`source` usage. | Open |
| OQ-10 | What is the minimum supported Nushell version? | Compatibility testing. | `0.117.0` (the tested version). Confirm before release. | Open |
| OQ-11 | Should a thin wrapper map `MOCO-Exxxx` codes to custom OS exit codes? | Shell/CI ergonomics. | No wrapper in v1; document the error codes. | Open |
| OQ-12 | Should exclude patterns support negation (`!pattern`)? | Expressive power vs predictability. | No; unsupported in v1. | Open |
| OQ-13 | Should destination symlinks/junctions be supported? | Compatibility with common deployment layouts vs escape risk. | No; reject target paths through links in v1. Future ADR. | Open |
| OQ-14 | Are the proposed ADRs approved as accepted? | Implementation gate. | All remain `Proposed` until explicit approval. | Open — blockers |
| OQ-15 | Should the destination be created automatically if it does not exist? | CLI ergonomics; atomic commit. | Yes, create at commit time if the parent is writable; fail if the parent is missing. Confirm. | Open |
| OQ-16 | Should case-insensitive matching follow the OS or the destination filesystem? | Exclude/root behavior on case-sensitive directories mounted on Windows (and vice versa). | Follow the destination platform default: Windows case-insensitive, elsewhere case-sensitive. Confirm. | Open |
| OQ-17 | Should the tool support archives containing only empty directories? | Edge-case behavior. | Yes, if the empty directories are selected; otherwise fail with `MOCO-E3004`. | Open |
| OQ-18 | Should `--verbose` include the exact archiver command line? | Diagnosability vs path/secret exposure. | Include the tool path and flags, but not manifest contents or environment. | Open |
| OQ-19 | Should the tool verify archiver versions at startup? | Clearer errors vs brittleness. | No strict version gate; validate presence and report tool failures. | Open |
| OQ-20 | Should the tool support a configurable temp/staging root for constrained environments? | Deployment flexibility vs same-volume guarantee. | No; staging must be a sibling of the destination. | Open |

**Status note:** "Open" means the question is not permanently decided; the
proposed default applies to v1 and is reflected in the relevant ADR. A future
change that affects structure, security, data handling, or the public contract
requires a new or updated ADR.

## 3. Blocking questions

The following must be resolved before implementation starts:

1. **OQ-14 — ADR approval.** No ADR is accepted yet.
2. **OQ-10 — Minimum Nushell version.** The module syntax and error behavior
   depend on it.
3. **OQ-16 — Case sensitivity policy.** It affects root/exclude matching and
   collision detection.
4. **OQ-15 — Destination creation.** It affects preflight and the atomic commit
   path.

## 4. Resolution process

- A question that changes system structure, security, data handling, or the
  public contract requires a new ADR or an update to the relevant proposed ADR
  **before** it is accepted.
- A purely cosmetic or documentation question may be resolved in the README.
- When an open question is resolved, update this table and the affected ADRs,
  C4 views, and risk register in the same change.
- Do not implement a behavior that is still marked open; choose a safe default
  or stop and ask.
