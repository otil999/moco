# ADR-006: Staging, commit, conflict, and cleanup policy

## Status

Proposed

## Date

2026-12-02

## Context

The stakeholder selected safe defaults:

- Refuse to overwrite existing files unless `--force` is given.
- Extract to a staging directory and move only on success.
- Clean up staging on failure.
- Reject archive traversal outside the destination.

The destination is often an existing directory (for example, a game or mod
directory), so the commit may need to merge selected files into existing
content. The destination may also be missing, in which case creation should be
as atomic as possible.

## Decision Drivers

- Protect existing destination data.
- Avoid partial results when extraction fails.
- Keep behavior non-interactive and predictable.
- Support merging into an existing destination without deleting unrelated
  files.
- Make conflicts visible before extraction.
- Keep staging on the same volume as the destination for efficient moves.
- Provide a recovery path if commit fails.

## Considered Alternatives

### Alternative A — Staging, preflight, no overwrite unless `--force` (selected)

**Advantages**

- Destination is untouched if inspection, selection, or extraction fails.
- Conflicts are reported before extraction.
- Merging preserves unrelated destination files.
- Behaviour is scriptable and deterministic.
- Supports rollback with backups for overwritten files.

**Disadvantages**

- Requires temporary disk space for the selected content.
- Commit into an existing directory is not fully atomic.
- Backup/rollback logic adds complexity.

**Risks**

- Disk exhaustion during staging.
- Commit failure can leave a partially merged destination.
- Destination symlinks or concurrent writers can invalidate preflight.

**Operational implications**

- Roughly twice the selected content size is needed temporarily.
- A failed extraction leaves no destination changes.
- A failed commit may preserve staging for recovery.

### Alternative B — Direct extraction into the destination

**Advantages**

- Fastest path.
- No staging space.
- Simple implementation.

**Disadvantages**

- Partial writes are visible on failure.
- Conflicts and unsafe entries may be discovered too late.
- Rollback is unreliable.
- Overwrites happen before the user can review conflicts.

**Risks**

- Data loss and corrupted destination state.

**Operational implications**

- Unacceptable for safe defaults.

### Alternative C — Interactive conflict prompts

**Advantages**

- User decides per conflict.
- Flexible for ad-hoc use.

**Disadvantages**

- Not usable from automation or CI.
- Can hang unattended jobs.
- Hard to test deterministically.

**Risks**

- Jobs block indefinitely.

**Operational implications**

- Contradicts the non-interactive contract (ADR-007).

### Alternative D — Always overwrite

**Advantages**

- Simple and fast.
- No conflict preflight.

**Disadvantages**

- Destroys existing data without consent.
- Violates the selected safe defaults.

**Risks**

- Irreversible data loss.

**Operational implications**

- Unacceptable.

### Alternative E — Extract into the system temp directory

**Advantages**

- No destination-volume staging space.
- Simple temp location.

**Disadvantages**

- Usually a different volume, so the final move is a copy.
- Copy failure is harder to roll back.
- Temp cleaners may remove the directory.
- Permissions may differ from the destination.

**Risks**

- Cross-volume partial copies; slower; less reliable.

**Operational implications**

- Not used; staging must be a sibling of the destination.

## Decision

### 1. Preflight

Before extraction:

1. Resolve the archive and destination to absolute paths.
2. Verify the archive exists and is a file (`MOCO-E1003`).
3. Verify the destination:
   - if it exists and is a file, fail (`MOCO-E1004`);
   - if it does not exist, verify that its nearest existing parent is a
     writable directory; the destination itself is created at commit time;
   - if it exists as a directory, it may be non-empty.
4. Compute selected destination-relative paths from the selection plan.
5. For each selected target:
   - **selected file:** if an existing file is present and `--force` is not set,
     record a conflict; if an existing directory is present, record a type
     conflict; if the target is absent, no conflict;
   - **selected empty directory:** if an existing directory is present, merging
     is allowed; if an existing file is present, record a type conflict; if the
     target is absent, no conflict;
   - if an existing destination ancestor is a file where a directory is
     required, record a type conflict;
   - if an existing destination ancestor is a symlink, junction, or reparse
     point, reject the target with `MOCO-E3005` (ADR-004).
6. If file conflicts exist and `--force` is not set, fail with `MOCO-E4001`
   **before creating staging or running the extractor**. The error includes a
   bounded list of conflicting paths.
7. Type conflicts always fail with `MOCO-E4001`, even with `--force`.
8. Destination targets that traverse a symlink, junction, or reparse point always
   fail with `MOCO-E3005`, even with `--force`.
9. `--force` allows overwriting selected files. It does **not** allow:
   - deleting unrelated destination files;
   - replacing a directory with a file or a file with a directory;
   - bypassing path safety, encryption checks, or link rejection.

### 2. Staging

1. Create a unique staging directory as a sibling of the destination:
   `<destination-parent>/.moco-staging-<name>-<random>`.
2. The staging directory must be on the same volume as the destination. If it
   cannot be created there, fail; do not silently fall back to a system temp
   directory.
3. Create the include manifest in a controlled temporary location, ideally the
   destination parent or the staging parent, with a unique name.
4. When `--force` is used and the commit will overwrite files, create a backup
   directory **alongside** staging (not inside the commit source), named
   `<destination-parent>/.moco-backup-<name>-<random>`. Record it in the commit
   plan.
5. Extract selected entries into staging (ADR-005).
6. Create selected empty directories in staging.

