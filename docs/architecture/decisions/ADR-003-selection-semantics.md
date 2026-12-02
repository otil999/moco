# ADR-003: Root and exclude selection semantics

## Status

Proposed

## Date

2026-12-02

## Context

`docs/project.md` defines an optional archive-internal root folder and an
optional exclude switch that skips files and folders under that root. The
stakeholder selected:

- Root behavior: strip the root and move its contents to the destination.
- Exclude syntax: a comma-separated glob list.

The semantics must be deterministic, documented, and applied **before**
extraction so that excluded content is not written to the destination. The
legacy Kotlin implementation extracted into a temporary directory and moved the
package-root contents into the destination; that behavior is the reference for
root stripping.

## Decision Drivers

- Meet the requirement that excluded files and folders are skipped.
- Preserve the legacy expectation that the root directory itself is not
  recreated at the destination.
- Keep the exclude syntax familiar to shell users.
- Make selection testable as a pure function.
- Avoid archiver-specific filter semantics leaking into the public contract.
- Fail clearly when a root or selection is invalid.

## Considered Alternatives

### Alternative A — Strip root; comma-separated glob excludes relative to root (selected)

**Advantages**

- Matches the confirmed stakeholder choices and legacy root behavior.
- Expressive enough for common exclusions (`*.tmp`, `docs/**`, `build`).
- Applies uniformly to both archivers.
- Pure selection logic is easy to unit test.

**Disadvantages**

- Defines a glob subset rather than full regex or full shell expansion.
- Users must understand relative-path matching and `**`.
- Case sensitivity differs by platform.

**Risks**

- Users may expect `*.tmp` to match recursively; documentation must clarify
  that `**/*.tmp` is required for nested matches.
- Glob-to-matcher implementation bugs could include or exclude too much.

**Operational implications**

- Selection is computed from the archive listing before extraction.
- The include manifest contains only selected entries.
- Empty selections fail instead of silently producing nothing.

### Alternative B — Preserve the root directory at the destination

**Advantages**

- Simple mapping from archive path to destination path.
- No special commit source.

**Disadvantages**

- Contradicts the confirmed root semantics and legacy behavior.
- Users must move files again after extraction.

**Risks**

- Unexpected directory nesting in game/mod deployments.

**Operational implications**

- Destination layout differs from the requirement.

### Alternative C — Literal path prefixes only

**Advantages**

- Very predictable.
- Trivial implementation.

**Disadvantages**

- Cannot express `*.tmp` or `**`.
- Poor usability for real archives.

**Risks**

- Users would need to enumerate every excluded file.

**Operational implications**

- More verbose exclude lists.

### Alternative D — Regular expressions

**Advantages**

- Maximum expressive power.
- Precise matching.

**Disadvantages**

- Not user-friendly for simple exclusions.
- Platform regex differences and escaping complexity.
- Higher risk of catastrophic backtracking.

**Risks**

- Misconfiguration; security and performance issues.

**Operational implications**

- Users must escape paths and separators.

### Alternative E — Archiver-native exclude switches

**Advantages**

- Avoids building a selection manifest.
- Extraction and filtering in one tool call.

**Disadvantages**

- 7-Zip and UnRAR use different exclude syntax and path handling.
- Root-relative behavior differs.
- Harder to validate paths before extraction.
- Tool versions may change semantics.

**Risks**

- Inconsistent behavior between `.zip`/`.7z` and `.rar`.
- An archiver-native filter may not protect against traversal.

**Operational implications**

- Two filter translations to maintain and test.

### Alternative F — Extract everything, then filter on commit

**Advantages**

- Simplest extraction commands.
- No include manifest.

**Disadvantages**

- Writes excluded content to staging (I/O, disk, and exposure).
- Slower for selective extractions.
- Does not honor "skip" as an extraction-time property.

**Risks**

- Disk exhaustion from excluded content.
- Malicious excluded content still processed by the archiver.

**Operational implications**

- More temporary disk usage.

## Decision

### Root selection

