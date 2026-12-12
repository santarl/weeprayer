#!/usr/bin/env bash
# Build the staging APK on GitHub and install it on your phone over adb.
#
#   tools/staging-install.sh            run the "staging" workflow, wait, download the APK, adb install it
#   tools/staging-install.sh --latest   skip the build: install the newest staging pre-release
#   tools/staging-install.sh --pick     choose the adb device again
#
# Device: $WEEPRAYER_ADB if set (an adb serial, e.g. adb-XXXX._adb-tls-connect._tcp), otherwise the one
# saved on the first run in ~/.config/weeprayer/adb-device. A script cannot set a variable in your shell,
# so the first run saves the choice to that file and prints the export line if you prefer the variable.
# Needs: gh (logged in, repo + workflow scopes), adb, git. The workflow builds the PUSHED staging branch.
set -euo pipefail

CONF="${XDG_CONFIG_HOME:-$HOME/.config}/weeprayer/adb-device"
BRANCH=staging
WORKFLOW=staging.yml

die() { echo "error: $*" >&2; exit 1; }
for t in gh adb git; do command -v "$t" >/dev/null || die "$t is not installed"; done
cd "$(git rev-parse --show-toplevel)"

pick=0
latest=0
for a in "$@"; do
  case "$a" in
    --pick) pick=1 ;;
    --latest) latest=1 ;;
    -h|--help) sed -n '2,10p' "$0"; exit 0 ;;
    *) die "unknown option: $a (try --help)" ;;
  esac
done

choose_device() {
  local lines=() l n i
  while IFS= read -r l; do lines+=("$l"); done < <(adb devices -l | awk 'NR>1 && $2=="device"')
  [ "${#lines[@]}" -gt 0 ] || die "no adb devices found. Pair or connect your phone first (Wireless debugging, adb pair / adb connect)"
  echo "adb devices:" >&2
  i=1
  for l in "${lines[@]}"; do echo "  $i) $l" >&2; i=$((i + 1)); done
  n=1
  if [ "${#lines[@]}" -gt 1 ]; then
    read -r -p "Which one? [1-${#lines[@]}]: " n
  else
    read -r -p "Use it? [Enter = yes, Ctrl-C = cancel] " _
  fi
  [[ "$n" =~ ^[0-9]+$ ]] && [ "$n" -ge 1 ] && [ "$n" -le "${#lines[@]}" ] || die "invalid choice"
  DEVICE=$(awk '{print $1}' <<<"${lines[$((n - 1))]}")
  mkdir -p "$(dirname "$CONF")"
  echo "$DEVICE" > "$CONF"
  echo "Saved $DEVICE to $CONF" >&2
  echo "To skip the lookup from your shell instead: export WEEPRAYER_ADB=$DEVICE" >&2
}

DEVICE=""
if [ "$pick" = 0 ]; then
  DEVICE="${WEEPRAYER_ADB:-}"
  if [ -z "$DEVICE" ] && [ -f "$CONF" ]; then DEVICE=$(head -n1 "$CONF"); fi
fi
[ -n "$DEVICE" ] || choose_device

state=$(adb -s "$DEVICE" get-state 2>/dev/null || true)
[ "$state" = device ] || die "$DEVICE is not connected (adb says: ${state:-nothing}). Reconnect it, or run with --pick"

if [ "$latest" = 1 ]; then
  tag=$(gh release list --limit 30 --json tagName,isPrerelease \
    -q '[.[] | select(.isPrerelease and (.tagName | startswith("staging-")))] | .[0].tagName // empty')
  [ -n "$tag" ] || die "no staging pre-release found"
else
  git fetch -q origin "$BRANCH" 2>/dev/null || true
  if git rev-parse -q --verify "refs/heads/$BRANCH" >/dev/null && git rev-parse -q --verify "origin/$BRANCH" >/dev/null; then
    ahead=$(git rev-list --count "origin/$BRANCH..$BRANCH")
    if [ "$ahead" -gt 0 ]; then
      echo "warning: local $BRANCH has $ahead commit(s) that are not pushed; the workflow builds the pushed branch." >&2
      read -r -p "Build anyway? [y/N] " yn
      [[ "$yn" =~ ^[Yy] ]] || exit 1
    fi
  fi

  prev=$(gh run list --workflow "$WORKFLOW" --branch "$BRANCH" --limit 1 --json databaseId -q '.[0].databaseId // 0')
  gh workflow run "$WORKFLOW" --ref "$BRANCH"
  run=""
  for _ in $(seq 1 30); do
    run=$(gh run list --workflow "$WORKFLOW" --branch "$BRANCH" --limit 5 --json databaseId \
      -q "map(select(.databaseId > $prev)) | .[0].databaseId // empty")
    [ -n "$run" ] && break
    sleep 2
  done
  [ -n "$run" ] || die "could not find the run that was just started"

  if ! gh run watch "$run" --exit-status; then
    echo "build failed. Last lines of the failing step:" >&2
    gh run view "$run" --log-failed | tail -n 40 >&2 || true
    exit 1
  fi
  sha=$(gh run view "$run" --json headSha -q .headSha)
  tag="staging-${sha:0:7}"
fi

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
echo "Downloading $tag ..."
gh release download "$tag" --pattern '*.apk' --dir "$tmp"
apk=$(ls "$tmp"/*.apk | head -n 1)

echo "Installing on $DEVICE ..."
adb -s "$DEVICE" install -r "$apk"
echo "Done: $tag installed."
