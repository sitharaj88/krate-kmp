# Changelog

All notable changes to Krate will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-01-02

### Added
- **Core API**: Complete file system interface with read, write, delete, copy, move operations
- **Streaming Support**: `source()` and `sink()` methods using `kotlinx-io` for efficient large file handling
- **9 Storage Locations**: `appData`, `cache`, `documents`, `temp`, `downloads`, `pictures`, `music`, `movies`, `home`
- **Platform Implementations**:
  - Android: `java.nio.file` with external storage support
  - iOS: `NSFileManager` with sandboxed directories
  - Desktop (JVM): `java.nio.file` with user home directories
  - Browser (JS): Origin Private File System (OPFS)
  - Browser (WASM): In-memory storage (Phase 1)
- **Type-Safe Paths**: `KratePath` class with operator overloading (`/`)
- **Error Handling**: `KrateException` with specific error codes
- **Compose Integration**: `rememberKrate()` composable for easy access
- **Sample App**: Demonstrates all features with permission handling

### Platform Notes
- **Android**: Downloads, Pictures, Music, Movies require `READ/WRITE_EXTERNAL_STORAGE` permission on API < 30
- **iOS**: All locations are sandboxed, no permissions required
- **Web**: OPFS provides origin-private storage, no permissions required
