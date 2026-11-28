#!/system/bin/sh
MODDIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
LOG="$MODDIR/post-fs-data.log"
: > "$LOG"

patch_and_mount() {
  TGT="$1"
  OUT="$2"
  END_TAG="$3"
  shift 3
  if [ ! -f "$TGT" ]; then
    echo "SKIP (missing): $TGT" >> "$LOG"
    return 0
  fi
  if grep -q " $TGT " /proc/mounts; then
    echo "SKIP (already mounted): $TGT" >> "$LOG"
    return 0
  fi

  "$@" "$TGT" > "$OUT.tmp" 2>>"$LOG"
  if [ ! -s "$OUT.tmp" ] || ! grep -q "$END_TAG" "$OUT.tmp"; then
    echo "ERROR (invalid output): $TGT" >> "$LOG"
    rm -f "$OUT.tmp"
    return 1
  fi
  if cmp -s "$TGT" "$OUT.tmp"; then
    echo "SKIP (no match / unchanged): $TGT" >> "$LOG"
    rm -f "$OUT.tmp"
    return 0
  fi

  mv -f "$OUT.tmp" "$OUT"
  chown 0:0 "$OUT"
  chmod 0644 "$OUT"
  chcon --reference="$TGT" "$OUT" 2>/dev/null || chcon u:object_r:system_file:s0 "$OUT"
  if mount -o ro,bind "$OUT" "$TGT" 2>>"$LOG"; then
    echo "MOUNTED: $TGT" >> "$LOG"
  else
    echo "ERROR (mount failed): $TGT" >> "$LOG"
  fi
}

# 1. Re-enable iPhone communication sharing feature flags (whitespace-tolerant)
patch_and_mount \
  "/my_region/etc/extension/com.oplus.oplus-feature.xml" \
  "$MODDIR/com.oplus.oplus-feature.xml" \
  "</oplus-config>" \
  sed \
    -e 's/<unavailable-oplus-feature[[:space:]][[:space:]]*name="oplus\.software\.radio\.near_comm_shared_support"[[:space:]]*\/>/<oplus-feature name="oplus.software.radio.near_comm_shared_support"\/>/g' \
    -e 's/<unavailable-oplus-feature[[:space:]][[:space:]]*name="oplus\.software\.radio\.hfp_comm_shared_support"[[:space:]]*\/>/<oplus-feature name="oplus.software.radio.hfp_comm_shared_support"\/>/g'

# 2. Unhide ColorOS Phone/Contacts, InCallUI, and BlackListApp
patch_and_mount \
  "/my_stock/etc/config/app_v2.xml" \
  "$MODDIR/my_stock_app_v2.xml" \
  "</app>" \
  grep -vE 'pkg="(com\.android\.contacts|com\.android\.incallui|com\.oplus\.blacklistapp)"'

# 3. Unhide Nearby Communication Sharing and Instant Platform (Quick App engine)
patch_and_mount \
  "/my_region/etc/config/app_v2.xml" \
  "$MODDIR/my_region_app_v2.xml" \
  "</app>" \
  grep -vE 'pkg="(com\.oplus\.nearcomm|com\.nearme\.instant\.platform)"'

# 4. Route US SmartCard host URLs to India without altering NA carrier configs
patch_and_mount \
  "/my_region/etc/extension/com.oplus.app-features.xml" \
  "$MODDIR/com.oplus.app-features.xml" \
  "</extend_features>" \
  sed 's|smartcard-apps-us\.allawnos\.com|smartcard-apps-in.allawnos.com|g'
