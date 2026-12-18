# FileLab 0.4.1-alpha

Open **FileLab** from the DroidLab dashboard. Its four tools work locally with Android's document providers and package APIs and perform no network requests (`INTERNET` in the app manifest is restricted to ArchLink local LAN pairing and SystemLab owner-initiated diagnostics). Providers shown by the system picker can include cloud-backed documents handled by Android itself.

## Explorer

Authorize a folder using Android's system picker. DroidLab uses the Android-managed URI grant and keeps it across restarts when the provider supports persistence. Open **Authorized locations** to change folders or forget a saved grant. Temporary grants may need to be renewed. Android and the selected provider decide which locations and actions are available, including restrictions on Android/data, Android/obb and private app directories.

The explorer lists immediate children and supports breadcrumbs, search and name, size or date sorting. Tap a file for metadata, open, share or rename. Select multiple items to copy, move, share files, create a ZIP or delete with confirmation. Copy keeps duplicates by adding a suffix. Move and rename reject collisions. Move requires support from the same storage provider and uses its native move operation. When move is unavailable, copy first and verify the result before deleting the original. Multi-item operations can leave already completed items in place after cancellation or a provider failure. Copying or sharing a virtual document that requires provider-specific conversion is unsupported.

## Archives

Tap an archive in Explorer and choose **View archive** to browse without picking the file again. Open a folder to see its immediate children. **Select files** keeps individual file selections across folders. **Extract selected** preserves their paths. **Test archive** reads every file and checks the format’s available integrity information. TAR has no payload checksum. Use a trusted SHA-256 to verify specific extracted bytes.

From the Explorer file details, **Extract here** writes into the current folder and gives colliding top-level items new names. **Extract to named folder** creates a fresh subfolder in the current folder. **Extract to selected destination** creates a fresh archive-named subfolder at the chosen location. Existing names receive a numeric suffix. Choose a previously authorized writable location or open the Android folder picker for another destination. In Archives, choose **Create ZIP** for individual documents, or select folders and files in Explorer to create a ZIP.

**Preview** streams a single eligible entry up to 32 MiB into the app cache and grants the receiving app temporary read access through a content URI. The eligible types are plain text, PDF, PNG, JPEG, WebP, GIF, BMP, audio and video, as recognized by Android. Preview depends on an installed viewer. Each successful preview uses a new URI, and preparing another preview removes the previous cached file.

### Archive compatibility

| Format or variant | FileLab operations | Verification |
| --- | --- | --- |
| ZIP, stored or deflated, unencrypted | Create, browse, extract all or selected files, test bytes and CRC | v0.4.0 handset creation and extraction matched source bytes. v0.4.1 handset instrumentation verified listing, reading, full and selected extraction against expected names and SHA-256. |
| RAR4, single volume, non-solid, unencrypted | Browse, extract all or selected files, test by reading | Handset instrumentation listed, read and extracted three files with nested and empty directories, plus a separate 20,131,111-byte compressed multi-block entry. Full and selected outputs matched the reference hashes. Explorer also passed the nested folder selection and complete extraction on the smaller fixture. |
| RAR5, single volume, non-solid, unencrypted | Browse, extract all or selected files, test by reading | Handset instrumentation listed and read four compressed 4 KiB files. Full and selected output matched the reference hashes in both instrumentation and Explorer UI tests. |
| TAR (ustar), TAR.GZ / TGZ | Browse, extract all or selected files, test readability | Handset instrumentation verified full and selected output against reference hashes for both formats, including Unicode paths, an empty file and an empty directory in the full output. |
| Password-protected, solid or multi-volume RAR, encrypted or multi-disk ZIP, 7z | Unsupported in this build | FileLab has no password prompt or RAR writer. Additional upstream codecs are outside the exposed format set. |

Six reference archives were independently checked with host bsdtar. The handset instrumentation used DroidLab’s storage provider and archive readers. It also verified collision preservation, the preview URI’s bytes, cancellation cleanup, and rejection of a corrupt ZIP and an unsafe ZIP path. [Fixture provenance and expected hashes](testing/FILELAB-FIXTURES.md) and [development and handset verification](PROGRESS.md) describe the test environments.

### Safety and limits

FileLab detects the format from its bytes. It streams a bounded copy of the selected document to private cache for reading. Before creating output, it checks the entire directory for unsafe absolute or relative paths, drive prefixes, ambiguous names, duplicates, conflicting types and excessive size. Only regular documents and directories can be created. Detected symbolic links, hard links and special entry types are rejected. ZIP extraction checks declared sizes and CRC. Native extraction checks streamed size and propagates reader errors. RAR5 archives must reach a complete end record at a declared block boundary. Provider writes always use children of the selected destination.

The standard read budget allows 512 MiB of compressed input and 1 GiB of declared expanded contents, including unselected files. **Allow larger archives** requires confirmation and raises those caps to 2 GiB and 4 GiB for the current visit to FileLab. Input is also capped by available app cache space after reserving 128 MiB. The native reader has a separate 192 MiB cumulative decoder allocation budget per pass, and TAR input has a 32 MiB metadata allowance beyond the expanded limit. Every read mode limits archives to 5,000 entries, 10,000 distinct output paths and 32 path segments. ZIP central directories are limited to 8 MiB. ZIP creation retains its standard input/output limits.

Document providers can be remote or report insufficient space only during a write. Choose a destination with sufficient space for the selected files. Cancellation or failure triggers cleanup of newly created extraction documents in reverse order. Providers can reject removal, and another app could add contents to a new folder before cleanup. FileLab leaves that folder in place and reports incomplete cleanup.

## APK Lens

Tap an APK in Explorer and choose **Inspect APK**, or use the APK Lens picker. The browser queries only visible launcher apps and DroidLab itself. Search by label or package name and sort by either. The Android picker can open a standalone external APK up to 512 MiB. Android parses metadata for the file it was given. A standalone file cannot describe the installed state, grants or all companion split APKs.

APK Lens shows package and version details, SDK levels, file sizes, SHA-256, signing fingerprints and available certificates, requested permissions and available grant state, which native libraries are packaged by ABI, and components reported by PackageManager. FileLab distinguishes unavailable file or certificate metadata from successfully reading an empty list. Android may restrict or omit package and component information. The permission list and signing information do not constitute a security verdict.

Export writes to a folder selected in Android's system picker. Single APK apps produce one APK file. Full split exports are ZIP files containing `base.apk` and each accessible installed split under a distinct entry. If a listed split cannot be read, the full export fails. An explicit base-only export of a split package uses a `-base-only.apk` filename. Export multiple apps from the browser and share completed exports. APK exports exclude all private app data, and FileLab provides no installer.

## Integrity

Choose a file to calculate and copy its SHA-256. Enter a trusted 64-character hexadecimal SHA-256 to verify the first file, or choose a second file to compare their contents by hash. Hash equality can establish a content match or integrity against a trusted reference. It does not establish whether a file is safe.

## Implementation and verification

FileLab uses the existing app module, Compose and lifecycle ViewModel. The document, archive, APK and hash code runs on the I/O dispatcher. FileLab stores no file contents or history in app data, apart from temporary inspection copies, and Android owns persisted folder grants. The app uses the existing launcher query and disabled backup configuration. RAR and TAR decoding use pinned libarchive 3.8.11 through a read-only JNI adapter and the platform zlib. ZIP retains Android’s Java ZIP APIs. See the [third-party inventory](THIRD_PARTY.md) for selection and licensing and the [progress log](PROGRESS.md) for build and handset checks.
