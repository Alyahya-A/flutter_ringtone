# Device tests

Checklists for testing on a real phone what the emulator tests in CI cannot check: what you hear, what you feel, and how the phone's own sound settings behave. They are not part of the published package.

One file per change, named `M<milestone>-<step>-<issue>-<slug>.md`. Each one says what to set up, the steps, the expected result of each step, which Android versions and brands matter, and has a pass/fail table to fill in.

## Run the example app on a phone

1. On the phone, turn on **Developer options** and **USB debugging** (Settings > About phone > tap *Build number* 7 times, then Settings > System > Developer options).
2. Connect the phone with USB and accept the debugging prompt on the phone.
3. Check that Flutter sees it:

   ```bash
   flutter devices
   ```

4. From the repository root, start the example app:

   ```bash
   cd example && flutter run
   ```

   With more than one device connected, add `-d <device id>` from `flutter devices`.

5. After changing the plugin's Kotlin code, stop the app (`q`) and run `flutter run` again: hot reload only reloads Dart code.

## Tips

- Turn the phone's volume sliders (alarm, ring, notification, media) to about half before you start, so you can hear both quieter and louder previews.
- Note the phone model, Android version and One UI (or other skin) version in the table of each checklist.
- The emulator tests run with `cd example && flutter test integration_test`, also on a phone. They play sounds at low volume.
