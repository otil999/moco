# ADR-004: Path safety and archive traversal protection

## Status

Proposed

## Date

2026-12-02

## Context

Archives are untrusted input. A malicious or malformed archive can contain
entry names that:

- escape the extraction directory (`../../...`),
- use absolute or drive-letter paths,
- rely on Windows device names or alternate data streams,
- create symbolic links or hard links that point outside the destination,
- create duplicate or case-colliding paths,
- create file/directory conflicts that make extraction ambiguous.

The stakeholder selected safe defaults: reject archive traversal outside the
destination and extract through a staging directory. Safety must therefore be
enforced by moco, not delegated to the archiver.

## Decision Drivers

- Security: never write outside the staging or destination boundary.
- Fail closed: an unsafe archive must not be partially extracted.
- Predictability across Windows, Linux, and macOS.
- Defense in depth: validate before extraction and re-check at commit.
- Clear diagnostics for legitimate archives that trigger a conservative rule.
- No reliance on undocumented archiver sanitization.

## Considered Alternatives

### Alternative A — Validate every entry before extraction (selected)

**Advantages**

- Rejects unsafe input before any extraction process runs.
- Works uniformly for both archivers.
- Produces precise, testable errors.
- Supports defense-in-depth containment checks at commit.

**Disadvantages**

- Some unusual but legitimate archives may be rejected.
- Platform-specific rules add complexity.
- Requires parsing link metadata from both archivers.

**Risks**

- False positives on non-standard archives.
- Parser gaps could misclassify an entry.

**Operational implications**

- The whole invocation fails on the first unsafe entry.
- Users can exclude problematic entries only if the entry passes the guard;
  the guard is intentionally applied to all entries, including excluded ones.

### Alternative B — Trust the archiver to sanitize paths

**Advantages**

- Minimal implementation.
- Relies on the tool vendor.

**Disadvantages**

- Archiver behavior differs and may change between versions.
- Some tools sanitize traversal but still create links or device names.
- No guarantee of containment on all platforms.

**Risks**

- Silent path escape; unacceptable.

**Operational implications**

- Security depends on external tool behavior.

### Alternative C — Extract inside an OS sandbox or container

**Advantages**

- Strong isolation.
- Contains links and path escapes even if validation fails.

**Disadvantages**

- Not portable; requires container runtime or OS-specific sandboxing.
- Heavyweight for a local CLI.
- Does not eliminate the need for path validation.

**Risks**

- Deployment complexity; may not be available on operator machines.

**Operational implications**

- Adds a runtime dependency that the requirement does not mention.

### Alternative D — Extract first, then detect and clean up escapes

**Advantages**

- Simple pipeline order.

**Disadvantages**

- The unsafe write already happened.
- Cleanup cannot reliably undo link or device effects.

**Risks**

- Data loss or security breach before detection.

**Operational implications**

- Unacceptable.

### Alternative E — Allow links with an explicit opt-in

**Advantages**

- Supports legitimate symlink-heavy archives.
- Gives advanced users a path.

**Disadvantages**

- Link targets require additional validation.
- Cross-platform link semantics differ.
- Increases the attack surface.

**Risks**

- A link can escape the destination after extraction.

**Operational implications**

- Deferred to a future decision; not part of v1.

## Decision

### 1. Normalize before validation

For every archive entry:

1. Convert `\` to `/`.
2. Remove leading `./` segments.
3. Remove a trailing `/` (directory marker) for comparison.
4. Remove `.` segments.
5. Keep the path relative; no leading slash.

### 2. Reject unsafe paths

An entry is rejected if, after normalization, it:

- is empty;
- contains NUL or control characters (`0x00`–`0x1F`, `0x7F`);
- is absolute (`/...`) or a UNC path (`//server/...`);
- starts with a drive letter (`C:`, `C:/`);
- contains a `..` segment anywhere (not only when it escapes);
- contains an empty segment (`foo//bar`);
- contains a `.` or `..` segment used as a file name;
- exceeds the platform's supported path length;
- contains a Windows-invalid character (`<`, `>`, `:`, `"`, `|`, `?`, `*`) in
  any segment on Windows;
- contains a colon (alternate data stream or drive syntax) on Windows;
- has a segment with a trailing dot or trailing space on Windows;
- has a Windows reserved device name as its base name (`CON`, `PRN`, `AUX`,
  `NUL`, `COM1`–`COM9`, `LPT1`–`LPT9`), with or without an extension, on
  Windows.

