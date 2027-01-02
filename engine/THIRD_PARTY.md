# Dépendances libres vendored (versions épinglées)

| Bibliothèque | Version | Licence | Usage réel dans LeafDragons |
|---|---|---|---|
| nlohmann/json | 3.11.3 | MIT (`third_party/nlohmann/LICENSE.MIT`) | Sauvegarde versionnée, commandes JNI JSON, import/export |
| spdlog (+ fmt intégré) | 1.15.0 | MIT (`third_party/spdlog/LICENSE`) | Journal du royaume, formatage des messages du jeu |
| Catch2 | 3.7.1 | BSL-1.0 (`third_party/catch2/LICENSE.txt`) | Tests C++ hôte uniquement (pas dans l'APK) |
| Android NDK / CMake | r27c / 3.22.1 | Apache-2.0 / BSD | Compilation native arm64-v8a et armeabi-v7a |
| AndroidX / Compose | — | Apache-2.0 | Non utilisés : interface Canvas Android native, aucun gonflage |

Évaluées mais non intégrées dans cette première version, pour garder l'APK stable et légère :
SDL, raylib, Dear ImGui, Box2D, EnTT, miniaudio. Le rendu 2D procédural et les sons
synthétiques sont faits avec Android Canvas/AudioTrack, la logique complète est en C++17.
