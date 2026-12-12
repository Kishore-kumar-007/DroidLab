# FileLab archive fixtures

The fixtures live under `app/src/androidTest/assets/filelab`. They are test assets. The release app excludes them.

| Local asset | Source and contents |
| --- | --- |
| `rar4.rar` | UU-decoded `test_read_format_rar_windows.rar.uu`. Two 16-byte text files, a 441-byte ordinary Windows shortcut file, a nested directory and an empty directory. The shortcut is compared by bytes only. |
| `rar4-compressed.rar` | UU-decoded `test_read_format_rar_multi_lzss_blocks.rar.uu`. One non-solid method-3 compressed text entry spanning multiple LZSS blocks, yielding 20,131,111 bytes. Its length and final text match the upstream test. |
| `rar5.rar` | UU-decoded `test_read_format_rar5_multiple_files.rar.uu`. Four compressed 4,096-byte integer sequences; each contains 1,024 little-endian 32-bit values. |
| `nested.zip`, `nested.tar`, `nested.tgz` | Project-generated synthetic archives. Each includes the UTF-8 path `nested/hello-தமிழ்.txt` with ASCII contents `DroidLab synthetic fixture` followed by LF, an empty file, and an empty subdirectory. |

The RAR samples come from the pinned libarchive 3.8.11 release, whose source tarball SHA-256 is `a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`. The two legacy text entries match the independent upstream expectation `test text file\r\n`. The RAR5 payloads were checked against the upstream generator: for file number m, the k-th 32-bit integer (k from 1 to 1,024) is max(0, k² − 3k + 1 + m). The shortcut hash was calculated using host bsdtar on the pinned sample. See the [tagged upstream tests](https://github.com/libarchive/libarchive/tree/v3.8.11/libarchive/test) and [fixture notices](LIBARCHIVE-FIXTURES-LICENSE.txt).

Run `python3 scripts/verify-filelab-fixtures.py` from the repository to verify the archive bytes, member names and member hashes on the host. After an actual UI or instrumented extraction, the same script accepts a fixture ID and `--handset-output /sdcard/Documents/DroidLab-Synthetic-…/output`. Add `--only entry/path` after a selective extraction. The verifier reads the synthetic output and checks the complete regular-file and directory sets, including empty directories. The TSV is the instrumentation runner's expected name/hash table. A directory row has an empty final hash field. The JSON also records archive checksums.

## Android verification

Use a debug-signed DroidLab installation, a matching debug test APK and an owner-authorized synthetic folder named `DroidLab-Synthetic-<suffix>`. Open that folder in FileLab once and grant read/write access. Replace the sample folder name below with the actual granted name.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e fixtureFolder DroidLab-Synthetic-EXAMPLE \
  com.nammagamingtamil.droidlab.test/com.nammagamingtamil.droidlab.feature.filelab.ArchiveVerification
```

The runner creates a new child under the matching SAF grant each time. Check the terminal report for all eight PASS results. Outputs remain in the synthetic folder for inspection.

### External Open and Share

Install the matching instrumentation APK alongside the debug app. In FileLab Explorer open the granted synthetic folder under Documents. Select `fixture-abc.txt` containing the three bytes `abc`, tap Open, and choose **DroidLab fixture receiver** in the Android chooser (Just once if prompted). Return to Explorer, tap Share for the same file, and choose the same receiver in the Android share sheet. The receiver must display `PASS android.intent.action.VIEW` and `PASS android.intent.action.SEND` respectively, each followed by the SHA-256 `ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad`. Each result checks that a different application UID could actually read the complete granted file. The receiver accepts only this synthetic fixture from Android's local Documents provider.
