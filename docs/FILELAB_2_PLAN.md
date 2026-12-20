# FileLab 2 implementation plan

Baseline c63658b. ExplorerScreen mixes provider commands, scrolling headers, inline properties and synchronous filtering. FileLabModel already serializes cancellable tasks. Keep Documents, the archive index, native budgets, APK Lens and existing export limits. Avoid a second storage engine.

## Reference and navigation
- [ZArchiver public instructions](https://play.google.com/store/apps/details?id=ru.zdevs.zarchiver) describe icon selection and archive actions. Use a dedicated selection target, tap through into folders or archives and put secondary operations behind a menu.
- [Amaze v3.11.5](https://github.com/TeamAmaze/AmazeFileManager/blob/v3.11.5/app/src/main/java/com/amaze/filemanager/ui/fragments/MainFragment.java) (3d85585, GPL v3 or later) initializes sort modes by path and offers history and bookmarks. Use global presentation preferences and bounded session history instead.
- [Fossify 1.6.5](https://github.com/FossifyOrg/File-Manager/blob/1.6.5/app/src/main/kotlin/org/fossify/filemanager/activities/MainActivity.kt) (8425ad3, GPL v3 project) provides a file-first activity reference. Retain DroidLab tabs and scoped grants. No upstream code, proprietary assets or layouts imported.

Explorer opens on authorized roots with shortcuts, then pinned breadcrumbs above a compact list or responsive grid. Back dismisses transient UI, clears selection/search and ascends before leaving. Archives, APK Lens and Integrity retain dedicated tabs.

## Boundaries
[All-files access](https://developer.android.com/training/data-storage/manage-all-files) could simplify direct shared-storage traversal but expands exposure, requires special access and distribution review, cannot unlock other apps’ private directories and does not expand SAF. Stay with tree grants for local, removable and provider storage. Treat provider IDs as opaque. Revalidate shortcuts and newly created children. Never overwrite. Use verified streamed copies before deleting across providers. Fail closed for cross-provider directories. Keep clipboard in memory.

Use lazy, concurrency-limited, cancellable previews with a bounded memory cache keyed by URI, modification, size and quality. Avoid persistent media copies. Fall back to type glyphs. Never walk directories for thumbnails.

| Format | Read, test and extract | Create |
|---|---|---|
| ZIP | platform, stored or deflated | deflate |
| RAR4/5 | pinned libarchive subset | no |
| TAR, TAR.GZ | pinned libarchive subset | no |
| 7z, encrypted or multi-volume | unavailable in verified reader | no |

Keep traversal, duplicate, link, depth, compressed and expanded limits, cleanup and JNI bounds. No speculative format registration.

## Sequential acceptance
1. Reproduce both variants, 171 tests each, 21 native checks and six fixtures.
2. Test ordering, filtering, cancellation and copy verification first. Integrate navigation, view controls, selection and paste. Validate synthetic large directories.
3. Integrate previews, archive shortcuts, compression and APK actions. Check failure paths and permission changes.
4. Repeat offline verification, compare manifests and signing, then advance the version and reverify. Require owner-approved in-place tests with synthetic grants, hashes, rotation, four themes and memory/CPU measurements before acceptance.
