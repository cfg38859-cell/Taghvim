package app.tshia.calendar;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** حالت تمرکز حداکثری: فقط تماس و پیام، بقیه‌ی برنامه‌ها بسته؛ اعلان‌ها ساکت؛ صفحه سیاه‌وسفید؛ خروج فقط با رمز یا پایان زمان */
@CapacitorPlugin(name = "TshFocus")
public class TshFocusPlugin extends Plugin {
  static final String P = "tsh_focus";

  static SharedPreferences sp(Context c) { return c.getSharedPreferences(P, Context.MODE_PRIVATE); }

  static boolean active(Context c) {
    SharedPreferences s = sp(c);
    long until = s.getLong("until", 0);
    if (until > 0 && System.currentTimeMillis() > until) { end(c); return false; }
    return until > 0;
  }

  static boolean svcOn(Context c) {
    try {
      String en = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
      return en != null && en.contains(c.getPackageName() + "/" + FocusService.class.getName());
    } catch (Throwable e) { return false; }
  }

  static boolean secure(Context c) {
    return c.checkCallingOrSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == 0;
  }

  static void gray(Context c, boolean on) {
    try {
      if (!secure(c)) return;
      android.content.ContentResolver r = c.getContentResolver();
      Settings.Secure.putInt(r, "accessibility_display_daltonizer", 0);
      Settings.Secure.putInt(r, "accessibility_display_daltonizer_enabled", on ? 1 : 0);
    } catch (Throwable e) { }
  }

  static void quiet(Context c, boolean on) {
    try {
      NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
      if (nm == null || !nm.isNotificationPolicyAccessGranted()) return;
      SharedPreferences s = sp(c);
      if (on) {
        s.edit().putInt("oldf", nm.getCurrentInterruptionFilter()).apply();
        if (s.getBoolean("strict", false)) { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE); return; }
        int cat = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS | NotificationManager.Policy.PRIORITY_CATEGORY_MESSAGES;
        nm.setNotificationPolicy(new NotificationManager.Policy(cat, NotificationManager.Policy.PRIORITY_SENDERS_ANY, NotificationManager.Policy.PRIORITY_SENDERS_ANY));
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
      } else {
        nm.setInterruptionFilter(s.getInt("oldf", NotificationManager.INTERRUPTION_FILTER_ALL));
      }
    } catch (Throwable e) { }
  }

  static void end(Context c) {
    sp(c).edit().putLong("until", 0).apply();
    gray(c, false);
    quiet(c, false);
  }

  private static String hash(String p) {
    try {
      java.security.MessageDigest m = java.security.MessageDigest.getInstance("SHA-256");
      byte[] b = m.digest(("tsh" + p).getBytes("UTF-8"));
      StringBuilder sb = new StringBuilder();
      for (byte x : b) sb.append(String.format("%02x", x));
      return sb.toString();
    } catch (Throwable e) { return p; }
  }

  @PluginMethod
  public void status(PluginCall call) {
    Context c = getContext();
    JSObject r = new JSObject();
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    r.put("active", active(c));
    r.put("until", sp(c).getLong("until", 0));
    r.put("strict", sp(c).getBoolean("strict", false));
    r.put("service", svcOn(c));
    r.put("dnd", nm != null && nm.isNotificationPolicyAccessGranted());
    r.put("secure", secure(c));
    r.put("pkg", c.getPackageName());
    call.resolve(r);
  }

  @PluginMethod
  public void start(PluginCall call) {
    Context c = getContext();
    int min = call.getInt("minutes", 30);
    String pin = call.getString("pin", "");
    boolean strict = call.getBoolean("strict", false);
    if (TextUtils.isEmpty(pin)) { call.reject("pin"); return; }
    if (!svcOn(c)) { call.reject("service"); return; }
    sp(c).edit().putLong("until", System.currentTimeMillis() + min * 60000L).putString("pin", hash(pin)).putBoolean("strict", strict).apply();
    gray(c, true);
    quiet(c, true);
    try { if (getActivity() != null) getActivity().runOnUiThread(() -> { try { getActivity().startLockTask(); } catch (Throwable e) { } }); } catch (Throwable e) { }
    call.resolve();
  }

  @PluginMethod
  public void stop(PluginCall call) {
    Context c = getContext();
    String pin = call.getString("pin", "");
    if (active(c) && !hash(pin).equals(sp(c).getString("pin", ""))) { call.reject("wrong"); return; }
    end(c);
    try { if (getActivity() != null) getActivity().runOnUiThread(() -> { try { getActivity().stopLockTask(); } catch (Throwable e) { } }); } catch (Throwable e) { }
    call.resolve();
  }

  private void go(PluginCall call, Intent i) {
    try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); getContext().startActivity(i); call.resolve(); }
    catch (Throwable e) { call.reject("failed"); }
  }

  @PluginMethod public void openService(PluginCall call) { go(call, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
  @PluginMethod public void openDnd(PluginCall call) { go(call, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
}
