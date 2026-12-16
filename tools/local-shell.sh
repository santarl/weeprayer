#!/usr/bin/env bash
# Opens a shell with the release key ready for tools/local-install.sh. Asks for the keystore password once.
#
#   tools/local-shell.sh        type the password, then run tools/local-install.sh as often as you like
#                               "exit" leaves the shell, drops the password and stops the Gradle daemon
#
# Keystore: $KS_PATH, else ~/.config/weeprayer/release.jks. The alias is asked once and saved (it is not a secret)
# in ~/.config/weeprayer/ks-alias. The password is never written to disk. A script cannot export into the shell
# that started it, which is why this starts a new one.
set -euo pipefail

DIR="${XDG_CONFIG_HOME:-$HOME/.config}/weeprayer"
KS="${KS_PATH:-$DIR/release.jks}"
die() { echo "error: $*" >&2; exit 1; }
[ -f "$KS" ] || die "no keystore at $KS"

if [ -f "$DIR/ks-alias" ]; then ALIAS=$(<"$DIR/ks-alias")
else
  read -rp "key alias: " ALIAS
  [ -n "$ALIAS" ] || die "no alias given"
  echo "$ALIAS" > "$DIR/ks-alias"
fi

read -rsp "keystore password: " PW; echo
if command -v keytool >/dev/null; then
  keytool -list -keystore "$KS" -alias "$ALIAS" <<<"$PW" >/dev/null 2>&1 \
    || die "wrong password, or no key called '$ALIAS' (delete $DIR/ks-alias to change the alias)"
fi

export KS_PATH="$KS" KS_ALIAS="$ALIAS" KS_PASS="$PW"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools"
unset PW

echo "Ready. Run tools/local-install.sh as often as you like; type exit when done."
"${SHELL:-bash}" -i || true
gradle --stop >/dev/null 2>&1 || true     # the daemon was started with the password in its environment
echo "Password dropped."
