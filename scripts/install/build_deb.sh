#!/bin/sh
# Packages a built CLI onedir as a Debian/Ubuntu .deb.
#
#   scripts/install/build_deb.sh BUNDLE_DIR VERSION OUTPUT_DIR [ARCH]
#
# BUNDLE_DIR is the PyInstaller onedir (`<output>/apex` from apps/api/scripts/build_cli.py).
# ARCH is the Debian architecture (amd64, arm64); default: `dpkg --print-architecture`.
# Produces OUTPUT_DIR/apex-cli_<version>_<arch>.deb installing to /opt/apex-cli with a
# /usr/bin/apex symlink. The binary is frozen (Python and libraries bundled), so the package
# declares no dependencies beyond the base system.
set -eu

fail() { printf 'build_deb: %s\n' "$*" >&2; exit 1; }

[ "$#" -ge 3 ] || fail "usage: build_deb.sh BUNDLE_DIR VERSION OUTPUT_DIR [ARCH]"
BUNDLE="$1"
VERSION="${2#v}"
OUTPUT="$3"
ARCH="${4:-}"
command -v dpkg-deb >/dev/null 2>&1 || fail "dpkg-deb is required"
[ -x "$BUNDLE/apex" ] || fail "$BUNDLE/apex is not an executable CLI bundle"
case "$VERSION" in
  [0-9]*) ;;
  *) fail "invalid Debian version '$VERSION' (must start with a digit)" ;;
esac
case "$VERSION" in
  *[!0-9A-Za-z.+~-]*) fail "invalid Debian version '$VERSION'" ;;
esac
if [ -z "$ARCH" ]; then
  command -v dpkg >/dev/null 2>&1 || fail "pass ARCH (amd64 or arm64)"
  ARCH="$(dpkg --print-architecture)"
fi
case "$ARCH" in
  amd64|arm64) ;;
  *) fail "unsupported architecture '$ARCH'" ;;
esac

umask 022
ROOT="$(mktemp -d "${TMPDIR:-/tmp}/apex-deb.XXXXXX")"
trap 'rm -rf "$ROOT"' EXIT INT TERM
chmod 0755 "$ROOT"

mkdir -p "$ROOT/DEBIAN" "$ROOT/opt" "$ROOT/usr/bin" "$ROOT/usr/share/doc/apex-cli"
cp -R "$BUNDLE" "$ROOT/opt/apex-cli"
# A build-config.json next to the executable is public build configuration (world-readable on purpose).
find "$ROOT/opt/apex-cli" -type d -exec chmod 0755 {} +
find "$ROOT/opt/apex-cli" -type f -exec chmod go-w,a+r {} +
chmod 0755 "$ROOT/opt/apex-cli/apex"
ln -s /opt/apex-cli/apex "$ROOT/usr/bin/apex"

SIZE_KB="$(du -sk "$ROOT/opt" | awk '{print $1}')"
cat > "$ROOT/DEBIAN/control" <<EOF
Package: apex-cli
Version: $VERSION
Section: utils
Priority: optional
Architecture: $ARCH
Installed-Size: $SIZE_KB
Maintainer: Yug Patel <yug.dev04@gmail.com>
Homepage: https://github.com/Yug-dev0/Apex
Description: Apex command-line client
 Command-line client and headless daemon for Apex, the private library
 that keeps your files end-to-end encrypted in your own Telegram account.
 Designed for AI agents, servers and power users. Run "apex setup" to start.
EOF
cat > "$ROOT/usr/share/doc/apex-cli/copyright" <<EOF
Format: https://www.debian.org/doc/packaging-manuals/copyright-format/1.0/
Upstream-Name: apex
Source: https://github.com/Yug-dev0/Apex
EOF

mkdir -p "$OUTPUT"
TARGET="$OUTPUT/apex-cli_${VERSION}_${ARCH}.deb"
dpkg-deb --root-owner-group -Zxz --build "$ROOT" "$TARGET" >/dev/null
printf 'build_deb: wrote %s\n' "$TARGET"
