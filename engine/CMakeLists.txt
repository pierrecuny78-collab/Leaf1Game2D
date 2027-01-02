cmake_minimum_required(VERSION 3.22.1)
project(leafengine LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if(ANDROID)
  add_library(leafengine SHARED
    src/engine.cpp
    src/scene.cpp
    src/game.cpp
    src/dragons.cpp
    src/jni_bridge.cpp
  )
else()
  add_library(leafengine STATIC
    src/engine.cpp
    src/scene.cpp
    src/game.cpp
    src/dragons.cpp
  )
endif()
target_include_directories(leafengine PRIVATE include third_party third_party/spdlog)
# Vendored free dependencies (see engine/THIRD_PARTY.md):
# nlohmann/json 3.11.3 (MIT), spdlog 1.15.0 + fmt (MIT), Catch2 3.7.1 tests (BSL-1.0)
target_compile_options(leafengine PRIVATE -Wall -Wextra -Wpedantic)

option(LEAF_BUILD_TESTS "Build host-side LeafEngine2D tests" OFF)
if(LEAF_BUILD_TESTS)
  enable_testing()
  add_executable(leaf_scene_tests tests/scene_test.cpp)
  target_link_libraries(leaf_scene_tests PRIVATE leafengine)
  target_include_directories(leaf_scene_tests PRIVATE include)
  target_compile_options(leaf_scene_tests PRIVATE -Wall -Wextra -Wpedantic)
  add_test(NAME leaf_scene_tests COMMAND leaf_scene_tests)

  add_executable(leaf_game_tests tests/game_test.cpp)
  target_link_libraries(leaf_game_tests PRIVATE leafengine)
  target_include_directories(leaf_game_tests PRIVATE include)
  target_compile_options(leaf_game_tests PRIVATE -Wall -Wextra -Wpedantic)
  add_test(NAME leaf_game_tests COMMAND leaf_game_tests)

  add_executable(leaf_dragons_tests tests/dragons_test.cpp third_party/catch2/catch_amalgamated.cpp)
  target_link_libraries(leaf_dragons_tests PRIVATE leafengine)
  target_include_directories(leaf_dragons_tests PRIVATE include third_party third_party/catch2)
  add_test(NAME leaf_dragons_tests COMMAND leaf_dragons_tests)
endif()
