#!/usr/bin/env bash
set -euo pipefail

# Script to rename audio files from subfolders to resource-safe names in res/raw
# Run from repository root (zsh):
#   chmod +x scripts/rename_raw_audio.sh
#   ./scripts/rename_raw_audio.sh

ROOT="app/src/main/res/raw"

mv_if_exists() {
  local src="$1"
  local dst="$2"
  if [ -e "$src" ]; then
    mkdir -p "$(dirname "$dst")"
    echo "Renaming: '$src' -> '$dst'"
    mv -- "$src" "$dst"
  else
    echo "Not found: '$src' (skipping)"
  fi
}

# Affirmations
mv_if_exists "$ROOT/affirm/Sleep Healing.mp3" "$ROOT/affirm_sleep_healing.mp3"
mv_if_exists "$ROOT/affirm/Tinnitus Healing.mp3" "$ROOT/affirm_tinnitus_healing.mp3"
mv_if_exists "$ROOT/affirm/Angsiety Healing.mp3" "$ROOT/affirm_anxiety_healing.mp3"
mv_if_exists "$ROOT/affirm/Depression & Emotional Renewal.mp3" "$ROOT/affirm_depression_emotional_renewal.mp3"

# Backgrounds
mv_if_exists "$ROOT/bg/wind -over-ocean.wav" "$ROOT/bg_wind_over_ocean.wav"
mv_if_exists "$ROOT/bg/Rain.wav" "$ROOT/bg_rain.wav"

# Remove old directories if empty
if [ -d "$ROOT/affirm" ] && [ -z "$(ls -A "$ROOT/affirm")" ]; then
  rmdir "$ROOT/affirm" && echo "Removed empty directory: $ROOT/affirm"
fi
if [ -d "$ROOT/bg" ] && [ -z "$(ls -A "$ROOT/bg")" ]; then
  rmdir "$ROOT/bg" && echo "Removed empty directory: $ROOT/bg"
fi

echo "Done. Rebuild the app to pick up renamed resources."
