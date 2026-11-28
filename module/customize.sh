SKIPUNZIP=0
VER=$(grep '^version=' "$MODPATH/module.prop" | cut -d= -f2)
[ -z "$VER" ] && VER="v1.3"

ui_print "=========================================="
ui_print "  ColorOS Region Feature Enabler $VER"
ui_print "=========================================="
ui_print "- Installing COS Lock screen Widgets..."

if [ -f "$MODPATH/apk/COS17WidgetsHook.apk" ]; then
  cp -f "$MODPATH/apk/COS17WidgetsHook.apk" /data/local/tmp/COS17WidgetsHook.apk
  chmod 0644 /data/local/tmp/COS17WidgetsHook.apk
  chcon u:object_r:shell_data_file:s0 /data/local/tmp/COS17WidgetsHook.apk 2>/dev/null
  RES=$(pm install -r -g /data/local/tmp/COS17WidgetsHook.apk 2>&1)
  rm -f /data/local/tmp/COS17WidgetsHook.apk
  ui_print "- APK Install Result: $RES"
else
  ui_print "! Warning: COS17WidgetsHook.apk missing from zip"
fi

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755

ui_print "=========================================="
ui_print " IMPORTANT ACTION REQUIRED BEFORE REBOOT: "
ui_print " 1. Open Vector / LSPosed Manager.        "
ui_print " 2. Enable 'COS Lock screen Widgets'.     "
ui_print " 3. Verify scope includes:                "
ui_print "    - System UI (com.android.systemui)    "
ui_print "    - Wallpapers (com.oplus.wallpapers)   "
ui_print "    - UMS (com.oplus.pantanal.ums)        "
ui_print "    - Instant Platform & Card             "
ui_print " 4. Reboot your device.                   "
ui_print "=========================================="
