import 'package:flutter_test/flutter_test.dart';
import 'package:leaf2games2d/main.dart';

void main() {
  test('XP accumulates and advances levels without losing overflow', () {
    final profile = PlayerProfile(name: 'Test');
    profile.gainXp(250);
    expect(profile.level, 2);
    expect(profile.xp, 150);
  });

  test('profile data round-trips through JSON', () {
    final profile = PlayerProfile(name: 'Explorateur');
    profile.coins = 900;
    profile.eggs = 2;
    final restored = PlayerProfile.fromJson(profile.toJson(), 'Fallback');
    expect(restored.name, 'Explorateur');
    expect(restored.coins, 900);
    expect(restored.eggs, 2);
  });
}
