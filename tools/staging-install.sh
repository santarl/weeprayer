#!/usr/bin/env bash
# Build the staging APK on GitHub and install it on your phone over adb.
#
#   tools/staging-install.sh            build the CURRENT git branch on GitHub (staging workflow), wait, download the APK, adb install it
#   tools/staging-install.sh --latest   skip the build: install the newest staging pre-release
#   tools/staging-install.sh --old      pick any earlier release (staging or v-release) to install
#   tools/staging-install.sh --delete   delete staging pre-releases (one, several, or all but the newest)
#   tools/staging-install.sh --pick     choose the adb device again
#
# Device: $WEEPRAYER_ADB if set (an adb serial, e.g. adb-XXXX._adb-tls-connect._tcp), otherwise the one
# saved on the first run in ~/.config/weeprayer/adb-device. A script cannot set a variable in your shell,
# so the first run saves the choice to that file and prints the export line if you prefer the variable.
# Needs: gh (logged in, repo + workflow scopes), adb, git. The workflow builds the PUSHED copy of the branch you run
# this from, and that branch must contain .github/workflows/staging.yml.
set -euo pipefail

CONF="${XDG_CONFIG_HOME:-$HOME/.config}/weeprayer/adb-device"
WORKFLOW=staging.yml
TARGET_KB="${TARGET_KB:-100}"   # size target shown after the build, in KB

die() { echo "error: $*" >&2; exit 1; }
for t in gh adb git; do command -v "$t" >/dev/null || die "$t is not installed"; done
cd "$(git rev-parse --show-toplevel)"

pick=0
latest=0
old=0
del=0
for a in "$@"; do
  case "$a" in
    --pick) pick=1 ;;
    --latest) latest=1 ;;
    --old) old=1 ;;
    --delete) del=1 ;;
    -h|--help) sed -n '2,13p' "$0"; exit 0 ;;
    *) die "unknown option: $a (try --help)" ;;
  esac
done

# Newest first. Fills TAGS / KINDS / DATES with the releases matching the jq filter in $1.
load_releases() {
  TAGS=(); KINDS=(); DATES=()
  local t k d
  while IFS=$'\t' read -r t k d; do TAGS+=("$t"); KINDS+=("$k"); DATES+=("$d"); done < <(
    gh release list --limit 50 --json tagName,isPrerelease,publishedAt \
      -q ".[] | select($1) | [.tagName, (if .isPrerelease then \"pre-release\" else \"release\" end), .publishedAt[:10]] | @tsv")
}

show_releases() {
  local i
  for i in "${!TAGS[@]}"; do printf '  %2d) %-22s %-12s %s\n' $((i + 1)) "${TAGS[$i]}" "${KINDS[$i]}" "${DATES[$i]}" >&2; done
}

STAGING='.isPrerelease and (.tagName | startswith("staging-"))'

# Deletes one release and its tag, but only if it really is a staging pre-release (checked again here).
delete_staging() {
  local ok
  ok=$(gh release view "$1" --json tagName,isPrerelease -q "$STAGING") || die "could not look up $1"
  [ "$ok" = true ] || die "refusing to delete $1: only staging pre-releases can be deleted"
  gh release delete "$1" --cleanup-tag --yes
  echo "deleted $1" >&2
}

# Only staging pre-releases are ever listed or deleted; v-releases are never touched.
delete_menu() {
  local ans yn n i t picks=()
  load_releases "$STAGING"
  [ "${#TAGS[@]}" -gt 0 ] || die "no staging pre-releases to delete"
  echo "Staging pre-releases (newest first). v-releases are never listed or deleted:" >&2
  show_releases
  echo "   a) delete all except the newest (${TAGS[0]})" >&2
  echo "   q) cancel" >&2
  read -r -p "Delete which? [numbers like '2 3', a, q]: " ans
  case "$ans" in
    q|Q|"") echo "cancelled" >&2; return 0 ;;
    a|A)
      [ "${#TAGS[@]}" -gt 1 ] || { echo "only one staging pre-release; nothing to delete" >&2; return 0; }
      for i in "${!TAGS[@]}"; do
        if [ "$i" -gt 0 ]; then picks+=("${TAGS[$i]}"); fi
      done ;;
    *)
      for n in ${ans//,/ }; do
        [[ "$n" =~ ^[0-9]+$ ]] && [ "$n" -ge 1 ] && [ "$n" -le "${#TAGS[@]}" ] || die "invalid choice: $n"
        picks+=("${TAGS[$((n - 1))]}")
      done ;;
  esac
  echo "Will delete the release and its tag: ${picks[*]}" >&2
  read -r -p "Sure? [y/N] " yn
  [[ "$yn" =~ ^[Yy] ]] || { echo "cancelled" >&2; return 0; }
  for t in "${picks[@]}"; do delete_staging "$t"; done
}

# Android package name for a release tag (staging builds have the .staging suffix).
pkg_for() {
  local p=io.rfsj.weeprayer
  [[ "$1" == staging-* ]] && p=$p.staging
  echo "$p"
}

# Installs an APK; if Android refuses a downgrade, offers to uninstall first (that erases the app's data).
install_apk() {
  local out pkg yn
  if out=$(adb -s "$DEVICE" install -r "$1" 2>&1); then echo "$out"; return 0; fi
  echo "$out" >&2
  grep -q 'VERSION_DOWNGRADE' <<<"$out" || exit 1
  pkg=$(pkg_for "$2")
  echo "The phone has a newer build of $pkg and Android refuses downgrades." >&2
  echo "Uninstalling first ERASES that app's data and settings." >&2
  read -r -p "Uninstall $pkg and install $2? [y/N] " yn
  [[ "$yn" =~ ^[Yy] ]] || exit 1
  adb -s "$DEVICE" uninstall "$pkg" >/dev/null
  adb -s "$DEVICE" install "$1"
}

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

