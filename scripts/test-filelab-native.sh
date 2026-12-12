#!/usr/bin/env bash
# Linux/JDK 17 host check of the same JNI, Kotlin adapters, pinned source and policy as Android.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17}"
native=.local/filelab-native
cmake -G Ninja -S app/src/main/cpp -B "$native/host" -DCMAKE_BUILD_TYPE=Release
cmake --build "$native/host" --target filelabarchive --parallel 4
python3 scripts/native-tests/fixtures.py "$native/host/vendor/libarchive-3.8.11" "$native/fixtures"
modules="${GRADLE_USER_HOME:-$PWD/.local/gradle}/caches/modules-2/files-2.1"
if [ ! -d "$modules/org.jetbrains.kotlin" ] && [ -n "${GRADLE_RO_DEP_CACHE:-}" ]; then
    modules="$GRADLE_RO_DEP_CACHE/modules-2/files-2.1"
fi
version=1.9.24
deps=("$modules"/org.jetbrains.kotlin/{kotlin-compiler-embeddable,kotlin-daemon-embeddable,kotlin-script-runtime,kotlin-stdlib}/"$version"/*/*.jar
      "$modules"/org.jetbrains.intellij.deps/trove4j/*/*/*.jar "$modules"/org.jetbrains/annotations/13.0/*/*.jar)
stdlib=("$modules"/org.jetbrains.kotlin/kotlin-stdlib/"$version"/*/*.jar)
classpath=$(IFS=:; echo "${deps[*]}")
source=app/src/main/java/com/nammagamingtamil/droidlab/feature/filelab
"$JAVA_HOME/bin/java" -cp "$classpath" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -classpath "${stdlib[0]}" -d "$native/smoke.jar" "$source"/{FileStreams,ZipTools,NativeArchive,ArchiveBackend}.kt \
    scripts/native-tests/NativeSmoke.kt
"$JAVA_HOME/bin/java" -Djava.library.path="$native/host" -cp "$native/smoke.jar:${stdlib[0]}" \
    com.nammagamingtamil.droidlab.feature.filelab.NativeSmokeKt "$native/fixtures"
