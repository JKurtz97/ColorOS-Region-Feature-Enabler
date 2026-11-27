#!/system/bin/sh
MODDIR=${0%/*}
LOG="$MODDIR/service.log"
FORCE=0
[ "$1" = "--now" ] && FORCE=1

if [ "$FORCE" -eq 0 ]; then
  until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
  sleep 12
fi

PY="/data/data/com.termux/files/usr/bin/python3"
export LD_LIBRARY_PATH="/data/data/com.termux/files/usr/lib"
DB="/data/user/0/com.oplus.pantanal.ums/databases/card_configs"
[ -x "$PY" ] && [ -f "$DB" ] || { echo "missing py or db" > "$LOG"; exit 0; }

if [ "$FORCE" -eq 0 ]; then
  OK=$("$PY" -c "import sqlite3; c=sqlite3.connect('$DB'); w=c.execute('SELECT COUNT(*) FROM CloudCardConfig WHERE type IN (10000053,10000054) AND (displayArea & 64)!=0').fetchone()[0]; s=c.execute('SELECT COUNT(*) FROM CloudCardConfig WHERE type=222220132').fetchone()[0]; print(1 if w==2 and s==0 else 0)" 2>>"$LOG")
  [ "$OK" = "1" ] && { echo "already populated" > "$LOG"; exit 0; }
fi

/system/bin/am force-stop com.oplus.pantanal.ums 2>/dev/null
/system/bin/am force-stop com.oplus.wallpapers 2>/dev/null

"$PY" - <<'PY_EOF' > "$LOG" 2>&1
import sqlite3

db = "/data/user/0/com.oplus.pantanal.ums/databases/card_configs"
c = sqlite3.connect(db)
c.row_factory = sqlite3.Row
c_info = c.execute("PRAGMA table_info(CloudCardConfig)").fetchall()
src = {}

# 1. Load all 10 stock local lock-screen cards
for r in c.execute("SELECT * FROM RpkLocalCardConfig WHERE (displayArea & 64)!=0 AND type != 100795"):
    d = dict(r)
    d["instantCardUrl"] = d.get("path", "")
    cc = c.execute("SELECT * FROM CardConfig WHERE type=? AND packageName=? LIMIT 1", (d["type"], d["packageName"])).fetchone()
    if cc:
        d.update({k: v for k, v in dict(cc).items() if v not in (None, "")})
        if not d.get("instantCardUrl"):
            d["instantCardUrl"] = r["path"]
    src[d["type"]] = d

base = dict(c.execute("SELECT * FROM CardConfig WHERE type=200057 LIMIT 1").fetchone())
ext = '{"cardCfgType":101,"preShowPkgName":"","preShowPkgMinVersion":""}'

# 2. Inject Weather 1x1 and 2x1 with verified @2131232037 icon
for tid, sz, rt, oi in ((10000053, 10, "cards/card1x1", 0), (10000054, 5, "cards/card2x1", 1)):
    url = f"hap://widget/com.weathernow.desk/{rt}?__RPK_PATH__=android://net.oneplus.weather/assets/rpk/WeatherNowRpk.rpk&__LOC_VER__=70&__LOAD_STRATEGY__=1"
    d = dict(base)
    d.update(
        type=tid, groupId=22, groupTitle="Weather", groupIcon="@2131232037", groupOrder=3,
        name="Current weather", desc="Current weather", size=sz, orderInGroup=oi,
        packageName="net.oneplus.weather",
        componentName="com.oplus.weather.quickcard.WeatherQuickCardWidgetProvider",
        displayArea=64, protocol=1, instantCardUrl=url, serviceId="536878513",
        distributeType="2", bizPkgName="net.oneplus.weather", extras=ext, cardCfgType=101
    )
    src[tid] = d

c.execute("DELETE FROM CloudCardConfig")
for d in src.values():
    d.setdefault("extras", ext)
    d.setdefault("bizPkgName", d.get("packageName", ""))
    d.setdefault("distributeType", "2")
    d.setdefault("category", 1)
    d.setdefault("operatingIcon", 1)
    d.setdefault("cardCfgType", 101)
    row = {}
    for col in c_info:
        k, t = col[1], col[2].upper()
        v = d.get(k)
        if v is None:
            v = 0 if "INT" in t else ""
        elif "INT" in t and isinstance(v, str):
            v = int(v) if v.isdigit() else 0
        row[k] = v
    cols = ",".join(f"`{k}`" for k in row)
    qs = ",".join("?" * len(row))
    c.execute(f"INSERT OR REPLACE INTO CloudCardConfig ({cols}) VALUES ({qs})", list(row.values()))

c.commit()
print("CloudCardConfig synced:", c.execute("SELECT COUNT(*) FROM CloudCardConfig").fetchone()[0])
print("Steps rows remaining:", c.execute("SELECT COUNT(*) FROM CloudCardConfig WHERE type=222220132").fetchone()[0])
PY_EOF
