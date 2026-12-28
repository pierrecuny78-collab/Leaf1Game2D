#pragma once
#include <cstdint>
#include <string>

// LeafDragons — original dragon kingdom game core (C++17).
// All game rules live here; the Android layer only renders and forwards
// touch commands as JSON. Save format is versioned JSON (nlohmann/json).
namespace leaf::dragons {

// Handles one JSON command and returns a JSON response:
// {"ok":bool,"msg":"...","state":{...full snapshot...}}
// Every command carries "now" (epoch seconds) so timers and offline
// production are deterministic and unit-testable.
std::string handle_command(const std::string& command_json);

// Test / lifecycle helpers.
void reset_game();
std::string export_save();
bool import_save(const std::string& save_json);

}  // namespace leaf::dragons
