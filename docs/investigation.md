# Investigation log

The question was whether one learned IR signal could select HDMI 3 while retaining normal Source behavior. We tested the output action and the physical button separately before connecting them. Set `TV` and connect as shown in the [README](../README.md).

## Find a direct input action

Starting on Google TV Home, we sent the standard HDMI 3 key.

```bash
adb -s "$TV" shell input keyevent 245
adb -s "$TV" shell dumpsys window | grep mCurrentFocus
adb -s "$TV" shell dumpsys tv_input | grep -E 'hdmi_port=|TvPassThroughService'
```

Home remained focused and the viewer saw no change. This only tests an injected Android key. It does not rule out a discrete infrared code.

The hardware records linked each port to an ID. The TV input records linked those IDs to com.tcl.tvinput/.TvPassThroughService.

| Port | Hardware ID | Service suffix |
| --- | --- | --- |
| HDMI 1 | 15 | HW15 |
| HDMI 2 | 16 | HW16 |
| HDMI 3 | 17 | HW17 |
| HDMI 4 | 18 | HW18 |

We encoded the slashes inside the input ID as %2F so the entire ID forms one URI segment. The initial probe used Android's default intent resolver.

```bash
adb -s "$TV" shell am start -W -a android.intent.action.VIEW \
  -d content://android.media.tv/passthrough/com.tcl.tvinput%2F.TvPassThroughService%2FHW17
adb -s "$TV" shell dumpsys tv_input | grep 'inputId:'
```

TCL's player came to the foreground. The active session later reported HW17 and the viewer confirmed HDMI 3. Activity launch success alone was insufficient because the first hardware snapshot still showed an empty callback. The app targets com.tcl.tv explicitly. Only HDMI 3 was tested.

## Measure the physical key

An injected long TV_INPUT press opened TCL's source panel (com.tcl.suspension). The vendor layout file was unreadable by the ADB shell, so we measured actual key events.

```bash
adb -s "$TV" shell getevent -pl
# Use the node labelled MTK Smart TV IR Receiver on your own TV.
adb -s "$TV" shell timeout 20 getevent -lt /dev/input/event1
```

During capture, press only Source. Device numbers can change. These are the relevant timestamps in seconds from the first capture.

| Gesture | KEY_FN_F6 down | KEY_FN_F6 up | Duration |
| --- | ---: | ---: | ---: |
| Tap | 19611.920777 | 19612.200013 | 279 ms |
| Hold | 19616.733592 | 19622.108026 | 5,375 ms |

Both gestures produced a single down/up pair. One second gave a comfortable separation in these samples. A later app test reported 1,912 ms on release and an active HW17 session. The user confirmed the picture. A remote that emits a sequence of independent taps may need different logic.

## Reboot tests

TCL logged a denied service bind in TclAppBoot. Accessibility listed the service as enabled but the bound list was empty. AUTO_START was recognized on this firmware. APP_AUTO_START returned an unknown operation error.

We tested each grant separately, wrote pending AppOps settings to storage, rebooted, waited for sys.boot_completed, then checked the modes, bound service and running process.

| Package | UID override | Explicit write | Observed after restart |
| --- | --- | --- | --- |
| Allow | Absent | No | Package reverted to ignore. Service unbound |
| Allow | Allow | Yes | Bound. Owner confirmed shortcut |
| Allow | Absent | Yes | Bound. Process running |
| Ignore | Allow | Yes | Bound. Process running |

Either grant alone was sufficient for startup in one saved reboot trial each. The final TV state was UID-only. We did not repeat the physical gesture for each isolated trial. The first failure is consistent with a delayed settings write. These trials cannot prove the write command is always necessary. Firmware updates and full power loss were not tested.

### Reproduce the isolated trials

Only use these commands on the tested configuration with the original ignore default. Change just this app. Rebooting interrupts viewing. Choose one row at a time and confirm the reported modes before reboot.

```bash
# Package only. On this TV ignore cleared the UID override.
adb -s "$TV" shell cmd appops set --uid local.tcl.hdmi AUTO_START ignore
adb -s "$TV" shell cmd appops set local.tcl.hdmi AUTO_START allow
```

```bash
# UID only. This is the configuration left on the test TV.
adb -s "$TV" shell cmd appops set --uid local.tcl.hdmi AUTO_START allow
adb -s "$TV" shell cmd appops set local.tcl.hdmi AUTO_START ignore
```

```bash
adb -s "$TV" shell cmd appops write-settings
adb -s "$TV" shell cmd appops get local.tcl.hdmi AUTO_START
adb -s "$TV" reboot
# Wait for the TV to finish starting, then reconnect.
adb connect "$TV"
adb -s "$TV" shell getprop sys.boot_completed
adb -s "$TV" shell cmd appops get local.tcl.hdmi AUTO_START
adb -s "$TV" shell dumpsys accessibility | grep -Ei 'bound services|enabled services'
adb -s "$TV" shell pidof local.tcl.hdmi
```

## Troubleshooting

After trying a long press, run these checks with ADB connected.

```bash
adb -s "$TV" shell dumpsys accessibility | grep 'Bound services'
adb -s "$TV" shell logcat -d -s HoldHDMI:I | tail
adb -s "$TV" shell dumpsys tv_input | grep 'inputId:'
```

Look for the bound service, action 1 with at least 1,000 ms, and HW17. An enabled but unbound service cannot receive keys.

| Symptom | What to check |
| --- | --- |
| Service enabled but unbound | Look for TclAppBoot denials in logcat. Check the saved mode, then toggle only this service off and on. |
| Remote opens menu only | Compare getevent with HoldHDMI logs. Check the release duration. The raw scan code and Android key code can differ. |
| Hold logged but picture unchanged | Repeat the direct VIEW test. Check the current input ID and look for Cannot open input in logcat. |
| Other remote also triggers HDMI 3 | The filter matches keys across devices. It does not distinguish two remotes sharing the same signal. |
| Want another port | Verify that port with the VIEW probe before editing the URI in src/Hold.java. Update the app label and rebuild. |
