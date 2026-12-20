# FileLab 2.0 development candidate

Open **FileLab** from the DroidLab dashboard. Its tools work locally with Android's document providers and package APIs and perform no network requests (`INTERNET` in the app manifest is restricted to ArchLink local LAN pairing and SystemLab owner-initiated diagnostics). Providers shown by the system picker can include cloud-backed documents handled by Android itself.

## FileLab 2.0 · visual reset · 0.8.6-alpha (20)

The shared DroidLab toolbar is omitted only for FileLab. One hierarchy replaces the tabs. Open the sole available saved root directly or choose a location. Tap Locations on the path to change roots or visit favorites and recent folders. The overflow menu also opens installed apps, external document pickers, verification and settings.

Tap a filename to open it, a folder to enter, an archive to browse or an APK to inspect. Tap the icon to select, then tap rows to extend selection. Long-press a row or tap its overflow for actions and properties. Copy or cut keeps the source in memory while navigating. Paste appears at the destination. The plus button creates files, folders or ZIP archives. The sort icon controls order, grouping, hidden files, density, thumbnails and ZIP compression. Larger archive limits require explicit confirmation in FileLab settings.

Archive folders use the same rows and breadcrumb controls. Select files by icon, navigate between folders and choose Extract. The archive menu offers integrity testing, properties and quick extraction where the parent folder is writable. Picker-only archives need a separate destination grant.

Installed apps can be searched by name or package. Select the icon or long-press for batch export. App details are separate from the overview. Choose APK files and splits, Native libraries or Checksums, then one file for its details. Installed package hashes are computed on request, with a fresh package/version and file check. External APK inspection uses the existing temporary copy and reads its hash before cleanup. No hash is shown on the overview. Exports omit private application data.

### Design references

Reviewed public galleries for [ZArchiver](https://play.google.com/store/apps/details?id=ru.zdevs.zarchiver), [Fossify File Manager](https://play.google.com/store/apps/details?id=org.fossify.filemanager) and [Material Files](https://play.google.com/store/apps/details?id=me.zhanghai.android.files). The compact directory, contextual actions, grid and location pattern are independently implemented with original Compose glyphs and existing project components. No third-party code, artwork, permissions or dependencies added.

## Explorer

Authorize a folder using Android's system picker. DroidLab uses the Android-managed URI grant and keeps it across restarts when the provider supports persistence. Open **Locations** to change folders or forget a saved grant. Temporary grants may need to be renewed. Android and the selected provider decide which locations and actions are available, including restrictions on Android/data, Android/obb and private app directories.

Tap a folder to enter, an archive to browse, an APK to inspect or another file to open in a viewer. The trailing action button shows properties, a short text excerpt where available, SHA-256, Open with, Share and applicable file actions. Share uses Android's chooser, including ArchLink when eligible. Long-press to open the action sheet or tap the leading icon to select. Open the selection toolbar overflow for batch actions. Back clears selection, closes search or ascends a directory.

Use **View and sort** to switch compact, comfortable and grid views, change name, extension, date or size ordering, show hidden names, group folders, select preview quality and choose ZIP compression. Search filters the current directory. Use the folder menu to bookmark a location, select visible entries or refresh. The plus button also creates empty files. The locations page offers saved bookmarks and up to eight session recents. Unavailable folders need a valid provider grant.

Copy or cut, navigate, then paste. Copies keep both versions with a suffix. Rename and move stop on collisions. Same-provider moves use the provider operation. Across providers only ordinary deletable files are eligible. DroidLab streams a copy, checks its reported length where known, verifies destination and source SHA-256 against the copied bytes and rechecks directory membership before requesting deletion. Documents providers cannot guarantee atomic moves across stores. Avoid editing the source during a move. A failure may leave both copies or earlier completed items. Refresh both folders before retrying. Cross-provider folders and virtual conversions are unsupported.

### Previews

Two worker slots serve visible items with a 4 MiB memory cache keyed by URI, size, modification time and target resolution. Missing size or timestamp prevents reuse. Providers can supply their own previews. Local fallbacks include sampled images, scaled video frames, embedded audio artwork, first-page PDFs and APK icons. Fallback limits include 32 MiB for images and APKs and 16 MiB for PDFs. Unsupported, malformed or unavailable items use icons. Use **Off** under Previews to skip thumbnail requests. Refresh clears cached previews. No directory crawl or archive expansion runs for thumbnails.

## Archives

Tap an archive in Explorer to browse without picking the file again. Open a folder to see its immediate children. Icon selection persists across folders. **Extract selected** preserves their paths. **Test archive** reads every file and checks the format’s available integrity information. TAR has no payload checksum. Use a trusted SHA-256 to verify specific extracted bytes.

From the Explorer file details, **Extract here** writes into the current folder and gives colliding top-level items new names. **Extract to named folder** creates a fresh subfolder in the current folder. **Extract to selected destination** creates a fresh archive-named subfolder at the chosen location. Existing names receive a numeric suffix. Choose a previously authorized writable location or open the Android folder picker for another destination. Choose **Create ZIP from files** in the browser menu for individual documents, or select folders and files in Explorer to create a ZIP.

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

FileLab uses the existing app module, Compose and lifecycle ViewModel. The document, archive, APK and hash code runs on the I/O dispatcher. DataStore persists view options and explicitly bookmarked document URI paths. Recent paths, selection and clipboard are session state. Temporary preview and inspection files use private cache storage. Android owns persisted folder grants. The app uses the existing launcher query and disabled backup configuration. RAR and TAR decoding use pinned libarchive 3.8.11 through a read-only JNI adapter and the platform zlib. ZIP retains Android’s Java ZIP APIs. See the [third-party inventory](THIRD_PARTY.md) for selection and licensing and the [progress log](PROGRESS.md) for build and handset checks.
