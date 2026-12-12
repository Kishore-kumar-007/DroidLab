#!/bin/sh
# Seed an isolated DroidLab Git worktree's gitignored .local caches from a source checkout
# without modifying the source checkout. Safe to re-run; never overwrites existing files.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname "$0")" && pwd -P)
TARGET_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd -P)

if [ $# -gt 1 ]; then
    echo "Usage: sh scripts/bootstrap-worktree.sh [SOURCE_CHECKOUT]" >&2
    exit 1
fi

if [ $# -eq 1 ]; then
    RAW_SOURCE=$1
else
    COMMON_DIR=$(git -C "$TARGET_ROOT" rev-parse --path-format=absolute --git-common-dir 2>/dev/null || true)
    if [ -n "$COMMON_DIR" ] && [ "$(basename "$COMMON_DIR")" = ".git" ]; then
        RAW_SOURCE=$(dirname "$COMMON_DIR")
    else
        echo "Usage: sh scripts/bootstrap-worktree.sh <SOURCE_CHECKOUT>" >&2
        exit 1
    fi
fi

if [ ! -d "$RAW_SOURCE" ]; then
    echo "Source checkout directory not found: $RAW_SOURCE" >&2
    exit 1
fi

SOURCE_ROOT=$(CDPATH= cd -- "$RAW_SOURCE" && pwd -P)

if [ ! -d "$SOURCE_ROOT/.local" ]; then
    echo "Source .local directory not found at: $SOURCE_ROOT/.local" >&2
    exit 1
fi

if [ "$TARGET_ROOT" = "$SOURCE_ROOT" ]; then
    echo "Target and source checkout are the same directory: $TARGET_ROOT" >&2
    exit 1
fi

mkdir -p "$TARGET_ROOT/.local/filelab-native" "$TARGET_ROOT/.local/gradle"
mkdir -p -m 700 "$TARGET_ROOT/.local/android"
chmod 700 "$TARGET_ROOT/.local/android"

LIBARCHIVE_SRC="$SOURCE_ROOT/.local/filelab-native/libarchive-3.8.11.tar.xz"
LIBARCHIVE_DST="$TARGET_ROOT/.local/filelab-native/libarchive-3.8.11.tar.xz"
if [ ! -e "$LIBARCHIVE_DST" ]; then
    if [ ! -f "$LIBARCHIVE_SRC" ]; then
        echo "Missing cached libarchive tarball at: $LIBARCHIVE_SRC" >&2
        exit 1
    fi
    tmp_archive=$(mktemp "$TARGET_ROOT/.local/filelab-native/libarchive.XXXXXXXX")
    trap 'rm -f "${tmp_archive:-}" "${tmp_keystore:-}"' EXIT
    cp -- "$LIBARCHIVE_SRC" "$tmp_archive"
    mv -n -- "$tmp_archive" "$LIBARCHIVE_DST"
fi
sh "$TARGET_ROOT/scripts/prepare-filelab-native.sh"

WRAPPER_SRC="$SOURCE_ROOT/.local/gradle/wrapper"
WRAPPER_DST="$TARGET_ROOT/.local/gradle/wrapper"
if [ ! -e "$WRAPPER_DST" ] && [ -d "$WRAPPER_SRC" ]; then
    tmp_wrapper=$(mktemp -d "$TARGET_ROOT/.local/gradle/wrapper.XXXXXXXX")
    trap 'rm -rf "${tmp_wrapper:-}"; rm -f "${tmp_archive:-}" "${tmp_keystore:-}"' EXIT
    cp -a -- "$WRAPPER_SRC/." "$tmp_wrapper/"
    mv -n -- "$tmp_wrapper" "$WRAPPER_DST"
fi

KEYSTORE_SRC="$SOURCE_ROOT/.local/android/debug.keystore"
KEYSTORE_DST="$TARGET_ROOT/.local/android/debug.keystore"
if [ ! -e "$KEYSTORE_DST" ]; then
    if [ ! -f "$KEYSTORE_SRC" ]; then
        echo "Warning: missing source debug.keystore at $KEYSTORE_SRC; AGP would generate an incompatible key." >&2
        exit 1
    fi
    tmp_keystore=$(mktemp "$TARGET_ROOT/.local/android/debug.keystore.XXXXXXXX")
    chmod 600 "$tmp_keystore"
    cp -- "$KEYSTORE_SRC" "$tmp_keystore"
    chmod 600 "$tmp_keystore"
    mv -n -- "$tmp_keystore" "$KEYSTORE_DST"
fi

printf 'Worktree .local bootstrap complete in: %s\n' "$TARGET_ROOT"
printf 'Export these before running Gradle or native host tests:\n'
printf '  export JAVA_HOME=/path/to/jdk-17\n'
printf '  export ANDROID_HOME="$HOME/Android/Sdk"\n'
printf '  export GRADLE_USER_HOME="$PWD/.local/gradle"\n'
printf '  export GRADLE_RO_DEP_CACHE=%s\n' "\"$SOURCE_ROOT/.local/gradle/caches\""
printf '  export ANDROID_USER_HOME="$PWD/.local/android"\n'
