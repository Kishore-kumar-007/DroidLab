# FileLab 0.4.0-alpha

Open **FileLab** from the DroidLab dashboard. Its four tools work with Android's document providers and package APIs. DroidLab does not request Internet or broad storage access. Providers shown by the system picker can include cloud-backed documents and may require their own connectivity.

## Explorer

Authorize a folder using Android's system picker. DroidLab uses the Android-managed URI grant and keeps it across restarts when the provider supports persistence. Open **Authorized locations** to change folders or forget a saved grant. Temporary grants may need to be renewed. Android and the selected provider decide which locations and actions are available, including restrictions on Android/data, Android/obb and private app directories.

The explorer lists immediate children and supports breadcrumbs, search and name, size or date sorting. Tap a file for metadata, open, share or rename. Select multiple items to copy, move, share files, create a ZIP or delete with confirmation. Copy keeps duplicates by adding a suffix. Move and rename reject collisions. Move requires support from the same storage provider and uses its native move operation. When move is unavailable, copy first and verify the result before deleting the original. Multi-item operations can leave already completed items in place after cancellation or a provider failure. Copying or sharing a virtual document that requires provider-specific conversion is unsupported.

## Archives

FileLab supports standard unencrypted ZIP files with stored and deflated entries. In Archives, select files to create a ZIP or open an existing archive. The Explorer also supports creating an archive from folders. Extract all entries or select individual files and choose a destination folder. Extraction creates a fresh subfolder with a unique name and does not replace existing files.

FileLab reads the archive into a bounded temporary app cache file for random access and streams each extracted entry. It rejects absolute paths, traversal, backslashes, drive prefixes, ambiguous paths, duplicate or conflicting entries, malformed data and mismatched checksums. ZIP entries are created only as ordinary documents and folders through Android's provider, so symlink targets are never followed and symlink payloads can only become regular file contents. The limits are 5,000 ZIP entries, 10,000 distinct output files and folders, 32 path segments, 512 MiB compressed input and 1 GiB expanded data. ZIP creation uses the same ZIP entry and size limits. Providers vary in their ability to remove partial outputs after a failure. FileLab reports cleanup failures. Password-protected ZIP, RAR and 7z are unsupported.

## APK Lens

The browser queries only visible launcher apps and DroidLab itself. Search by label or package name and sort by either. The Android picker can open a standalone external APK up to 512 MiB. Android parses metadata for the file it was given. A standalone file cannot describe the installed state, grants or all companion split APKs.

APK Lens shows package and version details, SDK levels, file sizes, SHA-256, signing fingerprints and available certificates, requested permissions and available grant state, which native libraries are packaged by ABI, and components reported by PackageManager. FileLab distinguishes unavailable file or certificate metadata from successfully reading an empty list. Android may restrict or omit package and component information. The permission list and signing information do not constitute a security verdict.

Export writes to a folder selected in Android's system picker. Single APK apps produce one APK file. Full split exports are ZIP files containing `base.apk` and each accessible installed split under a distinct entry. If a listed split cannot be read, the full export fails. An explicit base-only export of a split package uses a `-base-only.apk` filename. Export multiple apps from the browser and share completed exports. APK exports exclude all private app data, and FileLab provides no installer.

## Integrity

Choose a file to calculate and copy its SHA-256. Enter a trusted 64-character hexadecimal SHA-256 to verify the first file, or choose a second file to compare their contents by hash. Hash equality can establish a content match or integrity against a trusted reference. It does not establish whether a file is safe.

## Implementation and verification

FileLab uses the existing app module, Compose and lifecycle ViewModel. The document, ZIP, APK and hash code runs on the I/O dispatcher. FileLab stores no file contents or history in app data, apart from temporary inspection copies, and Android owns persisted folder grants. The app uses the existing launcher query and disabled backup configuration. No dependencies were added. See [progress](PROGRESS.md) for build and handset checks.
