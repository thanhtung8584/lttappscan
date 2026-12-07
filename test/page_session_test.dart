import 'package:flutter_test/flutter_test.dart';
import '../lib/page_session.dart';
void main() {
  test('50 page cap, stable IDs and order', () {
    final s = PageSession();
    for (var i=0; i<50; i++) { s.add(ScanPageEntry('$i', '$i.jpg')); }
    expect(() => s.add(const ScanPageEntry('50','50.jpg')), throwsStateError);
    s.move(0,49); expect(s.pages.last.id,'0');
    s.rotate(49,-1); expect(s.pages.last.quarterTurns,3);
    s.rotate(49,1); expect(s.pages.last.quarterTurns,0);
    s.replace(49,'new.jpg'); expect(s.pages.last.id,'0');
    expect(s.pages.last.sourcePath,'new.jpg');
    expect(s.remove(49).id,'0'); expect(s.pages.length,49);
  });
  test('duplicate and invalid reorder do not mutate session', () {
    final s=PageSession()..add(const ScanPageEntry('a','a.jpg'));
    expect(() => s.add(const ScanPageEntry('a','b.jpg')), throwsStateError);
    expect(() => s.move(0,1), throwsRangeError);
    expect(s.pages.single.sourcePath,'a.jpg');
  });
}
