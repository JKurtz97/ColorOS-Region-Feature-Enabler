package com.custom.cos17widgets;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class WidgetRegionHook implements IXposedHookLoadPackage {
  private static final Set<ClassLoader> HOOKED_WIDGET_LOADERS = Collections.synchronizedSet(new HashSet<>());
  private static final Set<ClassLoader> HOOKED_CLOCK_LOADERS = Collections.synchronizedSet(new HashSet<>());
  private static volatile boolean propHookInstalled = false;
  private static volatile boolean loaderHookInstalled = false;
  private static volatile boolean umsSeederHooked = false;
  private static volatile boolean umsSeedTriggered = false;

  private static boolean isTargetProp(String k) {
    return "ro.vendor.oplus.regionmark".equals(k)
        || "ro.oplus.pipeline.region".equals(k)
        || "persist.sys.oplus.region".equals(k);
  }

  private static final XC_MethodHook ONE_TO_TWO = new XC_MethodHook() {
    @Override protected void afterHookedMethod(MethodHookParam p) {
      Object r = p.getResult();
      if (r instanceof Integer && ((Integer) r) == 1) p.setResult(2);
    }
  };

  private static final XC_MethodHook FORCE_FALSE = new XC_MethodHook() {
    @Override protected void afterHookedMethod(MethodHookParam p) {
      if (p.getResult() instanceof Boolean) p.setResult(false);
    }
  };

  private static boolean hookAllSafe(String className, ClassLoader l, String methodName, XC_MethodHook cb) {
    try {
      Class<?> c = XposedHelpers.findClass(className, l);
      Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(c, methodName, cb);
      return hooks != null && !hooks.isEmpty();
    } catch (Throwable t) {
      XposedBridge.log("COS17WidgetsHook: skip " + className + "." + methodName + " (" + t.getClass().getSimpleName() + ")");
      return false;
    }
  }

  private static boolean hookMethodSafe(String className, ClassLoader l, String methodName, Object... args) {
    try {
      XposedHelpers.findAndHookMethod(className, l, methodName, args);
      return true;
    } catch (Throwable t) {
      XposedBridge.log("COS17WidgetsHook: skip " + className + "." + methodName + " (" + t.getClass().getSimpleName() + ")");
      return false;
    }
  }

  private static void hookWidgetPlugin(ClassLoader l) {
    if (l == null || HOOKED_WIDGET_LOADERS.contains(l)) return;
    boolean ok = false;
    ok |= hookAllSafe("com.oplus.keyguard.style.widgets.container.controller.WidgetsContainerController", l, "getMaxWidgetsRowByClockStyle", ONE_TO_TWO);
    ok |= hookAllSafe("com.oplus.keyguard.style.widgets.container.data.CompressData", l, "isCompressed", FORCE_FALSE);
    if (ok) {
      HOOKED_WIDGET_LOADERS.add(l);
      XposedBridge.log("COS17WidgetsHook: hooked KeyguardStyleWidget rows");
    }
  }

  private static void hookClockPlugin(ClassLoader l) {
    if (l == null || HOOKED_CLOCK_LOADERS.contains(l)) return;
    boolean ok = false;
    String swl = "com.oplus.keyguard.clock.digital.domain.model.logic.StyleWidgetLogic";
    ok |= hookAllSafe(swl, l, "getMaxWidgetsRowByClockStyle", ONE_TO_TWO);
    ok |= hookAllSafe(swl, l, "calculateContainerCompressRowsIfNeed", ONE_TO_TWO);
    ok |= hookAllSafe(swl, l, "canCompressExpandedForChanged", FORCE_FALSE);
    ok |= hookAllSafe("com.oplus.keyguard.clock.digital.util.ext.StyleWidgetExKt", l, "getLayoutSwitchWidgetRows", ONE_TO_TWO);
    ok |= hookAllSafe("com.oplus.keyguard.clock.digital.config.DigitalClockStyleConfig", l, "getWidgetIsCompressed", FORCE_FALSE);
    if (ok) {
      HOOKED_CLOCK_LOADERS.add(l);
      XposedBridge.log("COS17WidgetsHook: hooked KeyguardPersonalityClocks rows");
    }
  }

  private static void installPropHooksOnce(ClassLoader l) {
    if (propHookInstalled) return;
    XC_MethodHook propHook = new XC_MethodHook() {
      @Override protected void beforeHookedMethod(MethodHookParam p) {
        if (p.args != null && p.args.length > 0 && isTargetProp(String.valueOf(p.args[0]))) {
          p.setResult("IN");
        }
      }
    };
    boolean ok = false;
    ok |= hookMethodSafe("android.os.SystemProperties", l, "get", String.class, propHook);
    ok |= hookMethodSafe("android.os.SystemProperties", l, "get", String.class, String.class, propHook);
    if (ok) propHookInstalled = true;
  }

  private static void installPluginLoaderHookOnce() {
    if (loaderHookInstalled) return;
    try {
      XposedBridge.hookAllConstructors(Class.forName("dalvik.system.BaseDexClassLoader"), new XC_MethodHook() {
        @Override protected void afterHookedMethod(MethodHookParam p) {
          if (p.args == null || p.args.length == 0) return;
          String path = String.valueOf(p.args[0]);
          if (path.contains("KeyguardStyleWidget")) hookWidgetPlugin((ClassLoader) p.thisObject);
          else if (path.contains("KeyguardPersonalityClocks")) hookClockPlugin((ClassLoader) p.thisObject);
        }
      });
      loaderHookInstalled = true;
    } catch (Throwable t) {
      XposedBridge.log("COS17WidgetsHook loader err: " + t);
    }
  }

  private static void triggerUmsSeedOnce(final Context ctx) {
    if (umsSeedTriggered) return;
    umsSeedTriggered = true;
    if (!UmsCardSeeder.seedIfNeeded(ctx)) {
      new Thread(new Runnable() {
        @Override public void run() {
          try {
            Thread.sleep(12000L);
            UmsCardSeeder.seedIfNeeded(ctx);
          } catch (Throwable t) {
            XposedBridge.log("COS17WidgetsHook: delayed seed err: " + t);
          }
        }
      }, "COS17UmsSeed").start();
    }
  }

  private static void installUmsSeederOnce() {
    if (umsSeederHooked) return;
    umsSeederHooked = true;
    try {
      XposedHelpers.findAndHookMethod(ContextWrapper.class, "attachBaseContext", Context.class, new XC_MethodHook() {
        @Override protected void afterHookedMethod(MethodHookParam p) {
          if (p.thisObject instanceof Application) triggerUmsSeedOnce((Context) p.thisObject);
        }
      });
    } catch (Throwable t) {
      XposedBridge.log("COS17WidgetsHook attachBaseContext hook err: " + t);
    }
    try {
      XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
        @Override protected void beforeHookedMethod(MethodHookParam p) {
          if (p.thisObject instanceof Application) triggerUmsSeedOnce((Context) p.thisObject);
        }
      });
    } catch (Throwable t) {
      XposedBridge.log("COS17WidgetsHook onCreate hook err: " + t);
    }
  }

  @Override
  public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
    String pkg = lp.packageName;
    if ("com.oplus.keyguard.style.widgets".equals(pkg)) {
      hookWidgetPlugin(lp.classLoader);
      return;
    }
    if ("com.oplus.keyguard.personality.clocks".equals(pkg)) {
      hookClockPlugin(lp.classLoader);
      return;
    }

    // Gate process-wide hooks so secondary packages loaded into host processes never pollute them
    if (!lp.isFirstApplication) return;

    if ("com.nearme.instant.platform".equals(pkg)
        || "com.nearme.instant.card".equals(pkg)
        || "com.oplus.pantanal.ums".equals(pkg)
        || "com.oplus.wallpapers".equals(pkg)) {
      installPropHooksOnce(lp.classLoader);
    }

    if ("com.nearme.instant.platform".equals(pkg)) {
      String c = "com.nearme.instant.utils.RegionConstant";
      hookMethodSafe(c, lp.classLoader, "getRegion", XC_MethodReplacement.returnConstant("IN"));
      hookMethodSafe(c, lp.classLoader, "isAllow", String.class, XC_MethodReplacement.returnConstant(true));
      hookMethodSafe(c, lp.classLoader, "isAllow", boolean.class, XC_MethodReplacement.returnConstant(true));
    }

    if ("com.oplus.pantanal.ums".equals(pkg) && "com.oplus.pantanal.ums".equals(lp.processName)) {
      installUmsSeederOnce();
    }

    if ("com.oplus.wallpapers".equals(pkg) || "com.android.systemui".equals(pkg)) {
      installPluginLoaderHookOnce();
    }

    XposedBridge.log("COS17WidgetsHook: active in pkg=" + pkg + " proc=" + lp.processName);
  }
}
