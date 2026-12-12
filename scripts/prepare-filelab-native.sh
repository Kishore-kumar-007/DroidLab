#!/bin/sh
# Run once, with approval to download the pinned upstream source.
set -eu
cd "$(dirname "$0")/.."
cache=.local/filelab-native
release=libarchive-3.8.11.tar.xz
digest=a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2
mkdir -p "$cache"
if [ ! -f "$cache/$release" ]; then
    tmp=$(mktemp "$cache/download.XXXXXXXX")
    trap 'rm -f "$tmp"' EXIT
    curl --fail --location --proto '=https' --proto-redir '=https' "https://github.com/libarchive/libarchive/releases/download/v3.8.11/$release" --output "$tmp"
    printf '%s  %s\n' "$digest" "$tmp" | sha256sum -c -
    mv "$tmp" "$cache/$release"
fi
printf '%s  %s\n' "$digest" "$cache/$release" | sha256sum -c -
