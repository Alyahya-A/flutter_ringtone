// Integration test for flutter_ringtone plugin.
//
// Run on Android device/emulator for full functionality.
// On other platforms the plugin is not registered: pick/copy return null and
// getRingtones returns [].

import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';

import 'package:flutter_ringtone/flutter_ringtone.dart';

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets('getRingtones returns list', (WidgetTester tester) async {
    final items = await FlutterRingtone.getRingtones(
      alarms: false,
      ringtones: true,
    );
    expect(items, isA<List<RingtoneItem>>());
  });

  testWidgets('stopPreview does not throw', (WidgetTester tester) async {
    await FlutterRingtone.stopPreview();
  });
}
