#!/usr/bin/env bash
# Build the current checkout on this machine and install it on your phone over adb.
#
#   tools/local-install.sh          build (debug, side-by-side "Prayer staging"), install, launch
#   tools/local-install.sh --pick   choose the adb device again
#
# Device: $WEEPRAYER_ADB, else the one saved by tools/staging-install.sh (~/.config/weeprayer/adb-device).
# Needs: JDK 17, gradle 8.9, adb, and the Android SDK (platforms;android-35 + build-tools) in $ANDROID_HOME
# (default ~/Android/Sdk). Optional: KS_PATH, KS_PASS, KS_ALIAS to sign with the release key, so the app
# updates a CI staging install in place; without them the debug key is used (first install needs an uninstall).
set -euo pipefail

CONF="${XDG_CONFIG_HOME:-$HOME/.config}/weeprayer/adb-device"
PKG=io.rfsj.weeprayer.staging
die() { echo "error: $*" >&2; exit 1; }
for t in gradle adb git; do command -v "$t" >/dev/null || die "$t is not installed"; done
cd "$(git rev-parse --show-toplevel)"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
[ -d "$ANDROID_HOME/platforms" ] || die "no Android SDK at $ANDROID_HOME (set ANDROID_HOME)"

DEVICE="${WEEPRAYER_ADB:-}"
[ "${1:-}" = --pick ] && { DEVICE=; rm -f "$CONF"; }
[ -z "$DEVICE" ] && [ -f "$CONF" ] && DEVICE=$(<"$CONF")
if [ -z "$DEVICE" ]; then
  mapfile -t L < <(adb devices -l | awk 'NR>1 && $2=="device"')
  [ "${#L[@]}" -gt 0 ] || die "no adb devices (pair or connect your phone first)"
  n=1
  if [ "${#L[@]}" -gt 1 ]; then
    for i in "${!L[@]}"; do echo "  $((i + 1))) ${L[$i]}" >&2; done
    read -rp "device number: " n
  fi
  DEVICE=$(awk '{print $1}' <<<"${L[$((n - 1))]}")
  mkdir -p "$(dirname "$CONF")"; echo "$DEVICE" > "$CONF"
fi

export ANDROID_SERIAL="$DEVICE"
# Reuse the installed versionCode so builds can go back and forth with CI staging installs (adb refuses a downgrade)
VC=$(adb -s "$DEVICE" shell dumpsys package "$PKG" 2>/dev/null | grep -m1 -o 'versionCode=[0-9]*' | cut -d= -f2 || true)
ARGS=(); [ -n "$VC" ] && { ARGS+=(-PlocalVersionCode="$VC"); echo "Installed versionCode: $VC" >&2; }
if ! out=$(gradle installDebug --console=plain ${ARGS[@]+"${ARGS[@]}"} 2>&1 | tee /dev/stderr); then
  grep -q INSTALL_FAILED_UPDATE_INCOMPATIBLE <<<"$out" \
    && echo "The installed $PKG is signed with a different key. Uninstall it (loses its data): adb -s $DEVICE uninstall $PKG" >&2
  exit 1
fi
adb -s "$DEVICE" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null
echo "Installed and launched $PKG on $DEVICE"
