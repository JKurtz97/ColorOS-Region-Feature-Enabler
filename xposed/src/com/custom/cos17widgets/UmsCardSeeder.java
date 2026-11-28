package com.custom.cos17widgets;

import android.content.ContentValues;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import de.robv.android.xposed.XposedBridge;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

final class UmsCardSeeder {
  private static final String WEATHER_PKG = "net.oneplus.weather";
  private static final String WEATHER_RPK = "assets/rpk/WeatherNowRpk.rpk";
  private static final String DEFAULT_EXTRAS =
      "{\"cardCfgType\":101,\"preShowPkgName\":\"\",\"preShowPkgMinVersion\":\"\"}";
  private static final Pattern VER_CODE_RE = Pattern.compile("\"versionCode\"\\s*:\\s*(\\d+)");

  private static final class ColInfo {
    final String name;
    final String typeUpper;
    final boolean notNull;
    final boolean hasDefault;
    final int pk;

    ColInfo(String name, String typeUpper, boolean notNull, boolean hasDefault, int pk) {
      this.name = name;
      this.typeUpper = typeUpper;
      this.notNull = notNull;
      this.hasDefault = hasDefault;
      this.pk = pk;
    }
  }

  static boolean seedIfNeeded(Context ctx) {
    File dbFile = ctx.getDatabasePath("card_configs");
    if (dbFile == null || !dbFile.exists()) {
      XposedBridge.log("COS17WidgetsHook: card_configs not created yet");
      return false;
    }

    try (SQLiteDatabase db = SQLiteDatabase.openDatabase(
        dbFile.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
      try (Cursor pc = db.rawQuery("PRAGMA busy_timeout = 3000", null)) {
        pc.moveToFirst();
      }

      if (!tableExists(db, "CloudCardConfig")
          || !tableExists(db, "RpkLocalCardConfig")
          || !tableExists(db, "CardConfig")) {
        return false;
      }

      long weatherOk = queryLong(db,
          "SELECT COUNT(*) FROM CloudCardConfig WHERE type IN (10000053,10000054) AND (displayArea & 64)!=0");
      long lockTotal = queryLong(db,
          "SELECT COUNT(*) FROM CloudCardConfig WHERE (displayArea & 64)!=0");
      if (weatherOk == 2 && lockTotal >= 12) {
        XposedBridge.log("COS17WidgetsHook: CloudCardConfig already populated (" + lockTotal + " lock cards)");
        return true;
      }

      List<ColInfo> cols = readSchema(db);
      if (cols.isEmpty()) return false;

      Map<Integer, Map<String, Object>> src = new LinkedHashMap<>();
      try (Cursor c = db.rawQuery(
          "SELECT * FROM RpkLocalCardConfig WHERE (displayArea & 64)!=0 AND type != 100795", null)) {
        while (c.moveToNext()) {
          Map<String, Object> row = readRow(c);
          int type = toInt(row.get("type"), -1);
          if (type < 0) continue;
          Object pathObj = row.get("path");
          if (!isEmpty(pathObj)) row.put("instantCardUrl", String.valueOf(pathObj));

          Object pkgObj = row.get("packageName");
          if (!isEmpty(pkgObj)) {
            try (Cursor cc = db.rawQuery(
                "SELECT * FROM CardConfig WHERE type=? AND packageName=? LIMIT 1",
                new String[]{String.valueOf(type), String.valueOf(pkgObj)})) {
              if (cc.moveToFirst()) {
                for (Map.Entry<String, Object> e : readRow(cc).entrySet()) {
                  if (!isEmpty(e.getValue())) row.put(e.getKey(), e.getValue());
                }
                if (isEmpty(row.get("instantCardUrl")) && !isEmpty(pathObj)) {
                  row.put("instantCardUrl", String.valueOf(pathObj));
                }
              }
            }
          }
          src.put(type, row);
        }
      }

      if (src.isEmpty()) {
        XposedBridge.log("COS17WidgetsHook: RpkLocalCardConfig has 0 lock rows yet, deferring");
        return false;
      }

      Map<String, Object> base = querySingleRow(db, "SELECT * FROM CardConfig WHERE type=200057 LIMIT 1");
      if (base == null) {
        base = querySingleRow(db, "SELECT * FROM CardConfig WHERE (displayArea & 64)!=0 LIMIT 1");
      }

      String weatherIcon = null;
      int weatherLocVer = -1;
      if (base != null) {
        try {
          ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(WEATHER_PKG, 0);
          weatherIcon = (ai.icon != 0) ? ("@" + ai.icon) : "@2131232037";
          weatherLocVer = resolveWeatherLocVer(ai.sourceDir);
          if (weatherLocVer > 0) {
            int[][] specs = {{10000053, 10, 0}, {10000054, 5, 1}};
            String[] routes = {"cards/card1x1", "cards/card2x1"};
            for (int i = 0; i < specs.length; i++) {
              Map<String, Object> w = new HashMap<>(base);
              String url = "hap://widget/com.weathernow.desk/" + routes[i]
                  + "?__RPK_PATH__=android://" + WEATHER_PKG + "/" + WEATHER_RPK
                  + "&__LOC_VER__=" + weatherLocVer + "&__LOAD_STRATEGY__=1";
              w.put("type", specs[i][0]);
              w.put("priority", 0);
              w.put("groupId", 22);
              w.put("groupTitle", "Weather");
              w.put("groupIcon", weatherIcon);
              w.put("groupOrder", 3);
              w.put("name", "Current weather");
              w.put("desc", "Current weather");
              w.put("size", specs[i][1]);
              w.put("orderInGroup", specs[i][2]);
              w.put("packageName", WEATHER_PKG);
              w.put("componentName", "com.oplus.weather.quickcard.WeatherQuickCardWidgetProvider");
              w.put("displayArea", 64);
              w.put("protocol", 1);
              w.put("instantCardUrl", url);
              w.put("serviceId", "536878513");
              w.put("distributeType", "2");
              w.put("bizPkgName", WEATHER_PKG);
              w.put("extras", DEFAULT_EXTRAS);
              w.put("cardCfgType", 101);
              src.put(specs[i][0], w);
            }
          }
        } catch (Throwable t) {
          XposedBridge.log("COS17WidgetsHook: weather lookup skipped: " + t.getClass().getSimpleName());
        }
      }

      db.beginTransaction();
      try {
        db.delete("CloudCardConfig", null, null);
        for (Map<String, Object> d : src.values()) {
          putIfAbsent(d, "extras", DEFAULT_EXTRAS);
          putIfAbsent(d, "bizPkgName", d.containsKey("packageName") ? String.valueOf(d.get("packageName")) : "");
          putIfAbsent(d, "distributeType", "2");
          putIfAbsent(d, "category", 1);
          putIfAbsent(d, "operatingIcon", 1);
          putIfAbsent(d, "cardCfgType", 101);
          putIfAbsent(d, "priority", 0);

          ContentValues cv = buildContentValues(cols, d);
          db.insertWithOnConflict("CloudCardConfig", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        }
        db.setTransactionSuccessful();
      } finally {
        db.endTransaction();
      }

      XposedBridge.log("COS17WidgetsHook: seeded CloudCardConfig rows=" + src.size()
          + " weatherIcon=" + weatherIcon + " locVer=" + weatherLocVer);
      return true;
    } catch (Throwable t) {
      XposedBridge.log("COS17WidgetsHook: seedIfNeeded err: " + t);
      return false;
    }
  }

  private static ContentValues buildContentValues(List<ColInfo> cols, Map<String, Object> d) {
    ContentValues cv = new ContentValues();
    for (ColInfo col : cols) {
      // Drop unexpected primary keys (e.g., autoincrement id) while keeping composite (type, priority)
      if (col.pk > 0 && !"type".equals(col.name) && !"priority".equals(col.name)) continue;

      Object v = d.get(col.name);
      if (v == null) {
        if (!col.notNull || col.hasDefault) continue;
        if (col.typeUpper.contains("INT")) cv.put(col.name, 0);
        else if (col.typeUpper.contains("REAL") || col.typeUpper.contains("FLOA") || col.typeUpper.contains("DOUB")) cv.put(col.name, 0.0);
        else cv.put(col.name, "");
        continue;
      }

      if (col.typeUpper.contains("INT")) {
        cv.put(col.name, toLong(v, 0L));
      } else if (col.typeUpper.contains("REAL") || col.typeUpper.contains("FLOA") || col.typeUpper.contains("DOUB")) {
        cv.put(col.name, toDouble(v, 0.0));
      } else if (v instanceof byte[]) {
        cv.put(col.name, (byte[]) v);
      } else {
        cv.put(col.name, String.valueOf(v));
      }
    }
    return cv;
  }

  private static int resolveWeatherLocVer(String apkPath) {
    if (apkPath == null || apkPath.isEmpty()) return -1;
    try (ZipFile zf = new ZipFile(apkPath)) {
      ZipEntry rpkEntry = zf.getEntry(WEATHER_RPK);
      if (rpkEntry == null) return -1;
      try (ZipInputStream zis = new ZipInputStream(zf.getInputStream(rpkEntry))) {
        ZipEntry inner;
        while ((inner = zis.getNextEntry()) != null) {
          if ("manifest.json".equals(inner.getName())) {
            String json = readSmallStream(zis);
            Matcher m = VER_CODE_RE.matcher(json);
            if (m.find()) return Integer.parseInt(m.group(1));
            break;
          }
        }
      }
      return 70;
    } catch (Throwable t) {
      return 70;
    }
  }

  private static String readSmallStream(InputStream in) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[4096];
    int n, total = 0;
    while ((n = in.read(buf)) > 0 && total < 262144) {
      out.write(buf, 0, n);
      total += n;
    }
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  private static boolean tableExists(SQLiteDatabase db, String name) {
    return queryLong(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='" + name + "'") > 0;
  }

  private static long queryLong(SQLiteDatabase db, String sql) {
    try (Cursor c = db.rawQuery(sql, null)) {
      return c.moveToFirst() ? c.getLong(0) : 0L;
    }
  }

  private static Map<String, Object> querySingleRow(SQLiteDatabase db, String sql) {
    try (Cursor c = db.rawQuery(sql, null)) {
      return c.moveToFirst() ? readRow(c) : null;
    }
  }

  private static List<ColInfo> readSchema(SQLiteDatabase db) {
    List<ColInfo> list = new ArrayList<>();
    try (Cursor c = db.rawQuery("PRAGMA table_info(CloudCardConfig)", null)) {
      while (c.moveToNext()) {
        String name = c.getString(1);
        String type = c.getString(2);
        boolean notNull = c.getInt(3) != 0;
        boolean hasDefault = !c.isNull(4);
        int pk = c.getInt(5);
        list.add(new ColInfo(name, type == null ? "" : type.toUpperCase(Locale.ROOT), notNull, hasDefault, pk));
      }
    }
    return list;
  }

  private static Map<String, Object> readRow(Cursor c) {
    Map<String, Object> m = new HashMap<>();
    int n = c.getColumnCount();
    for (int i = 0; i < n; i++) {
      String k = c.getColumnName(i);
      switch (c.getType(i)) {
        case Cursor.FIELD_TYPE_INTEGER: m.put(k, c.getLong(i)); break;
        case Cursor.FIELD_TYPE_FLOAT: m.put(k, c.getDouble(i)); break;
        case Cursor.FIELD_TYPE_STRING: m.put(k, c.getString(i)); break;
        case Cursor.FIELD_TYPE_BLOB: m.put(k, c.getBlob(i)); break;
        default: break;
      }
    }
    return m;
  }

  private static void putIfAbsent(Map<String, Object> m, String k, Object v) {
    if (!m.containsKey(k) || m.get(k) == null) m.put(k, v);
  }

  private static boolean isEmpty(Object v) {
    return v == null || (v instanceof String && ((String) v).isEmpty());
  }

  private static int toInt(Object v, int def) {
    return (int) toLong(v, def);
  }

  private static long toLong(Object v, long def) {
    if (v instanceof Number) return ((Number) v).longValue();
    try { return Long.parseLong(String.valueOf(v).trim()); } catch (Throwable t) { return def; }
  }

  private static double toDouble(Object v, double def) {
    if (v instanceof Number) return ((Number) v).doubleValue();
    try { return Double.parseDouble(String.valueOf(v).trim()); } catch (Throwable t) { return def; }
  }
}