# --- size helpers (all sizes in bytes internally, shown in KB = 1024 bytes) --

# Size in bytes of the first .apk asset of a release (empty if none).
apk_size() {
  gh release view "$1" --json assets \
    -q '[.assets[] | select(.name | endswith(".apk")) | .size] | .[0] // empty'
}

# Prints one comparison line: size_compare "<label>" "<tag>" "<new size in bytes>"
size_compare() {
  local label=$1 ref=$2 new=$3 old
  if [ -z "$ref" ]; then
    printf '  vs %-13s none found\n' "$label" >&2; return 0
  fi
  old=$(apk_size "$ref" || true)
  if [ -z "$old" ]; then
    printf '  vs %-13s %s has no apk\n' "$label" "$ref" >&2; return 0
  fi
  awk -v n="$new" -v o="$old" -v l="$label" -v r="$ref" 'BEGIN {
    d = n - o
    printf "  vs %-13s %-22s %.2f KB  (%+.2f KB, %+.0f bytes, %+.1f%%)\n", l, r, o/1024, d/1024, d, (o ? d/o*100 : 0)
  }' >&2
}

# Total size in bytes of the installed APK file(s) of a package on the phone (empty if unavailable).
# This is the APK(s) on disk (base + any splits), not app data or optimized dex/oat files.
installed_size() {
  adb -s "$DEVICE" shell "for f in \$(pm path $1 | cut -d: -f2); do stat -c %s \"\$f\"; done" 2>/dev/null \
    | tr -d '\r' | awk '/^[0-9]+$/ { s += $1; found = 1 } END { if (found) printf "%d", s }'
}

# ---------------------------------------------------------------------------

if [ "$del" = 1 ]; then delete_menu; exit 0; fi

DEVICE=""
if [ "$pick" = 0 ]; then
  DEVICE="${WEEPRAYER_ADB:-}"
  if [ -z "$DEVICE" ] && [ -f "$CONF" ]; then DEVICE=$(head -n1 "$CONF"); fi
fi
[ -n "$DEVICE" ] || choose_device

state=$(adb -s "$DEVICE" get-state 2>/dev/null || true)
[ "$state" = device ] || die "$DEVICE is not connected (adb says: ${state:-nothing}). Reconnect it, or run with --pick"

if [ "$old" = 1 ]; then
  load_releases true
  [ "${#TAGS[@]}" -gt 0 ] || die "no releases found"
  echo "Releases (newest first):" >&2
  show_releases
  read -r -p "Install which? [1-${#TAGS[@]}]: " n
  [[ "$n" =~ ^[0-9]+$ ]] && [ "$n" -ge 1 ] && [ "$n" -le "${#TAGS[@]}" ] || die "invalid choice"
  tag="${TAGS[$((n - 1))]}"
elif [ "$latest" = 1 ]; then
  tag=$(gh release list --limit 30 --json tagName,isPrerelease \
    -q '[.[] | select(.isPrerelease and (.tagName | startswith("staging-")))] | .[0].tagName // empty')
  [ -n "$tag" ] || die "no staging pre-release found"
else
  BRANCH=$(git symbolic-ref -q --short HEAD) || die "detached HEAD: check out a branch first"
  echo "Branch: $BRANCH" >&2
  if ! git ls-remote --exit-code --heads origin "$BRANCH" >/dev/null 2>&1; then
    echo "warning: branch '$BRANCH' does not exist on origin; the workflow can only build pushed branches." >&2
    read -r -p "Push it now (git push -u origin $BRANCH)? [y/N] " yn
    [[ "$yn" =~ ^[Yy] ]] || exit 1
    git push -u origin "$BRANCH"
  else
    git fetch -q origin "$BRANCH" || die "could not fetch origin/$BRANCH"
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

# Size of the new build compared to the target, the last staging and the last release build.
new_size=$(wc -c < "$apk" | tr -d ' ')
prev_staging=$(gh release list --limit 30 --json tagName,isPrerelease \
  -q "[.[] | select(.isPrerelease and (.tagName | startswith(\"staging-\")) and .tagName != \"$tag\")] | .[0].tagName // empty" || true)
last_release=$(gh release list --limit 50 --json tagName,isPrerelease \
  -q "[.[] | select((.isPrerelease | not) and .tagName != \"$tag\")] | .[0].tagName // empty" || true)

awk -v n="$new_size" -v t="$tag" 'BEGIN { printf "Size of %s: %.2f KB (%d bytes)\n", t, n/1024, n }' >&2
awk -v n="$new_size" -v k="$TARGET_KB" 'BEGIN {
  r = k * 1024 - n
  if (r >= 0) printf "  target %d KB: %.2f KB under (%.1f%% used)\n", k, r/1024, n/(k*1024)*100
  else        printf "  target %d KB: %.2f KB OVER (%.1f%% used)\n", k, -r/1024, n/(k*1024)*100
}' >&2
size_compare "last staging" "$prev_staging" "$new_size"
size_compare "last release" "$last_release" "$new_size"

echo "Installing on $DEVICE ..."
install_apk "$apk" "$tag"

# Download size vs. what is actually on the phone after install.
inst_size=$(installed_size "$(pkg_for "$tag")" || true)
if [ -n "$inst_size" ]; then
  awk -v d="$new_size" -v i="$inst_size" 'BEGIN {
    printf "Download: %.2f KB | Installed APK on phone: %.2f KB (%+.0f bytes)\n", d/1024, i/1024, i - d
  }' >&2
else
  echo "Could not read the installed size from the phone." >&2
fi
echo "Done: $tag installed."
