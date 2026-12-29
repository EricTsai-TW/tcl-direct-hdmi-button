# TCL Direct HDMI Button

Use one learned infrared button to reach HDMI 3 on a TCL Google TV. The original remote had no dedicated HDMI key. Copying Source alone opened a menu and left the second remote without navigation or OK. This app lets one button do both jobs.

| Gesture | Result |
| --- | --- |
| Tap Source | TCL handles the normal input menu |
| Hold Source for at least one second, then release | Open HDMI 3 directly |

The menu may appear briefly during a hold. Any remote that sends a matching key can trigger the shortcut. The app runs on the TV without root, a network connection, a replacement launcher or a computer after setup.

**Tested on one TCL Smart TV Pro, G08_4K_GB, Android 14, UTT2.250416.001 AU02.** The owner confirmed HDMI 3 switching after reboot. Verify the input ID and key on other firmware before installing.

## How it works

[Hold.java](src/Hold.java) accepts Linux scan code 471 or Android TV_INPUT. On a non-cancelled release it subtracts the key-down timestamp from the event timestamp. At 1,000 ms or longer it sends an Android VIEW intent to TCL's TV app for passthrough input HW17. No timer or repeated IR frames are required. The service returns false so Android continues dispatching the original key.

The [accessibility configuration](res/xml/hold.xml) requests hardware key filtering. Android can deliver other key events to the service, which immediately ignores unmatched keys. It logs matching actions and durations locally. It cannot retrieve window content and the [manifest](AndroidManifest.xml) requests no internet permission.

## Build

Check **Releases** on the GitHub repository page first. If a release includes an APK, save it as `build/hold.apk` in the repository and skip to [Install](#install). Otherwise, follow the steps below.

Use Bash, zip, JDK 17, Android SDK Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to the SDK root and make sure the JDK tools are on PATH.

```bash
./build.sh
```

Run the script from the repository root. It creates `build/hold.apk`.

The script creates a local debug signing key in build/. Keep it private and back it up for future upgrades. For a separate signing key, supply KEYSTORE and STOREPASS. Android requires the same signing key for updates.

## Install

Install [ADB](https://developer.android.com/tools/releases/platform-tools) on your computer. Connect the computer and TV to the same trusted network.

On the TV, enable **Developer options** and **ADB debugging** over the network.

### 1. Connect to the TV

From the repository root, replace the example address and port below. Approve the connection on the TV if prompted.

```bash
TV=192.0.2.10:5555
adb connect "$TV"
```

### 2. Install the app and allow automatic startup

Run these commands in the same terminal.

```bash
adb -s "$TV" install -r build/hold.apk
adb -s "$TV" shell cmd appops set local.tcl.hdmi AUTO_START allow
adb -s "$TV" shell cmd appops write-settings
```

### 3. Enable the shortcut

On the TV, open **Settings → Accessibility → Hold Source for HDMI 3** and turn it on. Some models put **Accessibility** under **System**. The app has no launcher icon.

## Try it

Tap **Source** to open the input menu. Dismiss it, then hold **Source** for two seconds and release. The TV should switch to HDMI 3.

You can now turn off debugging. If the shortcut fails or stops working after a restart, see [Troubleshooting](docs/investigation.md#troubleshooting).

## Remove

Disable **Hold Source for HDMI 3** in Accessibility. Reconnect ADB as in [Install](#install), then run the commands below. If you used the UID-only setup from the investigation, add `--uid` after `appops set`.

```bash
adb -s "$TV" shell cmd appops set local.tcl.hdmi AUTO_START ignore
adb -s "$TV" shell cmd appops write-settings
adb -s "$TV" uninstall local.tcl.hdmi
```

## Further reading

[Investigation, measurements and troubleshooting](docs/investigation.md)

## License

[MIT License](LICENSE)