Any violation fails the entire invocation with `MOCO-E3002`. The tool does not
silently skip the entry.

### 3. Reject links

Symbolic-link and hard-link entries are rejected in v1. A link entry is a safety
violation (`MOCO-E3002`) that aborts the invocation; it is not silently skipped.

- The Archive Inspector records link metadata when the adapter can provide it.
- As defense in depth, link entries are never added to the selection manifest,
  even if a parser bug would otherwise allow them.
- The UnRAR adapter passes `-ol-` so links are not created by the tool.
- If link metadata is unavailable for an entry, the adapter must fail closed
  rather than assume it is a regular file.

### 4. Reject collisions and file/directory conflicts

- Reject duplicate normalized entry paths.
- On Windows (case-insensitive destination semantics), reject case-insensitive
  collisions such as `Readme.txt` and `README.TXT`.
- Reject a selected **file** path that is also the parent prefix of another
  selected path (for example, `foo` as a file and `foo/bar`).
- Directory entries may be prefixes of their children; that is expected.

### 5. Enforce containment in depth

1. Build every staging path as `staging + "/" + relativePath`.
2. Resolve/canonicalize the staging root and each target.
3. Verify the target is inside the staging root, using case-insensitive
   comparison on Windows and case-sensitive comparison elsewhere.
4. Before commit, verify each destination target is inside the destination
   root.
5. Reject a destination target whose existing ancestor is a symlink, junction,
   or reparse point, because writing through it could escape the destination.
   This is a conservative v1 rule; supporting destination symlinks requires a
   future decision.
6. Re-check containment at move time. The preflight is not a substitute for the
   commit-time check.

### 6. Timing

- Path validation runs **before** extraction, on all listed entries.
- The selection plan is built only from entries that passed validation.
- Commit re-validates target paths and re-checks conflicts.

## Consequences

**Positive**

- Unsafe archives fail before any destination write.
- Path traversal, links, device names, and collisions are handled uniformly.
- The selection plan contains only safe, normalized entries.
- The rules are testable as pure functions.

**Negative**

- Some legitimate archives with links or unusual names are rejected.
- Destination symlinks are not supported for target paths in v1.
- Platform-specific rules add code and documentation.
- Non-ASCII normalization differences may cause false collisions or misses.

**Trade-offs**

- Security and fail-closed behavior are preferred over permissiveness.
- The tool rejects the whole archive rather than skipping a suspicious entry.
- Link support is deferred to an explicit opt-in decision.

**New responsibilities**

- Maintain a comprehensive path-safety test suite.
- Keep adapter link/encryption metadata parsing correct.
- Document rejected-path reasons and v1 limitations.
- Review destination symlink behavior on each supported platform.

**Operational impact**

- A malicious archive cannot write outside staging.
- Users must remove or re-pack archives that contain links or invalid names.
- Errors identify the offending entry and the rule that rejected it.

## Risks

| Risk | Mitigation |
|---|---|
| A legitimate archive is rejected due to conservative rules. | Document the rules; provide precise errors; allow a future opt-in ADR for links. |
| Adapter metadata does not expose a link entry. | Fail closed when type is ambiguous; fixture tests; verify `-slt` and UnRAR technical output. |
| Windows device-name or ADS rules miss a variant. | Normalize case, check base name before extension, test reserved names and colons. |
| Unicode normalization causes collisions or false misses. | Compare normalized paths; document NFC/NFD risk; add tests for common Unicode names. |
| TOCTOU between validation and commit. | Re-check at move time; use no-clobber moves; reject changed destination ancestors. |
| Destination symlinks are common in user environments. | Fail with a clear message; document the v1 limitation; revisit with a separate ADR. |
| Long paths exceed OS limits. | Detect and fail with `MOCO-E3006`; do not truncate or silently skip. |

## C4 References

- [C3 — Component Diagrams](../c4/03-component-diagrams.md): Path Guard, Archive Inspector, Staging and Commit Manager.
- [Dynamic — Unsafe entry rejected](../c4/04-dynamic-diagrams.md): fail-closed flow.
- [C1 — System Context](../c4/01-system-context.md): untrusted archive boundary.

## Related ADRs

- [ADR-003 — Root and exclude selection semantics](ADR-003-selection-semantics.md)
- [ADR-005 — List-first extraction with include manifests](ADR-005-list-first-extraction.md)
- [ADR-006 — Staging, commit, and conflict policy](ADR-006-staging-and-commit.md)
