#!/system/bin/sh
MODDIR=${0%/*}

patch_and_mount() {
  TGT="$1"
  OUT="$2"
  END_TAG="$3"
  shift 3
  [ -f "$TGT" ] || return 0
  grep -q " $TGT " /proc/mounts && return 0

  "$@" "$TGT" > "$OUT.tmp"
  if [ -s "$OUT.tmp" ] && grep -q "$END_TAG" "$OUT.tmp"; then
    mv -f "$OUT.tmp" "$OUT"
    chown 0:0 "$OUT"
    chmod 0644 "$OUT"
    chcon --reference="$TGT" "$OUT" 2>/dev/null || chcon u:object_r:system_file:s0 "$OUT"
    mount -o ro,bind "$OUT" "$TGT"
  else
    rm -f "$OUT.tmp"
  fi
}

# 1. Re-enable iPhone communication sharing feature flags
patch_and_mount \
  "/my_region/etc/extension/com.oplus.oplus-feature.xml" \
  "$MODDIR/com.oplus.oplus-feature.xml" \
  "</oplus-config>" \
  sed \
    -e 's/<unavailable-oplus-feature name="oplus\.software\.radio\.near_comm_shared_support"\/>/<oplus-feature name="oplus.software.radio.near_comm_shared_support"\/>/g' \
    -e 's/<unavailable-oplus-feature name="oplus\.software\.radio\.hfp_comm_shared_support"\/>/<oplus-feature name="oplus.software.radio.hfp_comm_shared_support"\/>/g'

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

# 4. Route SmartCard host URLs to India without altering NA carrier configs
patch_and_mount \
  "/my_region/etc/extension/com.oplus.app-features.xml" \
  "$MODDIR/com.oplus.app-features.xml" \
  "</extend_features>" \
  sed 's|smartcard-apps-us\.allawnos\.com|smartcard-apps-in.allawnos.com|g'
