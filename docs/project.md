# Goal

Universal archive extractor

# Functional requirement

* The script should be able to extrat .zip .7z .rar archives.
* archivers are external applications. Their locations are set by cli arguments.
* Target directory is required argument
* Root folder inside the archive is an optional argument
* An optional exclude switch which tells which files and folder should be
  skipped under the root.

# Implementation

The project should be implemented in nushell script.

# Instruction

Ask questions before any implementation decisions. Store the decision as ADR in
the docs folder.