# Kingdom Wars – Android build

Playable first prototype: Kotlin Android app with a 6×6 tactical board, two sides, king health, and host/join TCP multiplayer on local Wi-Fi (port 47821).

GitHub Actions builds a debug APK on every push to main. Open Actions → Build Kingdom Wars APK → latest successful run → Artifacts → Kingdom-Wars-APK.

Both phones must be on the same Wi-Fi network. One player hosts and shares their local IP; the other joins using that IP.

This is a first playable build, not the promised 1,000-feature final game. World map, economy, diplomacy, technology, AI, scenarios, save and replay systems remain to be implemented.
