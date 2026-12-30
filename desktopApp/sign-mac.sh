#!/bin/bash
# sign-mac.sh APP KEY : signs APP with the certificate in KEY, a .p12 file whose password is in MAC_KEY_PASSWORD.
# sign-mac.sh APP DMG : puts the signed APP into DMG, because jpackage replaces the signature when it makes one.
# macOS remembers folder permissions by signature. Without a certificate every build counts as a new app and asks again.
set -euo pipefail
app=$1
work=$(mktemp -d)

if [[ $2 == *.dmg ]]; then
  trap 'hdiutil detach -quiet -force "$work/disk" 2>/dev/null || true; rm -rf "$work"' EXIT
  hdiutil convert -quiet "$2" -format UDRW -o "$work/writable.dmg"
  mkdir "$work/disk"
  hdiutil attach -quiet -nobrowse -mountpoint "$work/disk" "$work/writable.dmg"
  rm -rf "$work/disk/Clickwheel.app"
  ditto "$app" "$work/disk/Clickwheel.app"
  codesign --verify --deep --strict "$work/disk/Clickwheel.app"
  hdiutil detach -quiet "$work/disk"
  hdiutil convert -quiet "$work/writable.dmg" -format UDZO -o "$work/signed.dmg"
  mv "$work/signed.dmg" "$2"
  exit
fi

keychain=$work/sign.keychain-db
trap 'security delete-keychain "$keychain" 2>/dev/null || true; rm -rf "$work"' EXIT
pass=$(uuidgen)
security create-keychain -p "$pass" "$keychain"
security unlock-keychain -p "$pass" "$keychain"
security import "$2" -k "$keychain" -P "$MAC_KEY_PASSWORD" -T /usr/bin/codesign >/dev/null
security set-key-partition-list -S apple-tool:,apple: -s -k "$pass" "$keychain" >/dev/null 2>&1
# codesign on macOS 26 finds only keys in a listed keychain. The list of a real Mac is left alone.
if [[ -n ${GITHUB_ACTIONS:-} ]]; then security list-keychains -d user -s "$keychain" login.keychain-db; fi
identity=$(security find-certificate -Z "$keychain" | sed -n 's/^SHA-1 hash: //p' | head -1)
codesign -d --entitlements - --xml "$app" 2>/dev/null >"$work/entitlements.plist"
codesign --force --deep --options runtime --entitlements "$work/entitlements.plist" --keychain "$keychain" -s "$identity" "$app"
codesign --verify --deep --strict "$app"
