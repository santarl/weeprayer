#!/usr/bin/env bash
# Opens a shell with the release key ready for tools/local-install.sh. Asks for the keystore password once.
#
#   tools/local-shell.sh        type the password, then run tools/local-install.sh as often as you like
#                               "exit" leaves the shell, drops the password and stops the Gradle daemon
#
# The password comes from the keyring when it is there (secret-tool, attribute "app weeprayer"), else it is asked
# and can be saved there. Keystore: $KS_PATH, else ~/.config/weeprayer/release.jks. The alias is asked once and saved (it is not a secret)
# in ~/.config/weeprayer/ks-alias. It is never written to disk. A script cannot export into the shell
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

ok() { ! command -v keytool >/dev/null || keytool -list -keystore "$KS" -alias "$ALIAS" <<<"$1" >/dev/null 2>&1; }
HAVE_SECRET=0; command -v secret-tool >/dev/null && HAVE_SECRET=1
PW=
[ "$HAVE_SECRET" = 1 ] && PW=$(secret-tool lookup app weeprayer 2>/dev/null || true)
if [ -n "$PW" ] && ok "$PW"; then echo "Password taken from the keyring."
else
  [ -n "$PW" ] && echo "The keyring password does not open the keystore; asking instead." >&2
  read -rsp "keystore password: " PW; echo
  ok "$PW" || die "wrong password, or no key called '$ALIAS' (delete $DIR/ks-alias to change the alias)"
  if [ "$HAVE_SECRET" = 1 ]; then
    read -rp "save it in the keyring? [y/N] " A
    [[ "$A" =~ ^[Yy] ]] && printf %s "$PW" | secret-tool store --label="weeprayer keystore" app weeprayer
  fi
fi

export KS_PATH="$KS" KS_ALIAS="$ALIAS" KS_PASS="$PW"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools"
unset PW

echo "Ready. Run tools/local-install.sh as often as you like; type exit when done."
"${SHELL:-bash}" -i || true
gradle --stop >/dev/null 2>&1 || true     # the daemon was started with the password in its environment
echo "Password dropped."
