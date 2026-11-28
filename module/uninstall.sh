#!/system/bin/sh
(
  i=0
  until [ "$(getprop sys.boot_completed)" = "1" ]; do
    i=$((i + 1))
    [ "$i" -gt 180 ] && exit 0
    sleep 2
  done
  sleep 10

  pm uninstall com.custom.cos17widgets >/dev/null 2>&1

  j=0
  DB_DIR="/data/user/0/com.oplus.pantanal.ums/databases"
  until [ -d "$DB_DIR" ]; do
    j=$((j + 1))
    [ "$j" -gt 360 ] && exit 0
    sleep 5
  done

  am force-stop com.oplus.pantanal.ums >/dev/null 2>&1
  am force-stop com.oplus.wallpapers >/dev/null 2>&1
  rm -f "$DB_DIR/card_configs" "$DB_DIR/card_configs-wal" "$DB_DIR/card_configs-shm"
) >/dev/null 2>&1 &
