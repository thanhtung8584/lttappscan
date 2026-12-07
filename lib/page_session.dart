/// Pure Dart document editing state; image/PDF persistence is handled separately.
class ScanPageEntry {
  final String id;
  final String sourcePath;
  final int quarterTurns;
  const ScanPageEntry(this.id, this.sourcePath, {this.quarterTurns = 0});
  ScanPageEntry rotated(int delta) => ScanPageEntry(id, sourcePath,
      quarterTurns: (quarterTurns + delta) % 4);
}
class PageSession {
  static const maxPages = 50;
  final List<ScanPageEntry> _pages = [];
  List<ScanPageEntry> get pages => List.unmodifiable(_pages);
  void add(ScanPageEntry page) {
    if (_pages.length >= maxPages) throw StateError('Tối đa 50 trang');
    if (_pages.any((p) => p.id == page.id)) throw StateError('Trùng mã trang');
    _pages.add(page);
  }
  void rotate(int index, int delta) => _pages[index] = _pages[index].rotated(delta);
  ScanPageEntry remove(int index) => _pages.removeAt(index);
  void move(int from, int to) {
    RangeError.checkValidIndex(from, _pages);
    RangeError.checkValidIndex(to, _pages);
    _pages.insert(to, _pages.removeAt(from));
  }
  void replace(int index, String sourcePath) {
    final old = _pages[index];
    _pages[index] = ScanPageEntry(old.id, sourcePath);
  }
}
