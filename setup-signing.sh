#!/data/data/com.termux/files/usr/bin/bash
# UNIVERSAL one-time key setup for ANY of your Android apps on GitHub.
# Usage:  bash setup-signing.sh owner/repo        (e.g. bash setup-signing.sh yourname/OnGoal-The-Fitness-Tracker)
#
# - First run ever: creates ONE master key (~/my-android-key.jks) and saves its password.
# - Every later app: re-uses the same key, just uploads it to that app's repo as secrets.
# Same key = every app you make can be updated over the old version, forever.
set -e

KEY="$HOME/my-android-key.jks"
INFO="$HOME/my-android-key-info.txt"
ALIAS="mykey"

echo "== 1/4 Tools =="
command -v keytool >/dev/null 2>&1 || pkg install -y openjdk-17
command -v gh >/dev/null 2>&1 || pkg install -y gh

if ! gh auth status >/dev/null 2>&1; then
  echo "== Log in to GitHub =="
  gh auth login -s repo,workflow
fi

REPO="${1:-}"
[ -z "$REPO" ] && REPO="$(gh repo view --json nameWithOwner -q .nameWithOwner 2>/dev/null || true)"
if [ -z "$REPO" ]; then
  echo "Tell me the repo:  bash setup-signing.sh owner/repo"; exit 1
fi

echo "== 2/4 Master key =="
if [ -f "$KEY" ]; then
  [ -f "$INFO" ] || { echo "Key exists but $INFO is missing - I need the password file."; exit 1; }
  PASS="$(grep '^Password:' "$INFO" | sed 's/^Password: *//')"
  echo "Re-using your existing master key."
else
  PASS="$(head -c 48 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 20)"
  keytool -genkeypair -keystore "$KEY" -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$PASS" -keypass "$PASS" -dname "CN=My Android Apps, O=Personal, C=IN"
  printf 'Master Android signing key\nFile:     %s\nAlias:    %s\nPassword: %s\n(store and key password are the same)\n' "$KEY" "$ALIAS" "$PASS" > "$INFO"
  mkdir -p /storage/emulated/0/Download 2>/dev/null || true
  cp "$KEY"  /storage/emulated/0/Download/my-android-key-BACKUP.jks 2>/dev/null || true
  cp "$INFO" /storage/emulated/0/Download/my-android-key-info-BACKUP.txt 2>/dev/null || true
  NEW=1
fi

echo "== 3/4 Saving key to $REPO secrets =="
base64 -w0 "$KEY" | gh secret set KEYSTORE_BASE64 --repo "$REPO"
printf '%s' "$PASS"  | gh secret set KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$PASS"  | gh secret set KEY_PASSWORD --repo "$REPO"
printf '%s' "$ALIAS" | gh secret set KEY_ALIAS --repo "$REPO"

echo "== 4/4 Done =="
echo "Signing key is set for $REPO."
if [ -n "$NEW" ]; then
  echo
  echo "!! BACK UP these 2 files from your Download folder to Google Drive, then delete them from Download:"
  echo "   my-android-key-BACKUP.jks"
  echo "   my-android-key-info-BACKUP.txt"
  echo "   Lose them = you can never ship an installable update for these apps."
fi