1. `--root <path>` is optional.
2. Normalize the root by:
   - accepting `/` and `\` as separators and converting to `/`;
   - removing leading `./`;
   - removing leading and trailing `/`;
   - rejecting absolute paths, drive-letter paths, UNC paths, empty segments,
     NUL/control characters, and any `..` segment.
3. The root must identify a directory in the archive (a directory entry or a
   prefix that has descendants). A root that points to a file, or that selects
   no entries, fails with `MOCO-E3003`.
4. Selection includes only entries whose normalized path is the root itself or
   starts with `root/`.
5. The **relative entry path** is the entry path with the `root/` prefix
   removed. The root directory itself is not extracted as a destination level.
6. At commit, the contents of `staging/<root>` are moved to the destination.
   The destination does not receive the root directory.
7. When `--root` is omitted, the archive root is the selection root and the
   relative entry path is the full archive path.

### Exclude selection

1. `--exclude` is a comma-separated list of glob patterns.
2. Each item is trimmed of leading/trailing whitespace. Empty items are
   ignored. An empty overall value means "no excludes".
3. Patterns are matched against **relative entry paths** (after root
   stripping), using `/` as the separator.
4. Patterns are always relative. A pattern that starts with `/`, starts with a
   drive letter, or contains a `..` segment is invalid and fails with
   `MOCO-E1005`.
5. Patterns may use `/` or `\`; both are normalized to `/`. A backslash is a
   separator, not an escape character.
6. Supported glob syntax:
   - `*` matches zero or more characters within one path segment.
   - `**` matches zero or more path segments, including none.
   - `?` matches exactly one character within one path segment.
   - `[abc]`, `[a-z]`, and `[!abc]` match a character class.
   - `{a,b}` matches one of the alternatives.
7. Matching is applied to the relative path and to each ancestor directory. If
   a pattern matches an entry or any of its ancestors, the entry is excluded.
   This makes `--exclude build` exclude the `build` directory and all of its
   descendants.
8. A pattern that matches a directory excludes that directory and its entire
   subtree.
9. `*.tmp` matches only top-level `.tmp` entries under the root.
   `**/*.tmp` matches `.tmp` entries at any depth.
10. Negation (`!pattern`) and escape sequences are **not** supported in v1.
    Patterns are treated literally except for the glob syntax above.
11. Matching is case-insensitive on Windows and case-sensitive elsewhere,
    following the destination platform's default path semantics. This rule must
    be documented in `--help` and the README.
12. Excludes never match outside the selected root.
13. If the selection has no files and no selected empty directories, the command
    fails with `MOCO-E3004` ("nothing to extract"). It does not silently succeed.

### Selection pipeline order

1. List all archive entries.
2. Normalize and validate every entry path (ADR-004).
3. Apply the root filter.
4. Apply excludes to the relative paths and ancestors.
5. Reject duplicate/colliding selected paths (ADR-004).
6. Build the selection plan and include manifest.
7. Preflight destination conflicts (ADR-006).
8. Extract only the selected entries (ADR-005).

### Examples

Given an archive:

```text
Mod/
  Data/
    Textures/
      a.dds
      a.tmp
    Meshes/
      b.nif
  readme.txt
  build/
    cache.bin
```

`moco extract mod.7z ./out --root Mod --exclude "**/*.tmp,build"` selects:

```text
a.dds
b.nif
readme.txt
```

and writes them to `./out/a.dds`, `./out/b.nif`, `./out/readme.txt`. The `Mod`
directory itself is not created.

## Consequences

**Positive**

- Root stripping matches the confirmed requirement and legacy behavior.
- Excludes are applied before extraction, honoring "skip".
- Selection is deterministic and unit-testable.
- One selection semantic applies to both archivers.

**Negative**

- The glob subset is smaller than a full regex or shell glob implementation.
- Users must use `**` for recursive matches.
- Case sensitivity differs between platforms.
- Empty selections fail rather than producing an empty destination.

**Trade-offs**

- Predictability and cross-archiver consistency are preferred over maximum
  expressive power.
- The tool documents a subset and rejects unsupported syntax rather than
  guessing.
- Selection complexity is concentrated in pure components.

**New responsibilities**

- Document the glob subset and examples in `--help` and the README.
- Test case sensitivity, `**`, ancestor matching, and root stripping.
- Keep the matcher and the archiver adapters consistent about separators.

**Operational impact**

- Users can predict destination layout.
- Excluded content is not written to staging.
- Misconfigured excludes or roots fail early with actionable error codes.

## Risks

| Risk | Mitigation |
|---|---|
| Users expect `*.tmp` to be recursive. | Document `**/*.tmp`; include examples in help. |
| Glob implementation diverges from documented semantics. | Table-driven unit tests for every supported token and edge case. |
| Case sensitivity surprises users on Windows vs Linux. | State the platform rule; test both cases. |
| Ancestor matching excludes more than intended. | Document it; provide examples; require explicit patterns. |
| A root path matches a file or an empty prefix. | Validate the root as a directory; fail with `MOCO-E3003`. |
| Empty selection is mistaken for success. | Fail with `MOCO-E3004`. |
| Brace expansion is not implemented consistently. | Either implement and test `{a,b}` or remove it from the documented subset before acceptance. |

## C4 References

- [C3 — Component Diagrams](../c4/03-component-diagrams.md): Archive Inspector, Path Guard, Glob Matcher, Selection Planner.
- [Dynamic — Successful extraction](../c4/04-dynamic-diagrams.md): selection and manifest steps.
- [C1 — System Context](../c4/01-system-context.md): root/exclude inputs at the system boundary.

## Related ADRs

- [ADR-004 — Path safety and traversal protection](ADR-004-path-safety.md)
- [ADR-005 — List-first extraction with include manifests](ADR-005-list-first-extraction.md)
- [ADR-006 — Staging, commit, and conflict policy](ADR-006-staging-and-commit.md)
