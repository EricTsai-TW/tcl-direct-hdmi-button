package local.tcl.hdmi;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

public class Hold extends AccessibilityService {
    private static final String TAG = "HoldHDMI";
    private static final int SOURCE_SCAN = 471; // Linux KEY_FN_F6
    private static final long HOLD_MS = 1000;
    private static final String HDMI_3 =
            "content://android.media.tv/passthrough/com.tcl.tvinput%2F.TvPassThroughService%2FHW17";

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
    @Override public void onServiceConnected() { Log.i(TAG, "Ready"); }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event.getScanCode() != SOURCE_SCAN && event.getKeyCode() != KeyEvent.KEYCODE_TV_INPUT) {
            return false;
        }

        // Measure on release. The IR receiver may never send repeat events.
        long held = event.getEventTime() - event.getDownTime();
        Log.i(TAG, "Source action=" + event.getAction() + " ms=" + held);
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled() && held >= HOLD_MS) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(HDMI_3))
                        .setPackage("com.tcl.tv")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException error) {
                Log.e(TAG, "Cannot open input", error);
            }
        }
        // Let TCL handle both events, including the original short press.
        return false;
    }
}