### 3. Commit

Let `source` be:

- `staging/<root>` when `--root` is set;
- `staging` when `--root` is omitted.

Commit rules:

1. **Destination does not exist:**
   - verify the destination parent exists and is a writable directory;
   - attempt an atomic rename of `source` to the destination;
   - if the rename is not possible, fail with `MOCO-E4002`; do not fall back to
     a partial copy without a decision.
2. **Destination exists:**
   - merge contents of `source` into the destination;
   - never delete unrelated destination files;
   - create required directories;
   - move selected files one at a time;
   - in no-force mode, use no-clobber moves and re-check existence at move
     time; an unexpected conflict aborts the commit;
   - in force mode, before overwriting an existing file, move the existing file
     to the backup directory alongside staging; then move the new file into
     place.
3. **Type conflicts** (file vs directory) always fail, even with `--force`.
4. Do not follow destination symlinks; the path guard rejects them (ADR-004).
5. After all moves succeed, remove staging, the backup directory, and the
   manifest.

### 4. Rollback and cleanup

| Situation | Action |
|---|---|
| Validation, selection, or conflict preflight fails | No staging created (or remove it if created); destination untouched. |
| Listing or extraction fails | Remove staging, backup, and manifest; destination untouched. |
| Commit fails before any move | Remove staging, backup, and manifest; destination untouched. |
| Commit fails after some moves, no-force mode | Move already-committed new files back to staging where possible; remove staging and manifest if rollback completes; report `MOCO-E4002`. |
| Commit fails after some moves, force mode | Restore overwritten files from the backup directory where possible; remove staging, backup, and manifest if rollback completes; report `MOCO-E4002`. |
| Rollback cannot be completed | **Preserve staging and backups**; report their paths; `MOCO-E4002`. This is the documented exception to "clean staging on failure." |
| Process interrupted | Best-effort cleanup; if the state is uncertain, preserve staging and report it on the next run or in the terminal. |

### 5. Destination semantics

- The destination is a directory, not a file.
- The destination may contain unrelated files; they are never deleted.
- Existing files are overwritten only when they are selected targets and
  `--force` is set.
- Directory metadata (timestamps, permissions) beyond what the archiver wrote is
  not restored.
- The commit is atomic only for the "destination does not exist" case (via
  directory rename). Merging into an existing destination is per-file and
  therefore not fully atomic; this is the main residual risk.

## Consequences

**Positive**

- Existing data is protected by default.
- Extraction failures leave the destination unchanged.
- Conflicts are visible before extraction.
- The destination can be an existing game/mod directory.
- Rollback is possible for both new files and overwritten files.

**Negative**

- Temporary disk usage is roughly the selected content size, plus backups of
  overwritten files in force mode.
- Commit into an existing destination is not fully atomic.
- Backup/rollback logic increases implementation complexity.
- Destination symlinks are rejected.

**Trade-offs**

- Safety and recoverability are preferred over raw speed.
- Staging on the same volume is required to keep moves efficient and
  rollback-friendly.
- `--force` is intentionally narrow: overwrite selected files, not "delete and
  replace everything."

**New responsibilities**

- Implement and test the preflight conflict model.
- Test rollback for new files and overwritten files.
- Ensure staging, backup, and manifest cleanup in all paths.
- Document the non-atomic merge limitation.
- Monitor free disk space; the tool cannot guarantee space for large archives.

**Operational impact**

- Selective extraction uses more temporary space than direct extraction.
- A failed commit may require manual cleanup of a reported staging directory.
- Concurrent writers to the same destination can cause commit-time conflicts;
  the tool reports them rather than overwriting silently.

## Risks

| Risk | Mitigation |
|---|---|
| Disk fills during staging. | Fail with `MOCO-E5001`; remove staging; document space requirement. |
| Commit into an existing destination is partially applied. | Preflight; per-file moves; backups; rollback; preserve staging if rollback fails. |
| Concurrent writer changes the destination after preflight. | Re-check at move time; no-clobber in no-force mode; report `MOCO-E4001`/`MOCO-E4002`. |
| Destination contains a symlink/junction. | Reject target paths whose existing ancestors are links (ADR-004); document the limitation. |
| `--force` is expected to delete extra files. | Document that it only overwrites selected files; never deletes unrelated content. |
| Staging is on a different volume. | Require a sibling staging directory; fail rather than copy cross-volume. |
| Backup area is lost or corrupted. | Keep backups alongside staging until commit succeeds; report staging and backup paths on incomplete rollback. |
| Interrupt leaves staging behind. | Best-effort cleanup; document manual cleanup; use unique staging names. |

## C4 References

- [C3 — Component Diagrams](../c4/03-component-diagrams.md): Staging and Commit Manager, Selection Planner, Path Guard.
- [Dynamic — Conflict preflight](../c4/04-dynamic-diagrams.md): no-overwrite flow.
- [Dynamic — Extraction failure](../c4/04-dynamic-diagrams.md): cleanup flow.
- [C2 — Container Diagram](../c4/02-container-diagram.md): data ownership and staging.

## Related ADRs

- [ADR-003 — Root and exclude selection semantics](ADR-003-selection-semantics.md)
- [ADR-004 — Path safety and traversal protection](ADR-004-path-safety.md)
- [ADR-005 — List-first extraction with include manifests](ADR-005-list-first-extraction.md)
- [ADR-007 — Non-interactive error contract](ADR-007-error-contract.md)
