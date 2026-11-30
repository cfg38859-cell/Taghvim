package app.tshia.calendar;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telecom.TelecomManager;
import android.view.accessibility.AccessibilityEvent;
import java.util.HashSet;
import java.util.Set;

/** در حالت تمرکز، هر برنامه‌ای جز این برنامه، تماس و پیامک را فوراً به این برنامه برمی‌گرداند */
public class FocusService extends AccessibilityService {
  private long last = 0;

  private Set<String> allowed() {
    Set<String> s = new HashSet<>();
    s.add(getPackageName());
    s.add("com.android.systemui");
    if (TshFocusPlugin.sp(this).getBoolean("strict", false)) { s.add("com.android.emergency"); return s; }
    s.add("com.android.phone");
    s.add("com.android.server.telecom");
    s.add("com.android.incallui");
    s.add("com.android.dialer");
    s.add("com.google.android.dialer");
    s.add("com.samsung.android.incallui");
    s.add("com.samsung.android.dialer");
    s.add("com.android.mms");
    s.add("com.google.android.apps.messaging");
    s.add("com.samsung.android.messaging");
    s.add("com.android.emergency");
    s.add("com.android.settings.intelligence");
    try {
      TelecomManager tm = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
      if (tm != null && tm.getDefaultDialerPackage() != null) s.add(tm.getDefaultDialerPackage());
      String sms = Telephony.Sms.getDefaultSmsPackage(this);
      if (sms != null) s.add(sms);
    } catch (Throwable e) { }
    return s;
  }

  @Override
  public void onAccessibilityEvent(AccessibilityEvent e) {
    try {
      if (e == null || e.getPackageName() == null) return;
      if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
      if (!TshFocusPlugin.active(this)) return;
      String p = e.getPackageName().toString();
      if (allowed().contains(p)) return;
      long now = System.currentTimeMillis();
      if (now - last < 700) return;
      last = now;
      Intent i = new Intent(this, MainActivity.class);
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      startActivity(i);
    } catch (Throwable x) { }
  }

  @Override public void onInterrupt() { }
}
