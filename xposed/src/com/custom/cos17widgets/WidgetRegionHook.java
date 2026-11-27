package com.custom.cos17widgets;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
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
  private static final Set<ClassLoader> HOOKED = Collections.synchronizedSet(new HashSet<>());
  private static final int STEP_BG = 0xFF353E36; // rgba(53, 62, 54, 1)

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

  private static final XC_MethodHook CLEAR_STEP_COLOR = new XC_MethodHook() {
    @Override protected void beforeHookedMethod(MethodHookParam p) {
      if (p.args != null && p.args.length > 0 && p.args[0] instanceof Integer
          && ((Integer) p.args[0]) == STEP_BG) {
        p.args[0] = Color.TRANSPARENT;
      }
    }
  };

  private static void hookStepBg(boolean deepCardProcess) {
    try {
      XposedHelpers.findAndHookMethod(View.class, "setBackgroundColor", int.class, CLEAR_STEP_COLOR);
      XposedHelpers.findAndHookConstructor(ColorDrawable.class, int.class, CLEAR_STEP_COLOR);
      XposedHelpers.findAndHookMethod(ColorDrawable.class, "setColor", int.class, CLEAR_STEP_COLOR);
      XposedHelpers.findAndHookMethod(GradientDrawable.class, "setColor", int.class, CLEAR_STEP_COLOR);
      if (deepCardProcess) {
        XposedHelpers.findAndHookMethod(Paint.class, "setColor", int.class, CLEAR_STEP_COLOR);
        XposedHelpers.findAndHookMethod(ColorStateList.class, "valueOf", int.class, CLEAR_STEP_COLOR);
        XposedHelpers.findAndHookMethod(Color.class, "argb", int.class, int.class, int.class, int.class,
            new XC_MethodHook() {
              @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (((Integer) p.args[0]) == 255 && ((Integer) p.args[1]) == 53
                    && ((Integer) p.args[2]) == 62 && ((Integer) p.args[3]) == 54) {
                  p.setResult(Color.TRANSPARENT);
                }
              }
            });
        XposedHelpers.findAndHookMethod(Color.class, "rgb", int.class, int.class, int.class,
            new XC_MethodHook() {
              @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (((Integer) p.args[0]) == 53 && ((Integer) p.args[1]) == 62
                    && ((Integer) p.args[2]) == 54) {
                  p.setResult(Color.TRANSPARENT);
                }
              }
            });
      }
      XposedBridge.log("COS17WidgetsHook: step_bg_clear armed (deep=" + deepCardProcess + ")");
    } catch (Throwable t) { XposedBridge.log("COS17WidgetsHook step_bg err: " + t); }
  }

  private static void hookWidgetPlugin(ClassLoader l) {
    if (!HOOKED.add(l)) return;
    try {
      XposedBridge.hookAllMethods(XposedHelpers.findClass(
          "com.oplus.keyguard.style.widgets.container.controller.WidgetsContainerController", l),
          "getMaxWidgetsRowByClockStyle", ONE_TO_TWO);
      XposedBridge.hookAllMethods(XposedHelpers.findClass(
          "com.oplus.keyguard.style.widgets.container.data.CompressData", l),
          "isCompressed", FORCE_FALSE);
      XposedBridge.log("COS17WidgetsHook: hooked KeyguardStyleWidget rows");
    } catch (Throwable t) { XposedBridge.log("COS17WidgetsHook widget err: " + t); }
  }

  private static void hookClockPlugin(ClassLoader l) {
    if (!HOOKED.add(l)) return;
    try {
      Class<?> swl = XposedHelpers.findClass(
          "com.oplus.keyguard.clock.digital.domain.model.logic.StyleWidgetLogic", l);
      XposedBridge.hookAllMethods(swl, "getMaxWidgetsRowByClockStyle", ONE_TO_TWO);
      XposedBridge.hookAllMethods(swl, "calculateContainerCompressRowsIfNeed", ONE_TO_TWO);
      XposedBridge.hookAllMethods(swl, "canCompressExpandedForChanged", FORCE_FALSE);
      XposedBridge.hookAllMethods(XposedHelpers.findClass(
          "com.oplus.keyguard.clock.digital.util.ext.StyleWidgetExKt", l),
          "getLayoutSwitchWidgetRows", ONE_TO_TWO);
      XposedBridge.hookAllMethods(XposedHelpers.findClass(
          "com.oplus.keyguard.clock.digital.config.DigitalClockStyleConfig", l),
          "getWidgetIsCompressed", FORCE_FALSE);
      XposedBridge.log("COS17WidgetsHook: hooked KeyguardPersonalityClocks rows");
    } catch (Throwable t) { XposedBridge.log("COS17WidgetsHook clock err: " + t); }
  }

  @Override
  public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
    String pkg = lp.packageName;
    if ("com.oplus.keyguard.style.widgets".equals(pkg)) { hookWidgetPlugin(lp.classLoader); return; }
    if ("com.oplus.keyguard.personality.clocks".equals(pkg)) { hookClockPlugin(lp.classLoader); return; }

    if ("com.nearme.instant.platform".equals(pkg) || "com.nearme.instant.card".equals(pkg)) {
      hookStepBg(true);
    } else if ("com.oplus.wallpapers".equals(pkg) || "com.android.systemui".equals(pkg)) {
      hookStepBg(false);
    }

    if ("com.nearme.instant.platform".equals(pkg) || "com.nearme.instant.card".equals(pkg)
        || "com.oplus.pantanal.ums".equals(pkg) || "com.oplus.wallpapers".equals(pkg)) {
      XC_MethodHook propHook = new XC_MethodHook() {
        @Override protected void beforeHookedMethod(MethodHookParam p) {
          if (p.args != null && p.args.length > 0 && isTargetProp(String.valueOf(p.args[0]))) p.setResult("IN");
        }
      };
      try {
        XposedHelpers.findAndHookMethod("android.os.SystemProperties", lp.classLoader, "get", String.class, propHook);
        XposedHelpers.findAndHookMethod("android.os.SystemProperties", lp.classLoader, "get", String.class, String.class, propHook);
      } catch (Throwable t) { XposedBridge.log("COS17WidgetsHook prop err: " + t); }
    }

    if ("com.nearme.instant.platform".equals(pkg)) {
      try {
        String c = "com.nearme.instant.utils.RegionConstant";
        XposedHelpers.findAndHookMethod(c, lp.classLoader, "getRegion", XC_MethodReplacement.returnConstant("IN"));
        XposedHelpers.findAndHookMethod(c, lp.classLoader, "isAllow", String.class, XC_MethodReplacement.returnConstant(true));
        XposedHelpers.findAndHookMethod(c, lp.classLoader, "isAllow", boolean.class, XC_MethodReplacement.returnConstant(true));
      } catch (Throwable t) { XposedBridge.log("COS17WidgetsHook region err: " + t); }
    }

    if ("com.oplus.wallpapers".equals(pkg) || "com.android.systemui".equals(pkg)) {
      try {
        XposedBridge.hookAllConstructors(Class.forName("dalvik.system.BaseDexClassLoader"), new XC_MethodHook() {
          @Override protected void afterHookedMethod(MethodHookParam p) {
            if (p.args == null || p.args.length == 0) return;
            String path = String.valueOf(p.args[0]);
            if (path.contains("KeyguardStyleWidget")) hookWidgetPlugin((ClassLoader) p.thisObject);
            else if (path.contains("KeyguardPersonalityClocks")) hookClockPlugin((ClassLoader) p.thisObject);
          }
        });
      } catch (Throwable t) { XposedBridge.log("COS17WidgetsHook loader err: " + t); }
    }
    XposedBridge.log("COS17WidgetsHook: active in " + pkg);
  }
}
