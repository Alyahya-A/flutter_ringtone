import 'package:flutter_test/flutter_test.dart';

import 'package:flutter_ringtone_example/main.dart';

void main() {
  testWidgets('Example app builds', (WidgetTester tester) async {
    await tester.pumpWidget(const ExampleApp());
    expect(find.text('flutter_ringtone'), findsOneWidget);
    expect(
      find.textContaining('Each block below matches one part of the API'),
      findsOneWidget,
    );
  });
}
