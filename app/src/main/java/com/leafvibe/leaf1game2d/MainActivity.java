package com.leafvibe.leaf1game2d;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.Locale;

/**
 * LeafDragons — original dragon kingdom game.
 * All rules live in the C++ core (leaf::dragons, engine/src/dragons.cpp);
 * this activity renders the JSON snapshot and forwards touch commands.
 * LeafStudio2D (studio module) is untouched by this game.
 */
public class MainActivity extends Activity {
    static { System.loadLibrary("leafengine"); }
    private native String nativeDragonsCommand(String commandJson);
    // Legacy native entry points kept for compatibility with older tools.
    private native void nativeMove(int dx, int dy);
    private native void nativeCollectEgg();
    private native int nativeHatchEgg();
    private native void nativeRestoreHatched(int count);
    private native int nativeHatched();
    private native int nativeCreatureCount();
    private native int nativeLastHatchRarity();
    private native void nativeWinBattle();
    private native void nativeRestore(int coins, int xp, int level, int eggs);
    private native int[] nativeFrame();
    private native int nativeCoins();
    private native int nativeXp();
    private native int nativeLevel();
    private native int nativeEggs();

    private static final int SCR_KINGDOM = 0, SCR_DRAGONS = 1, SCR_INDEX = 2,
            SCR_ISLANDS = 3, SCR_EXPLORE = 4, SCR_BATTLE = 5, SCR_ADVENTURE = 6,
            SCR_MORE = 7, SCR_BREED = 8, SCR_ARCHIPEL = 9, SCR_WORLD = 10,
            SCR_INTERIOR = 11, SCR_TITLES = 12; // écrans internes 3.0
    private static final String[] NAV = {"🏰 Royaume", "🐉 Dragons", "📖 Index",
            "🏝️ Îles", "🧭 Explorer", "⚔️ Combat", "🗺️ Aventure", "🌍 Monde"};
    private static final String[] DECOR_IDS = {"arbre", "rocher", "fontaine", "chateau",
            "tour", "nid", "portail_decor", "cristal", "ruine", "phare"};

    private JSONObject state;
    private int screen = SCR_KINGDOM;
    private float scroll = 0;
    private int selectedDragon = -1;
    private int breedA = -1, breedB = -1;
    private int shopElement = 0;
    private final Map<String, JSONObject> speciesMap = new HashMap<>();
    private int maxRarity = 4;
    private String indexQuery = "";
    private int indexElement = -1, indexRarity = -1, indexOwned = 0, indexPage = 0;
    private String selectedSpecies = "";
    private List<JSONObject> indexCache = null;
    private String indexCacheKey = "";
    private int selectedPlacementUid = -1;
    private float camX = 0, camY = 0, camZoom = 1f;
    private int archipelMode = 0, worldTab = 0, titleFamily = 0, titlePage = 0;
    private String titleQuery = "", indexTitle = "";
    private String decorSelected = "";
    private float avatarLocalX = 50f, avatarLocalY = 50f;
    private boolean avatarInit = false;
    private String searchQuery = "";
    private int sortMode = 0;
    private boolean favOnly = false;
    private String toastMsg = "";
    private long toastUntil = 0;
    private SharedPreferences prefs;
    private int profileSlot = 1;
    private GameView view;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ToneGenerator tones;

    private boolean soundOn() { return prefs.getBoolean("sound", true); }
    private boolean vibrationOn() { return prefs.getBoolean("vibration", true); }
    private boolean calmMode() { return prefs.getBoolean("calm", false); }
    private float textScale() { return prefs.getFloat("text_scale", 1f); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        installCrashJournal();
        prefs = getSharedPreferences("leafdragons", MODE_PRIVATE);
        profileSlot = prefs.getInt("profile_slot", 1);
        try { tones = new ToneGenerator(AudioManager.STREAM_MUSIC, 55); } catch (Exception ignored) {}
        loadProfile();
        view = new GameView(this);
        setContentView(view);
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (view != null) view.invalidate();
                handler.postDelayed(this, calmMode() ? 1000 : 120);
            }
        }, 120);
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                command("tick", null, false);
                handler.postDelayed(this, 30000);
            }
        }, 30000);
    }

    private void installCrashJournal() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                File f = new File(getFilesDir(), "leafdragons_crash.txt");
                try (FileWriter w = new FileWriter(f, true)) {
                    w.write(new java.util.Date() + " " + error + "\n");
                    for (StackTraceElement e : error.getStackTrace()) w.write("  " + e + "\n");
                }
            } catch (Exception ignored) {}
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    private String saveKey() { return "save_profile_" + profileSlot; }

    private void loadProfile() {
        String save = prefs.getString(saveKey(), "");
        commandRaw("load", extra("save", save));
        SharedPreferences old = getSharedPreferences("leaf1game2d_progress", MODE_PRIVATE);
        if (old.contains("coins") && !prefs.getBoolean("migrated_old_" + profileSlot, false)) {
            command("migrate_old", extra(
                    "coins", old.getInt("coins", 0), "xp", old.getInt("xp", 0),
                    "level", old.getInt("level", 1), "eggs", old.getInt("eggs", 0),
                    "hatched", old.getInt("hatched", 0)), true);
            prefs.edit().putBoolean("migrated_old_" + profileSlot, true).apply();
        }
    }

    private void persist() {
        if (state == null) return;
        String save = state.optString("save", "");
        if (!save.isEmpty()) prefs.edit().putString(saveKey(), save).apply();
    }

    private JSONObject commandRaw(String op, JSONObject extra) {
        try {
            JSONObject cmd = extra == null ? new JSONObject() : extra;
            cmd.put("op", op);
            cmd.put("now", System.currentTimeMillis() / 1000L);
            JSONObject r = new JSONObject(nativeDragonsCommand(cmd.toString()));
            if (r.has("state")) {
                JSONObject oldState = state;
                JSONObject ns = r.getJSONObject("state");
                boolean freshCatalog = ns.has("catalog");
                // Réponses légères: conserver les gros tableaux déjà connus.
                if (oldState != null) {
                    for (String key : new String[]{"catalog", "skills", "elements", "title_catalog", "decor_catalog"}) {
                        if (!ns.has(key) && oldState.has(key)) ns.put(key, oldState.get(key));
                    }
                }
                state = ns;
                if (freshCatalog) {
                    rebuildSpeciesMap();
                    syncAvatarFromState();
                    indexCache = null;
                }
            }
            persist();
            return r;
        } catch (Exception e) {
            toastMsg = "Erreur : " + e.getMessage();
            toastUntil = System.currentTimeMillis() + 3500;
            return new JSONObject();
        }
    }

    private void command(String op, JSONObject extra, boolean feedback) {
        JSONObject r = commandRaw(op, extra);
        if (r.optBoolean("ok", false) && "enter_place".equals(op)) { screen = SCR_INTERIOR; scroll = 0; }
        if (r.optBoolean("ok", false) && ("dungeon_start".equals(op) || "dungeon_enter".equals(op)
                || "dungeon_next".equals(op) || "bot_challenge".equals(op) || "guild_war".equals(op))) { screen = SCR_BATTLE; scroll = 0; }
        String msg = r.optString("msg", "");
        if (feedback && !msg.isEmpty()) {
            toastMsg = msg;
            toastUntil = System.currentTimeMillis() + 3800;
            boolean ok = r.optBoolean("ok", false);
            beep(ok ? ToneGenerator.TONE_PROP_ACK : ToneGenerator.TONE_PROP_NACK);
            if (ok) vibrate(25);
        }
        if (view != null) view.invalidate();
    }

    private void beep(int tone) {
        if (!soundOn() || tones == null) return;
        try { tones.startTone(tone, 90); } catch (Exception ignored) {}
    }
    private void vibrate(long ms) {
        if (!vibrationOn()) return;
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {}
    }

    @Override protected void onPause() {
        super.onPause();
        command("tick", null, false);
        persist();
    }

    private JSONArray arr(String key) {
        if (state == null) return new JSONArray();
        JSONArray a = state.optJSONArray(key);
        return a == null ? new JSONArray() : a;
    }
    private void rebuildSpeciesMap() {
        speciesMap.clear();
        JSONArray cat = arr("catalog");
        for (int i = 0; i < cat.length(); i++) {
            JSONObject sp = cat.optJSONObject(i);
            if (sp != null) {
                speciesMap.put(sp.optString("id"), sp);
                maxRarity = Math.max(maxRarity, sp.optInt("rarity"));
            }
        }
    }
    private JSONObject speciesOf(String id) {
        if (id == null) return new JSONObject();
        if (speciesMap.isEmpty() && arr("catalog").length() > 0) rebuildSpeciesMap();
        JSONObject sp = speciesMap.get(id);
        return sp == null ? new JSONObject() : sp;
    }
    private JSONObject ownedDragonForSpecies(String speciesId) {
        JSONArray ds = arr("dragons");
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d != null && speciesId.equals(d.optString("species"))) return d;
        }
        return null;
    }
    private JSONObject currentIsland() {
        JSONArray islands = arr("islands");
        int cur = state == null ? 0 : state.optInt("current_island");
        for (int i = 0; i < islands.length(); i++) {
            JSONObject isl = islands.optJSONObject(i);
            if (isl != null && isl.optInt("id") == cur) return isl;
        }
        return islands.length() > 0 ? islands.optJSONObject(0) : null;
    }
    private long fragUniversal() {
        JSONObject f = state == null ? null : state.optJSONObject("fragments");
        return f == null ? 0 : f.optLong("universal");
    }
    private long fragSpecies(String speciesId) {
        JSONObject f = state == null ? null : state.optJSONObject("fragments");
        JSONObject sp = f == null ? null : f.optJSONObject("species");
        return sp == null ? 0 : sp.optLong(speciesId);
    }
    private void syncAvatarFromState() {
        JSONObject av = state == null ? null : state.optJSONObject("avatar");
        if (av != null) {
            avatarLocalX = (float) av.optDouble("x", 50);
            avatarLocalY = (float) av.optDouble("y", 50);
            avatarLocalX = Math.max(2f, Math.min(98f, avatarLocalX));
            avatarLocalY = Math.max(2f, Math.min(98f, avatarLocalY));
            avatarInit = true;
        }
    }
    private static String trunc(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, Math.max(1, max - 1)) + "…";
    }
    private static int rarityColor(int rarity) {
        int[] colors = {0xFF78909C, 0xFF66BB6A, 0xFF42A5F5, 0xFFAB47BC, 0xFFFFA726, 0xFFEF5350};
        return colors[Math.max(0, Math.min(colors.length - 1, rarity))];
    }
    private static String formLabel(int form) {
        return form == 1 ? "Forme X" : form == 2 ? "Forme Y" : form == 3 ? "Forme Z" : "Forme —";
    }
    private String decorEmoji(String id) {
        JSONArray cat = arr("decor_catalog");
        for (int i = 0; i < cat.length(); i++) { JSONObject d = cat.optJSONObject(i);
            if (d != null && id != null && id.equals(d.optString("id"))) return d.optString("emoji", "✨"); }
        switch (id == null ? "" : id) {
            case "arbre": return "🌳";
            case "rocher": return "🪨";
            case "fontaine": return "⛲";
            case "chateau": return "🏰";
            case "tour": return "🗼";
            case "nid": return "🪺";
            case "portail_decor": return "🌀";
            case "cristal": return "🔮";
            case "ruine": return "🏛️";
            case "phare": return "🗽";
            default: return "✨";
        }
    }
    private String decorName(String id) {
        JSONArray cat = arr("decor_catalog");
        for (int i = 0; i < cat.length(); i++) { JSONObject d = cat.optJSONObject(i);
            if (d != null && id != null && id.equals(d.optString("id"))) return d.optString("name", id); }
        switch (id == null ? "" : id) {
            case "arbre": return "Arbre";
            case "rocher": return "Rocher";
            case "fontaine": return "Fontaine";
            case "chateau": return "Château";
            case "tour": return "Tour";
            case "nid": return "Nid";
            case "portail_decor": return "Portail";
            case "cristal": return "Cristal";
            case "ruine": return "Ruine";
            case "phare": return "Phare";
            default: return id == null ? "Décor" : id;
        }
    }
    private JSONObject dragonById(int id) {
        JSONArray ds = arr("dragons");
        for (int i = 0; i < ds.length(); i++) {
            JSONObject d = ds.optJSONObject(i);
            if (d != null && d.optInt("id") == id) return d;
        }
        return null;
    }
    private String elementName(int e) {
        JSONObject el = arr("elements").optJSONObject(e);
        return el == null ? "?" : el.optString("name");
    }
    private int elementColor(int e) {
        JSONObject el = arr("elements").optJSONObject(e);
        try { return Color.parseColor(el.optString("color", "#888888")); }
        catch (Exception ex) { return Color.GRAY; }
    }
    private int elementColor2(int e) {
        JSONObject el = arr("elements").optJSONObject(e);
        try { return Color.parseColor(el.optString("color2", "#CCCCCC")); }
        catch (Exception ex) { return Color.LTGRAY; }
    }
    private static String fmtTime(long sec) {
        if (sec <= 0) return "prêt !";
        if (sec < 60) return sec + " s";
        if (sec < 3600) return (sec / 60) + " min " + (sec % 60) + " s";
        return (sec / 3600) + " h " + ((sec % 3600) / 60) + " min";
    }
    private JSONObject extra(Object... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put(String.valueOf(kv[i]), kv[i + 1]);
        } catch (Exception ignored) {}
        return o;
    }

    private void textDialog(String title, String initial, java.util.function.Consumer<String> done) {
        EditText input = new EditText(this);
        input.setText(initial);
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton("OK", (d, w) -> done.accept(input.getText().toString().trim()))
                .setNegativeButton("Annuler", null).show();
    }
    private void confirmDialog(String title, String message, Runnable done) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton("Oui", (d, w) -> done.run())
                .setNegativeButton("Non", null).show();
    }

    private static final int REQ_EXPORT = 41, REQ_IMPORT = 42;
    private void exportSaveFile() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "leafdragons-sauvegarde-profil" + profileSlot + ".json");
        startActivityForResult(i, REQ_EXPORT);
    }
    private void importSaveFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        startActivityForResult(i, REQ_IMPORT);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (request == REQ_EXPORT) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(state.optString("save", "{}").getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Sauvegarde exportée", Toast.LENGTH_LONG).show();
            } else if (request == REQ_IMPORT) {
                StringBuilder sb = new StringBuilder();
                try (InputStream in = getContentResolver().openInputStream(uri);
                     BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                }
                command("import_save", extra("save", sb.toString()), true);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Erreur fichier : " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------ view
    private static final class Btn {
        RectF rect; String label; int color; Runnable action;
        Btn(float x, float y, float w, float h, String label, int color, Runnable action) {
            this.rect = new RectF(x, y, x + w, y + h);
            this.label = label; this.color = color; this.action = action;
        }
    }

    final class GameView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<Btn> buttons = new ArrayList<>();
        private float downY, lastY;
        private float downX = 0, lastX = 0, pinchDist = 0;
        private boolean dragged;
        private float contentHeight = 0;
        private float buttonScrollOffset = 0;

        GameView(Context c) { super(c); }

        private float u() { return getWidth() / 100f; }  // design unit
        private void text(Canvas c, String s, float x, float y, float size, int color, boolean bold) {
            paint.setColor(color);
            paint.setTextSize(size * u() * textScale());
            paint.setFakeBoldText(bold);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(s, x * u(), y * u(), paint);
        }
        private void textCenter(Canvas c, String s, float cx, float y, float size, int color, boolean bold) {
            paint.setColor(color);
            paint.setTextSize(size * u() * textScale());
            paint.setFakeBoldText(bold);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(s, cx * u(), y * u(), paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
        private void card(Canvas c, float x, float y, float w, float h, int color) {
            paint.setColor(color);
            c.drawRoundRect(new RectF(x * u(), y * u(), (x + w) * u(), (y + h) * u()),
                    3 * u(), 3 * u(), paint);
        }
        private void button(Canvas c, float x, float y, float w, float h, String label, int color, Runnable action) {
            card(c, x, y, w, h, color);
            paint.setColor(0x55000000);
            c.drawRoundRect(new RectF(x * u(), (y + h - 1.2f) * u(), (x + w) * u(), (y + h) * u()),
                    3 * u(), 3 * u(), paint);
            float size = Math.min(4.2f, h * 0.42f);
            if (label.length() > 0) size = Math.min(size, w / (label.length() * 0.58f));
            textCenter(c, label, x + w / 2f, y + h / 2f + size * 0.36f, size, Color.WHITE, true);
            buttons.add(new Btn(x * u(), (y - buttonScrollOffset) * u(), w * u(), h * u(), label, color, action));
        }
        /** Zone tactile invisible (cartes dessinées à la main). */
        private void touch(float x, float y, float w, float h, Runnable action) {
            buttons.add(new Btn(x * u(), (y - buttonScrollOffset) * u(), w * u(), h * u(),
                    "", 0, action));
        }
        private void bar(Canvas c, float x, float y, float w, float h, float ratio, int color) {
            card(c, x, y, w, h, 0x66000000);
            if (ratio > 0) card(c, x, y, Math.max(2, w * Math.min(1, ratio)), h, color);
        }

        private int shiftHue(int color, float degrees, float satMul, float valMul) {
            float[] hsv = new float[3];
            Color.colorToHSV(color, hsv);
            hsv[0] = (hsv[0] + degrees % 360 + 360) % 360;
            hsv[1] = Math.max(0f, Math.min(1f, hsv[1] * satMul));
            hsv[2] = Math.max(0.05f, Math.min(1f, hsv[2] * valMul));
            return Color.HSVToColor(Color.alpha(color), hsv);
        }
        private int paletteColor(int idx, int fallback) {
            int[] pal = {0xFFEF5350, 0xFF42A5F5, 0xFF66BB6A, 0xFFFFCA28, 0xFFAB47BC,
                    0xFF26A69A, 0xFFFF7043, 0xFFEC407A, 0xFF5C6BC0, 0xFF8D6E63,
                    0xFFECEFF1, 0xFF263238};
            if (idx <= 0) return fallback;
            return pal[(idx - 1) % pal.length];
        }

        private void drawDragon(Canvas c, float cx, float cy, float size, JSONObject species,
                                int stage, boolean flip) {
            drawDragonEx(c, cx, cy, size, species, stage, flip, null);
        }

        /**
         * Dragon procédural original: silhouette (body), cornes (horn), ailes (wing),
         * queue (tail), motifs (pattern), matériau et teinte (material/color_shift)
         * viennent de l'espèce; shiny/forme X-Y-Z/personnalisation/aura du dragon.
         */
        private void drawDragonEx(Canvas c, float cx, float cy, float size, JSONObject species,
                                  int stage, boolean flip, JSONObject dragon) {
            if (species == null) species = new JSONObject();
            int element = species.optInt("element");
            int seed = species.optInt("seed", 1);
            int body = Math.abs(species.optInt("body", seed)) % 6;
            int hornKind = Math.abs(species.optInt("horn", seed / 3)) % 5;
            int wingKind = Math.abs(species.optInt("wing", seed / 5)) % 5;
            int tailKind = Math.abs(species.optInt("tail", seed / 7)) % 6;
            int pattern = Math.abs(species.optInt("pattern", seed / 11)) % 6;
            int material = Math.abs(species.optInt("material", 0)) % 7;
            float colorShift = (float) species.optDouble("color_shift", 0);
            boolean shiny = dragon != null && dragon.optBoolean("shiny");
            int form = dragon == null ? 0 : dragon.optInt("form");
            int aura = dragon == null ? 0 : dragon.optInt("aura");
            if (dragon != null) {
                if (dragon.optInt("custom_material") > 0)
                    material = dragon.optInt("custom_material") % 7;
            }
            int main = shiftHue(elementColor(element), colorShift, 1f, 1f);
            int accent = shiftHue(elementColor2(element), colorShift * 0.7f, 1f, 1f);
            if (dragon != null) {
                main = paletteColor(dragon.optInt("custom1"), main);
                accent = paletteColor(dragon.optInt("custom2"), accent);
            }
            // Matériaux: cristal, métal, lave, glace, ombre, or.
            switch (material) {
                case 1: main = shiftHue(main, 25, 0.55f, 1.25f); accent = 0xFFE1F5FE; break;
                case 2: main = shiftHue(main, 0, 0.35f, 1.15f); accent = 0xFFCFD8DC; break;
                case 3: main = shiftHue(main, -8, 1.2f, 0.75f); accent = 0xFFFF9800; break;
                case 4: main = shiftHue(main, 12, 0.4f, 1.3f); accent = Color.WHITE; break;
                case 5: main = shiftHue(main, 40, 0.7f, 0.45f); accent = 0xFF7E57C2; break;
                case 6: main = 0xFFFFC107; accent = 0xFFFFECB3; break;
                default: break;
            }
            if (shiny) { main = shiftHue(main, 140, 1.1f, 1.12f); accent = shiftHue(accent, 140, 1f, 1.1f); }
            int formColor = form == 1 ? 0xFF29B6F6 : form == 2 ? 0xFFAB47BC
                    : form == 3 ? 0xFFFF7043 : 0;
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 2000) / 2000f;
            float bob = (float) Math.sin(t * Math.PI * 2 + seed) * size * 0.04f;
            float s = size * (stage == 0 ? 0.62f : stage == 1 ? 0.82f : 1f);
            if (form > 0) s *= 1.08f;
            float dir = flip ? -1 : 1;
            // Silhouettes: 0 rond, 1 long, 2 trapu, 3 fin/haut, 4 massif, 5 serpent
            float bw = s * (body == 1 ? 0.72f : body == 3 ? 0.42f : body == 5 ? 0.8f : 0.55f);
            float bh = s * (body == 2 ? 0.58f : body == 3 ? 0.62f : body == 5 ? 0.3f : 0.47f);
            float headR = s * (body == 2 ? 0.4f : body == 3 ? 0.27f : 0.34f);
            float headX = bw * 0.95f, headY = -bh * (body == 5 ? 0.7f : 1.05f);
            c.save();
            c.translate(cx * u(), (cy + bob / u()) * u());
            c.scale(dir, 1);
            // Ombre portée + respiration (qualité 3.0, sobre en mode calme).
            paint.setColor(0x44000000);
            c.drawOval(new RectF(-bw * 1.05f * u(), bh * 0.92f * u(), bw * 1.05f * u(), (bh + s * 0.28f) * u()), paint);
            if (dragon != null && dragon.optBoolean("monster")) {
                paint.setColor(0xFF311B92);
                for (int i = 0; i < 5; i++) {
                    Path spike = new Path();
                    float sx = -bw * 0.7f + i * bw * 0.35f;
                    spike.moveTo(sx * u(), -bh * 0.82f * u());
                    spike.lineTo((sx + s * 0.1f) * u(), (-bh - s * 0.38f) * u());
                    spike.lineTo((sx + s * 0.2f) * u(), -bh * 0.82f * u());
                    spike.close(); c.drawPath(spike, paint);
                }
            }
            // Aura / shiny / forme: halo + particules sobres.
            int halo = form > 0 ? formColor : shiny ? 0xFFFFD54F
                    : aura > 0 ? paletteColor(aura, accent) : 0;
            if (halo != 0) {
                paint.setColor(halo);
                paint.setAlpha(52);
                c.drawCircle(0, 0, s * 1.18f * u(), paint);
                paint.setAlpha(90);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.5f, s * 0.05f * u()));
                c.drawCircle(0, 0, s * (1.05f + 0.05f * (float) Math.sin(t * Math.PI * 2)) * u(), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(220);
                for (int i = 0; i < 6; i++) {
                    double a = t * Math.PI * 2 + i * Math.PI / 3 + seed;
                    c.drawCircle((float) Math.cos(a) * s * 1.12f * u(),
                            (float) Math.sin(a) * s * 0.95f * u(), s * 0.045f * u(), paint);
                }
                paint.setAlpha(255);
            }
            float wingFlap = calmMode() ? 0 : (float) Math.sin(t * Math.PI * 4 + seed) * s * 0.12f;
            // Queue selon tailKind
            paint.setColor(main);
            Path tail = new Path();
            float tailLen = s * (tailKind == 4 ? 1.25f : 1.05f);
            tail.moveTo(-bw * 0.7f * u(), bh * 0.5f * u());
            tail.quadTo(-tailLen * 0.9f * u(), bh * 0.8f * u(), -tailLen * u(), -s * 0.05f * u());
            tail.quadTo(-tailLen * 0.65f * u(), s * 0.05f * u(), -bw * 0.6f * u(), 0);
            tail.close();
            c.drawPath(tail, paint);
            float tx = -tailLen, ty = -s * 0.08f;
            switch (tailKind) {
                case 1: // pointe flèche
                    paint.setColor(accent);
                    Path arrow = new Path();
                    arrow.moveTo(tx * u(), (ty - s * 0.22f) * u());
                    arrow.lineTo((tx - s * 0.28f) * u(), ty * u());
                    arrow.lineTo(tx * u(), (ty + s * 0.22f) * u());
                    arrow.lineTo((tx + s * 0.12f) * u(), ty * u());
                    arrow.close(); c.drawPath(arrow, paint); break;
                case 2: // flamme
                    paint.setColor(0xFFFF7043);
                    c.drawCircle(tx * u(), ty * u(), s * 0.17f * u(), paint);
                    paint.setColor(0xFFFFCA28);
                    c.drawCircle(tx * u(), ty * u(), s * 0.09f * u(), paint); break;
                case 3: // cristal
                    paint.setColor(0xFF80DEEA);
                    Path cry = new Path();
                    cry.moveTo(tx * u(), (ty - s * 0.3f) * u());
                    cry.lineTo((tx + s * 0.14f) * u(), ty * u());
                    cry.lineTo(tx * u(), (ty + s * 0.3f) * u());
                    cry.lineTo((tx - s * 0.14f) * u(), ty * u());
                    cry.close(); c.drawPath(cry, paint); break;
                case 4: // nageoire
                    paint.setColor(accent); paint.setAlpha(200);
                    Path fin2 = new Path();
                    fin2.moveTo(tx * u(), ty * u());
                    fin2.lineTo((tx - s * 0.3f) * u(), (ty - s * 0.3f) * u());
                    fin2.lineTo((tx - s * 0.12f) * u(), ty * u());
                    fin2.lineTo((tx - s * 0.3f) * u(), (ty + s * 0.3f) * u());
                    fin2.close(); c.drawPath(fin2, paint); paint.setAlpha(255); break;
                case 5: // massue
                    paint.setColor(accent);
                    c.drawCircle(tx * u(), ty * u(), s * 0.2f * u(), paint);
                    paint.setColor(main);
                    for (int i = 0; i < 4; i++) {
                        double a = i * Math.PI / 2 + 0.4;
                        c.drawCircle((tx + (float) Math.cos(a) * s * 0.2f) * u(),
                                (ty + (float) Math.sin(a) * s * 0.2f) * u(), s * 0.06f * u(), paint);
                    }
                    break;
                default: // feuille Leaf
                    paint.setColor(0xFF66BB6A);
                    c.drawCircle(tx * u(), ty * u(), s * 0.14f * u(), paint);
                    paint.setColor(0xFF2E7D32);
                    c.drawCircle((tx + s * 0.05f) * u(), (ty - s * 0.05f) * u(), s * 0.07f * u(), paint);
                    break;
            }
            // Ailes selon wingKind (0 = aucune/petite)
            if (wingKind > 0 || form > 0) {
                float wScale = (wingKind == 0 ? 0.55f : 1f) * (form > 0 ? 1.25f : 1f);
                for (int side = 0; side < 2; side++) {
                    float ox = side == 0 ? -s * 0.08f : s * 0.05f;
                    float oy = -bh * 0.55f;
                    float tipX = ox - s * 0.75f * wScale * (side == 0 ? 1.1f : 0.85f);
                    float tipY = oy - s * 0.85f * wScale - wingFlap;
                    paint.setColor(side == 0 ? shiftHue(accent, 0, 1f, 0.8f) : accent);
                    paint.setAlpha(side == 0 ? 185 : 255);
                    Path wing = new Path();
                    if (wingKind == 2) { // plume: 3 lobes
                        wing.moveTo(ox * u(), oy * u());
                        for (int i = 0; i < 3; i++) {
                            float fx = ox - s * (0.35f + i * 0.22f) * wScale;
                            float fy = oy - s * (0.75f - i * 0.18f) * wScale - wingFlap;
                            wing.quadTo(fx * u(), fy * u(), (fx + s * 0.18f) * u(), (oy - s * 0.1f) * u());
                        }
                        wing.close();
                    } else if (wingKind == 3) { // feuille
                        wing.moveTo(ox * u(), oy * u());
                        wing.quadTo(tipX * u(), tipY * u(), (ox - s * 0.15f) * u(), (oy + s * 0.25f) * u());
                        wing.quadTo((ox - s * 0.3f) * u(), (oy - s * 0.2f) * u(), ox * u(), oy * u());
                        wing.close();
                    } else if (wingKind == 4) { // éclats cristal / libellule
                        wing.moveTo(ox * u(), oy * u());
                        wing.lineTo(tipX * u(), tipY * u());
                        wing.lineTo((ox - s * 0.25f) * u(), (oy - s * 0.15f) * u());
                        wing.lineTo((tipX + s * 0.15f) * u(), (oy + s * 0.1f) * u());
                        wing.close();
                    } else { // chauve-souris dentelée
                        wing.moveTo(ox * u(), oy * u());
                        wing.lineTo(tipX * u(), tipY * u());
                        wing.lineTo((ox - s * 0.3f) * u(), (oy - s * 0.18f) * u());
                        wing.lineTo((ox - s * 0.5f) * u(), (oy + s * 0.12f) * u());
                        wing.lineTo((ox - s * 0.18f) * u(), (oy + s * 0.18f) * u());
                        wing.close();
                    }
                    c.drawPath(wing, paint);
                    paint.setAlpha(255);
                }
            }
            // Pattes (pas pour le corps serpent)
            if (body != 5) {
                paint.setColor(shiftHue(main, 0, 1f, 0.85f));
                c.drawRoundRect(new RectF(-bw * 0.75f * u(), bh * 0.6f * u(), -bw * 0.3f * u(), (bh + s * 0.22f) * u()),
                        s * 0.1f * u(), s * 0.1f * u(), paint);
                c.drawRoundRect(new RectF(bw * 0.3f * u(), bh * 0.6f * u(), bw * 0.75f * u(), (bh + s * 0.22f) * u()),
                        s * 0.1f * u(), s * 0.1f * u(), paint);
            }
            // Corps + ventre, contour, dégradé et écailles.
            paint.setColor(main);
            c.drawOval(new RectF(-bw * u(), -bh * u(), bw * u(), bh * u()), paint);
            paint.setColor(0x33FFFFFF);
            c.drawOval(new RectF(-bw * 0.72f * u(), -bh * 0.92f * u(), bw * 0.25f * u(), -bh * 0.18f * u()), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, s * 0.045f * u()));
            paint.setColor(shiftHue(main, 0, 1f, 0.55f));
            c.drawOval(new RectF(-bw * u(), -bh * u(), bw * u(), bh * u()), paint);
            paint.setColor(0x553E2723);
            for (int row = 0; row < 3; row++) for (int col = 0; col < 4; col++) {
                float sx = -bw * 0.62f + col * bw * 0.38f + (row % 2) * bw * 0.16f;
                float sy = -bh * 0.42f + row * bh * 0.42f;
                c.drawArc(new RectF((sx - s * 0.13f) * u(), (sy - s * 0.1f) * u(),
                        (sx + s * 0.13f) * u(), (sy + s * 0.16f) * u()), 15, 150, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(accent);
            paint.setAlpha(215);
            c.drawOval(new RectF(-bw * 0.55f * u(), -bh * 0.25f * u(), bw * 0.7f * u(), bh * 0.92f * u()), paint);
            paint.setAlpha(255);
            // Motifs
            paint.setColor(shiftHue(accent, 30, 1f, 0.9f));
            if (pattern == 1) { // rayures
                paint.setAlpha(170);
                for (int i = 0; i < 3; i++) {
                    float px = -bw * 0.6f + i * bw * 0.45f;
                    c.drawRoundRect(new RectF(px * u(), -bh * 0.85f * u(), (px + s * 0.1f) * u(), bh * 0.2f * u()),
                            s * 0.05f * u(), s * 0.05f * u(), paint);
                }
                paint.setAlpha(255);
            } else if (pattern == 2) { // étoiles / points lumineux
                paint.setColor(0xFFFFF59D);
                for (int i = 0; i < 5; i++) {
                    float px = (-0.6f + ((seed * (i + 3)) % 110) / 100f) * bw;
                    float py = (-0.7f + ((seed * (i + 7)) % 90) / 100f) * bh;
                    c.drawCircle(px * u(), py * u(), s * 0.055f * u(), paint);
                }
            } else if (pattern == 3) { // écailles
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, s * 0.03f * u()));
                paint.setAlpha(170);
                for (int r = 0; r < 2; r++) for (int i = 0; i < 3; i++) {
                    float px = -bw * 0.5f + i * bw * 0.45f;
                    float py = -bh * 0.55f + r * bh * 0.45f;
                    c.drawArc(new RectF(px * u(), py * u(), (px + bw * 0.45f) * u(), (py + bh * 0.5f) * u()),
                            0, 180, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setAlpha(255);
            } else if (pattern == 4) { // losanges
                for (int i = 0; i < 3; i++) {
                    float px = -bw * 0.45f + i * bw * 0.45f, py = -bh * 0.25f;
                    Path dia = new Path();
                    dia.moveTo(px * u(), (py - s * 0.13f) * u());
                    dia.lineTo((px + s * 0.1f) * u(), py * u());
                    dia.lineTo(px * u(), (py + s * 0.13f) * u());
                    dia.lineTo((px - s * 0.1f) * u(), py * u());
                    dia.close(); c.drawPath(dia, paint);
                }
            } else if (pattern == 5) { // crête dorsale
                for (int i = 0; i < 4; i++) {
                    float px = -bw * 0.7f + i * bw * 0.45f;
                    Path spike = new Path();
                    spike.moveTo(px * u(), -bh * 0.8f * u());
                    spike.lineTo((px + s * 0.1f) * u(), (-bh - s * 0.22f) * u());
                    spike.lineTo((px + s * 0.2f) * u(), -bh * 0.75f * u());
                    spike.close(); c.drawPath(spike, paint);
                }
            } else { // taches
                paint.setAlpha(160);
                for (int i = 0; i < 3 + seed % 3; i++) {
                    float px = (-0.7f + ((seed * (i + 3)) % 120) / 100f) * bw;
                    float py = (-0.75f + ((seed * (i + 7)) % 80) / 100f) * bh;
                    c.drawCircle(px * u(), py * u(), s * 0.07f * u(), paint);
                }
                paint.setAlpha(255);
            }
            // Reflets matériau
            if (material == 1 || material == 2 || material == 4 || material == 6) {
                paint.setColor(Color.WHITE); paint.setAlpha(120);
                c.drawOval(new RectF(-bw * 0.7f * u(), -bh * 0.9f * u(), -bw * 0.1f * u(), -bh * 0.35f * u()), paint);
                paint.setAlpha(255);
            } else if (material == 3) { // fissures lave
                paint.setColor(0xFFFF9800);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.2f, s * 0.04f * u()));
                Path crack = new Path();
                crack.moveTo(-bw * 0.5f * u(), -bh * 0.4f * u());
                crack.lineTo(-bw * 0.15f * u(), -bh * 0.05f * u());
                crack.lineTo(bw * 0.25f * u(), -bh * 0.35f * u());
                c.drawPath(crack, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            // Tête + museau
            paint.setColor(main);
            c.drawCircle(headX * u(), headY * u(), headR * u(), paint);
            paint.setColor(accent);
            c.drawOval(new RectF((headX + headR * 0.25f) * u(), (headY - headR * 0.15f) * u(),
                    (headX + headR * 1.45f) * u(), (headY + headR * 0.75f) * u()), paint);
            // Cornes selon hornKind (+ forme = plus grandes)
            float horn = s * (0.16f + stage * 0.13f) * (form > 0 ? 1.45f : 1f);
            paint.setColor(form > 0 ? formColor : material == 6 ? 0xFFFFECB3 : 0xFFFFF8E1);
            if (hornKind == 1 || hornKind == 2 || form > 0) {
                int count = hornKind == 2 || form > 0 ? 2 : 1;
                for (int i = 0; i < count; i++) {
                    float hx = headX - headR * (0.35f - i * 0.55f);
                    Path hpath = new Path();
                    hpath.moveTo(hx * u(), (headY - headR * 0.75f) * u());
                    hpath.lineTo((hx - horn * 0.55f) * u(), (headY - headR * 0.75f - horn) * u());
                    hpath.lineTo((hx + headR * 0.5f) * u(), (headY - headR * 0.95f) * u());
                    hpath.close(); c.drawPath(hpath, paint);
                }
            } else if (hornKind == 3) { // bois ramifiés
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeWidth(Math.max(2f, s * 0.07f * u()));
                Path antler = new Path();
                float ax = headX - headR * 0.3f, ay = headY - headR * 0.8f;
                antler.moveTo(ax * u(), ay * u());
                antler.lineTo((ax - horn * 0.5f) * u(), (ay - horn) * u());
                antler.moveTo((ax - horn * 0.25f) * u(), (ay - horn * 0.5f) * u());
                antler.lineTo((ax + horn * 0.15f) * u(), (ay - horn * 0.85f) * u());
                antler.moveTo((ax - horn * 0.4f) * u(), (ay - horn * 0.8f) * u());
                antler.lineTo((ax - horn * 0.85f) * u(), (ay - horn * 1.05f) * u());
                c.drawPath(antler, paint);
                paint.setStyle(Paint.Style.FILL);
            } else if (hornKind == 4) { // couronne d'épines
                for (int i = 0; i < 3; i++) {
                    float hx = headX - headR * 0.6f + i * headR * 0.55f;
                    Path spike = new Path();
                    spike.moveTo(hx * u(), (headY - headR * 0.8f) * u());
                    spike.lineTo((hx + headR * 0.2f) * u(), (headY - headR * 0.8f - horn * 0.8f) * u());
                    spike.lineTo((hx + headR * 0.45f) * u(), (headY - headR * 0.85f) * u());
                    spike.close(); c.drawPath(spike, paint);
                }
            }
            // Oreille / nageoire
            paint.setColor(accent);
            Path ear = new Path();
            ear.moveTo((headX - headR * 0.7f) * u(), (headY - headR * 0.2f) * u());
            ear.lineTo((headX - headR * 1.5f) * u(), (headY - headR * 0.9f) * u());
            ear.lineTo((headX - headR * 0.65f) * u(), (headY + headR * 0.45f) * u());
            ear.close(); c.drawPath(ear, paint);
            // Œil, narine, sourire
            paint.setColor(Color.WHITE);
            c.drawCircle((headX + headR * 0.2f) * u(), (headY - headR * 0.25f) * u(), headR * 0.32f * u(), paint);
            paint.setColor(shiny ? 0xFF6A1B9A : 0xFF263238);
            c.drawCircle((headX + headR * 0.3f) * u(), (headY - headR * 0.25f) * u(), headR * 0.16f * u(), paint);
            paint.setColor(Color.WHITE);
            c.drawCircle((headX + headR * 0.36f) * u(), (headY - headR * 0.34f) * u(), headR * 0.06f * u(), paint);
            paint.setColor(0xFF263238);
            c.drawCircle((headX + headR * 1.15f) * u(), (headY + headR * 0.18f) * u(), s * 0.03f * u(), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, s * 0.035f * u()));
            c.drawArc(new RectF((headX + headR * 0.45f) * u(), (headY - headR * 0.1f) * u(),
                    (headX + headR * 1.3f) * u(), (headY + headR * 0.7f) * u()), 20, 90, false, paint);
            paint.setStyle(Paint.Style.FILL);
            // Symbole de forme X / Y / Z
            if (form > 0) {
                paint.setColor(formColor);
                paint.setTextSize(s * 0.55f * u());
                paint.setFakeBoldText(true);
                paint.setTextAlign(Paint.Align.CENTER);
                c.drawText(form == 1 ? "X" : form == 2 ? "Y" : "Z",
                        -bw * 0.15f * u(), (bh * 0.25f) * u(), paint);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setFakeBoldText(false);
            }
            c.restore();
        }

        private void drawEgg(Canvas c, float cx, float cy, float size, int element, int rarity) {
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 1600) / 1600f;
            float wobble = (float) Math.sin(t * Math.PI * 2) * size * 0.05f;
            c.save();
            c.translate((cx + wobble / u()) * u(), cy * u());
            paint.setColor(elementColor(element));
            c.drawOval(new RectF(-size * 0.42f * u(), -size * 0.58f * u(),
                    size * 0.42f * u(), size * 0.58f * u()), paint);
            paint.setColor(elementColor2(element));
            for (int i = 0; i < 4 + rarity; i++) {
                float px = (-0.25f + (i * 37 % 50) / 100f) * size;
                float py = (-0.4f + (i * 53 % 75) / 100f) * size;
                c.drawCircle(px * u(), py * u(), size * 0.09f * u(), paint);
            }
            paint.setColor(0xAAFFFFFF);
            c.drawOval(new RectF(-size * 0.28f * u(), -size * 0.5f * u(),
                    -size * 0.02f * u(), -size * 0.18f * u()), paint);
            c.restore();
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            buttons.clear();
            float w = getWidth(), h = getHeight();
            Paint bg = new Paint();
            bg.setShader(new LinearGradient(0, 0, 0, h, 0xFF0D2B1F, 0xFF1B4D3E, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, bg);
            if (state == null) {
                textCenter(c, "LeafDragons…", 50, 60, 6, Color.WHITE, true);
                return;
            }
            drawHeader(c);
            float top = 17;
            float bottom = h / u() - 13;
            c.save();
            c.clipRect(0, top * u(), w, bottom * u());
            c.translate(0, -scroll * u());
            buttonScrollOffset = scroll;
            float y = top + 2;
            switch (screen) {
                case SCR_KINGDOM: y = drawKingdom(c, y); break;
                case SCR_DRAGONS: y = drawDragons(c, y); break;
                case SCR_INDEX: y = drawIndex(c, y); break;
                case SCR_ISLANDS: y = drawIslands(c, y); break;
                case SCR_EXPLORE: y = drawExplore(c, y); break;
                case SCR_BREED: y = drawBreed(c, y); break;
                case SCR_BATTLE: y = drawBattle(c, y); break;
                case SCR_ADVENTURE: y = drawAdventure(c, y); break;
                case SCR_ARCHIPEL: y = drawArchipel(c, y); break;
                case SCR_WORLD: y = drawWorld(c, y); break;
                case SCR_INTERIOR: y = drawInterior(c, y); break;
                case SCR_TITLES: y = drawTitles(c, y); break;
                default: y = drawMore(c, y); break;
            }
            contentHeight = y - top;
            buttonScrollOffset = 0;
            c.restore();
            float maxScroll = Math.max(0, contentHeight - (bottom - top) + 4);
            if (scroll > maxScroll) scroll = maxScroll;
            if (scroll < 0) scroll = 0;
            if (screen == SCR_EXPLORE) drawExploreOverlay(c);
            drawNav(c);
            if (System.currentTimeMillis() < toastUntil && !toastMsg.isEmpty()) {
                card(c, 4, bottom - 11, 92, 9, 0xEE263238);
                textCenter(c, toastMsg, 50, bottom - 5.2f, 3.6f, 0xFFFFE58A, true);
            }
            if (!state.optBoolean("tutorial_done", false)) drawTutorial(c);
        }

        private void drawHeader(Canvas c) {
            card(c, 0, 0, 100, 16, 0xCC123B2A);
            text(c, "🐉 LeafDragons", 3, 6.5f, 5.2f, Color.WHITE, true);
            text(c, state.optString("profile", "Royaume") + "  •  Niv. " + state.optInt("player_level"),
                    3, 12.5f, 3.6f, 0xFFB9F6CA, false);
            bar(c, 42, 10.2f, 24, 2.6f,
                    state.optInt("player_xp_next") == 0 ? 0
                            : state.optInt("player_xp") / (float) state.optInt("player_xp_next"),
                    0xFF69F0AE);
            text(c, "🪙 " + state.optLong("gold") + "  🔮 " + state.optLong("orbs"),
                    66, 6.5f, 3.9f, 0xFFFFE58A, true);
            text(c, "🍖 " + state.optLong("food") + "  💎 " + state.optLong("gems")
                            + "  🧩 " + fragUniversal(),
                    66, 12.5f, 3.9f, Color.WHITE, true);
        }

        private void drawNav(Canvas c) {
            float hUnits = getHeight() / u();
            card(c, 0, hUnits - 12, 100, 12, 0xEE0A241A);
            float bw = 100f / NAV.length;
            for (int i = 0; i < NAV.length; i++) {
                final int target = i;
                int color = screen == i ? 0xFF2E7D32 : 0xFF1B4D3E;
                button(c, i * bw + 0.7f, hUnits - 11, bw - 1.4f, 10, NAV[i], color, () -> {
                    screen = target;
                    scroll = 0;
                    if (target == SCR_EXPLORE) syncAvatarFromState();
                    beep(ToneGenerator.TONE_PROP_BEEP);
                    invalidate();
                });
            }
        }

        private void drawTutorial(Canvas c) {
            float hUnits = getHeight() / u();
            paint.setColor(0xCC000000);
            c.drawRect(0, 0, getWidth(), getHeight(), paint);
            card(c, 6, hUnits * 0.22f, 88, 52, 0xFF1B4D3E);
            textCenter(c, "Bienvenue dans ton royaume ! 🐉", 50, hUnits * 0.22f + 9, 5, Color.WHITE, true);
            String[] lines = {
                    "1. Tes dragons produisent de l'or dans leurs habitats.",
                    "2. Nourris-les (🍖), fais-les évoluer, reproduis-les.",
                    "3. Les œufs éclosent à la nurserie, sans argent réel.",
                    "4. Donjon : bouton violet Royaume/Combat, puis Entrer.",
                    "5. Vue archipel : balaye, pince, voyage, entre partout.",
                    "6. Titres attrayants : guide 👑, effets et échanges réels.",
                    "7. Tout est sauvegardé automatiquement sur ton téléphone.",
                    "LeafStudio2D reste intact dans le dépôt, promis."
            };
            float y = hUnits * 0.22f + 17;
            for (String line : lines) {
                textCenter(c, line, 50, y, 3.7f, 0xFFE8F5E9, false);
                y += 6.2f;
            }
            button(c, 25, y + 2, 50, 10, "C'est parti !", 0xFF43A047,
                    () -> command("tutorial_done", null, false));
        }

        private float drawKingdom(Canvas c, float y) {
            // Island banner with a few housed dragons.
            card(c, 3, y, 94, 34, 0xFF2E7D32);
            paint.setColor(0xFF81C784);
            c.drawOval(new RectF(8 * u(), (y + 16) * u(), 92 * u(), (y + 40) * u()), paint);
            textCenter(c, "🏝️ Ton île-royaume", 50, y + 7, 5, Color.WHITE, true);
            JSONArray dragons = arr("dragons");
            int shown = 0;
            for (int i = 0; i < dragons.length() && shown < 4; i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d == null || d.optInt("habitat") < 0) continue;
                drawDragonEx(c, 20 + shown * 20, y + 23, 11, speciesOf(d.optString("species")),
                        d.optInt("stage"), shown % 2 == 1, d);
                shown++;
            }
            if (shown == 0) textCenter(c, "Range tes dragons dans des habitats !", 50, y + 24, 4, Color.WHITE, false);
            y += 37;
            button(c, 3, y, 45, 10, "🪙 Récolter", 0xFFEF6C00, () -> command("collect", null, true));
            long chestIn = state.optLong("chest_ready_in");
            button(c, 52, y, 45, 10, chestIn <= 0 ? "🎁 Coffre prêt !" : "🎁 Coffre " + fmtTime(chestIn),
                    chestIn <= 0 ? 0xFF8E24AA : 0xFF546E7A, () -> command("chest_open", null, true));
            y += 13;
            button(c, 3, y, 30, 10, "📖 Index 1000", 0xFF3949AB,
                    () -> { screen = SCR_INDEX; scroll = 0; invalidate(); });
            button(c, 35, y, 30, 10, "🏝️ Mes îles", 0xFF00897B,
                    () -> { screen = SCR_ISLANDS; scroll = 0; invalidate(); });
            button(c, 67, y, 30, 10, "🧭 Explorer", 0xFFEF6C00,
                    () -> { screen = SCR_EXPLORE; scroll = 0; syncAvatarFromState(); invalidate(); });
            y += 13;
            button(c, 3, y, 22, 10, "🕳️ Donjon", 0xFF6A1B9A,
                    () -> { screen = SCR_BATTLE; scroll = 0; invalidate(); });
            button(c, 26.5f, y, 22, 10, "🗺️ Vue archipel", 0xFF00897B,
                    () -> { screen = SCR_ARCHIPEL; archipelMode = 0; scroll = 0; invalidate(); });
            button(c, 50, y, 22, 10, "🌍 Monde vivant", 0xFFAD1457,
                    () -> { screen = SCR_WORLD; scroll = 0; invalidate(); });
            button(c, 73.5f, y, 23.5f, 10, "👑 Titres", 0xFF6A1B9A,
                    () -> { screen = SCR_TITLES; scroll = 0; invalidate(); });
            y += 13;
            JSONArray activeEvents = arr("events");
            if (activeEvents.length() > 0) {
                JSONObject ev = activeEvents.optJSONObject(0);
                card(c, 3, y, 94, 15, 0xFF4A148C);
                text(c, "🎉 " + ev.optString("name") + " • " + ev.optInt("progress") + "/" + ev.optInt("goal")
                        + " • œuf " + ev.optString("exclusive_name"), 6, y + 9.5f, 3.9f, Color.WHITE, true);
                y += 18;
            }
            text(c, "Habitats (production d'or)", 3, y + 4, 4.6f, Color.WHITE, true);
            y += 7;
            JSONArray habitats = arr("habitats");
            for (int i = 0; i < habitats.length(); i++) {
                JSONObject hab = habitats.optJSONObject(i);
                if (hab == null) continue;
                int e = hab.optInt("element");
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 21;
                int level = hab.optInt("level");
                card(c, x, y, 46, 19, level > 0 ? 0xFF245C40 : 0xFF37474F);
                paint.setColor(elementColor(e));
                c.drawCircle((x + 7) * u(), (y + 7) * u(), 4.5f * u(), paint);
                text(c, elementName(e), x + 14, y + 7.5f, 4.4f, Color.WHITE, true);
                if (level > 0) {
                    text(c, "Niv. " + level + "  •  " + hab.optInt("housed") + "/" + hab.optInt("capacity") + " dragons",
                            x + 3, y + 13.5f, 3.5f, 0xFFC8E6C9, false);
                    if (level < 5) {
                        final int el = e;
                        button(c, x + 24, y + 11, 20, 7, "⬆ " + hab.optInt("upgrade_cost") + "🪙",
                                0xFF43A047, () -> command("upgrade_habitat", extra("element", el), true));
                    }
                } else {
                    final int el = e;
                    button(c, x + 3, y + 11, 40, 7, "Construire " + hab.optInt("buy_cost") + "🪙",
                            0xFFEF6C00, () -> command("buy_habitat", extra("element", el), true));
                }
                if (i == habitats.length() - 1) y += 21;
            }
            y += 3;
            text(c, "Bâtiments du royaume", 3, y + 4, 4.6f, Color.WHITE, true);
            y += 7;
            JSONArray buildings = arr("buildings");
            for (int i = 0; i < buildings.length(); i++) {
                JSONObject b = buildings.optJSONObject(i);
                if (b == null) continue;
                card(c, 3, y, 94, 15, 0xFF245C40);
                text(c, b.optString("name") + "  •  Niv. " + b.optInt("level"), 6, y + 6, 4.2f, Color.WHITE, true);
                text(c, b.optString("desc"), 6, y + 11.5f, 3.4f, 0xFFC8E6C9, false);
                if (b.optInt("level") < 5) {
                    final String id = b.optString("id");
                    button(c, 72, y + 3.5f, 23, 8, "⬆ " + b.optInt("cost") + "🪙", 0xFF43A047,
                            () -> command("building_upgrade", extra("id", id), true));
                }
                y += 17;
            }
            JSONObject counters = state.optJSONObject("counters");
            JSONObject stats = state.optJSONObject("stats");
            if (counters != null && stats != null) {
                textCenter(c, counters.optInt("species") + " espèces • " + counters.optInt("elements")
                                + " éléments • " + stats.optInt("species_owned") + " espèces chez toi • "
                                + stats.optInt("hatched") + " éclosions",
                        50, y + 5, 3.5f, 0xFFB9F6CA, false);
                y += 9;
            }
            return y;
        }

        private List<JSONObject> filteredDragons() {
            List<JSONObject> list = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            String q = searchQuery.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d == null) continue;
                if (favOnly && !d.optBoolean("fav")) continue;
                if (!q.isEmpty() && !d.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !speciesOf(d.optString("species")).optString("name")
                                .toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(d);
            }
            Collections.sort(list, (a, b) -> {
                switch (sortMode) {
                    case 1: return Integer.compare(b.optInt("level"), a.optInt("level"));
                    case 2: return Integer.compare(b.optInt("rarity"), a.optInt("rarity"));
                    case 3: return a.optString("name").compareToIgnoreCase(b.optString("name"));
                    default: return Integer.compare(b.optInt("power"), a.optInt("power"));
                }
            });
            return list;
        }

        private float drawDragons(Canvas c, float y) {
            button(c, 3, y, 45, 9, "🥚 Élevage / Nurserie", 0xFFAD1457,
                    () -> { screen = SCR_BREED; scroll = 0; invalidate(); });
            button(c, 52, y, 45, 9, "📖 Index des 1000 espèces", 0xFF3949AB,
                    () -> { screen = SCR_INDEX; scroll = 0; invalidate(); });
            y += 12;
            String[] sorts = {"Puissance", "Niveau", "Rareté", "Nom"};
            button(c, 3, y, 30, 9, "🔍 " + (searchQuery.isEmpty() ? "Chercher" : searchQuery), 0xFF00897B,
                    () -> textDialog("Chercher un dragon", searchQuery, v -> { searchQuery = v; scroll = 0; invalidate(); }));
            button(c, 35, y, 30, 9, "Tri : " + sorts[sortMode], 0xFF5E35B1,
                    () -> { sortMode = (sortMode + 1) % 4; invalidate(); });
            button(c, 67, y, 30, 9, favOnly ? "⭐ Favoris" : "☆ Tous", 0xFFAD1457,
                    () -> { favOnly = !favOnly; scroll = 0; invalidate(); });
            y += 12;
            List<JSONObject> list = filteredDragons();
            text(c, list.size() + " dragon(s) — touche une carte", 3, y + 4, 4, 0xFFB9F6CA, false);
            y += 7;
            for (int i = 0; i < list.size(); i++) {
                JSONObject d = list.get(i);
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 30;
                boolean selected = d.optInt("id") == selectedDragon;
                card(c, x, y, 46, 28, selected ? 0xFF2E7D32 : 0xFF245C40);
                JSONObject sp = speciesOf(d.optString("species"));
                drawDragonEx(c, x + 23, y + 13, 10, sp, d.optInt("stage"), false, d);
                textCenter(c, (d.optBoolean("fav") ? "⭐ " : "") + d.optString("name"),
                        x + 23, y + 24.5f, 4, Color.WHITE, true);
                textCenter(c, elementName(d.optInt("element")) + " • Niv." + d.optInt("level")
                                + " • " + sp.optString("rarity_name"),
                        x + 23, y + 28 - 0.5f, 3.1f, 0xFFC8E6C9, false);
                textCenter(c, trunc("👑 " + d.optString("main_title"), 24), x + 23, y + 8.5f, 3.1f, 0xFFFFD166, true);
                String badge = (d.optBoolean("shiny") ? "✨SHINY " : "")
                        + (d.optInt("form") > 0 ? formLabel(d.optInt("form")) + " " : "")
                        + (d.optBoolean("companion") ? "🧭" : "");
                if (!badge.isEmpty())
                    textCenter(c, badge, x + 23, y + 5, 3.2f, 0xFFFFE58A, true);
                final int id = d.optInt("id");
                touch(x, y, 46, 28, () -> { selectedDragon = id; invalidate(); });
                if (i == list.size() - 1) y += 30;
            }
            if (list.isEmpty()) { textCenter(c, "Aucun dragon trouvé", 50, y + 8, 4.5f, Color.WHITE, false); y += 14; }
            y += 3;
            JSONObject d = dragonById(selectedDragon);
            if (d != null) {
                JSONObject sp = speciesOf(d.optString("species"));
                card(c, 3, y, 94, 72, 0xFF1B4D3E);
                drawDragonEx(c, 20, y + 17, 13, sp, d.optInt("stage"), false, d);
                text(c, d.optString("name"), 36, y + 8, 5.4f, Color.WHITE, true);
                text(c, sp.optString("name") + " • " + elementName(d.optInt("element"))
                        + (sp.optInt("element2") >= 0 ? " + " + elementName(sp.optInt("element2")) : "")
                        + " • " + sp.optString("rarity_name"), 36, y + 14, 3.7f, 0xFFC8E6C9, false);
                String[] stages = {"Bébé", "Jeune", "Adulte"};
                text(c, stages[Math.min(2, d.optInt("stage"))] + " • Niveau " + d.optInt("level")
                        + " • Puissance " + d.optInt("power"), 36, y + 19.5f, 3.9f, Color.WHITE, false);
                text(c, "PV " + sp.optInt("hp") + "  ATQ " + sp.optInt("atk")
                        + "  DÉF " + sp.optInt("def") + "  VIT " + sp.optInt("spd"),
                        36, y + 25, 3.7f, 0xFFFFE58A, false);
                text(c, d.optInt("habitat") >= 0
                        ? "Habitat : " + elementName(d.optInt("habitat")) : "Dans la réserve",
                        36, y + 30.5f, 3.7f, 0xFFB9F6CA, false);
                int stars = d.optInt("stars");
                text(c, "★".repeat(Math.max(0, Math.min(10, stars))) + (stars == 0 ? "☆" : "")
                                + "  Rang " + Math.max(1, d.optInt("rank", 1))
                                + "  Grade " + Math.max(1, d.optInt("grade", 1))
                                + (d.optBoolean("shiny") ? "  ✨ SHINY" : "")
                                + (d.optInt("form") > 0 ? "  " + formLabel(d.optInt("form")) : ""),
                        6, y + 37, 3.8f, 0xFFFFE58A, true);
                long frags = Math.max(d.optLong("fragments_species"), fragSpecies(sp.optString("id")));
                text(c, (d.optBoolean("companion") ? "🧭 Compagnon d'exploration  •  " : "")
                                + "🧩 Fragments espèce : " + frags + "/" + sp.optInt("fragment_cost")
                                + "  (universels : " + fragUniversal() + ")",
                        6, y + 42.5f, 3.6f, 0xFFB9F6CA, false);
                titleBadges(c, d, 6, y + 44, 88, 4);
                text(c, trunc(titlesText(d, 8) + " • échange +" + d.optInt("title_trade_bonus") + "% • puissance +" + d.optInt("title_power_bonus") + "%", 64),
                        6, y + 54, 3.3f, 0xFFFFD166, false);
                text(c, "Force " + d.optInt("force") + " • Endurance " + d.optInt("endurance") + " • Rôle " + d.optString("role")
                        + " • Position " + d.optInt("formation") + " • Lien " + d.optInt("bond") + " • Talent " + d.optInt("talent_level"),
                        6, y + 59, 3.4f, 0xFFC8E6C9, false);
                bar(c, 36, y + 33.5f, 56, 3, d.optInt("xp_next") == 0 ? 0
                        : d.optInt("xp") / (float) d.optInt("xp_next"), 0xFF69F0AE);
                final int id = d.optInt("id");
                float by = y + 62;
                button(c, 4, by, 22, 8, "🍖 " + d.optInt("feed_cost"), 0xFFEF6C00,
                        () -> command("feed", extra("dragon_id", id), true));
                button(c, 27.5f, by, 22, 8, d.optInt("stage") >= 2 ? "Adulte" : "✨ Évoluer", 0xFF8E24AA,
                        () -> command("evolve", extra("dragon_id", id), true));
                button(c, 51, by, 22, 8, "✏️ Nom", 0xFF00897B,
                        () -> textDialog("Nouveau nom", d.optString("name"),
                                v -> command("rename", extra("dragon_id", id, "name", v), true)));
                button(c, 74.5f, by, 22, 8, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori", 0xFFAD1457,
                        () -> command("favorite", extra("dragon_id", id), true));
                y += 75;
                button(c, 3, y, 18, 9, "🎯 Rôle", 0xFF3949AB, () -> command("set_role", extra("dragon_id", id), true));
                button(c, 22, y, 18, 9, "♟️ Position", 0xFF00897B, () -> command("set_formation", extra("dragon_id", id), true));
                button(c, 41, y, 18, 9, "💪 Endurance", 0xFFEF6C00, () -> command("train_endurance", extra("dragon_id", id), true));
                button(c, 60, y, 18, 9, "🌟 Talent", 0xFF8E24AA, () -> command("talent_up", extra("dragon_id", id), true));
                button(c, 79, y, 18, 9, "🎒 Équiper", 0xFFAD1457, () -> command("equip_item", extra("dragon_id", id), true));
                y += 12;
                button(c, 3, y, 30, 9, "🏠 Habitat élément", 0xFF43A047,
                        () -> command("house", extra("dragon_id", id, "element", d.optInt("element")), true));
                button(c, 35, y, 30, 9, "🧭 Expédition", 0xFF3949AB, () -> {
                    screen = SCR_MORE; scroll = 0; invalidate();
                });
                button(c, 67, y, 30, 9, "🕊️ Libérer", 0xFF546E7A,
                        () -> confirmDialog("Libérer " + d.optString("name") + " ?",
                                "Il repartira en liberté contre de l'or. Irréversible.",
                                () -> command("release", extra("dragon_id", id), true)));
                y += 13;
                text(c, "🌟 Évolution du dragon", 3, y + 4, 4.4f, Color.WHITE, true);
                y += 7;
                button(c, 3, y, 18, 9, "★ Fusion", 0xFFEF6C00,
                        () -> confirmDialog("Fusion d'étoiles ?",
                                "Fusionner un doublon de la même espèce pour gagner une étoile ?",
                                () -> command("fusion", extra("dragon_id", id), true)));
                button(c, 22, y, 18, 9, "⬆ Rang", 0xFF3949AB,
                        () -> command("rank_up", extra("dragon_id", id), true));
                button(c, 41, y, 18, 9, "⬆ Grade", 0xFF00897B,
                        () -> command("grade_up", extra("dragon_id", id), true));
                button(c, 60, y, 18, 9, "🎨 Style", 0xFF8E24AA,
                        () -> command("customize", extra("dragon_id", id), true));
                button(c, 79, y, 18, 9, d.optBoolean("companion") ? "🧭 Suivi ✓" : "🧭 Suivre", 0xFF43A047,
                        () -> command("companion", extra("dragon_id", id), true));
                y += 12;
                text(c, "Éveil de forme :", 3, y + 5, 4, 0xFFC8E6C9, true);
                String[] formNames = {"Forme X", "Forme Y", "Forme Z"};
                int[] formColors = {0xFF0288D1, 0xFF8E24AA, 0xFFEF6C00};
                for (int f = 1; f <= 3; f++) {
                    final int form = f;
                    button(c, 32 + (f - 1) * 22, y, 20, 9,
                            (d.optInt("form") == f ? "✓ " : "") + formNames[f - 1], formColors[f - 1],
                            () -> command("form_awaken", extra("dragon_id", id, "form", form), true));
                }
                y += 13;
            }
            return y;
        }

        // ---------------------------------------------------------- Index
        private List<JSONObject> filteredSpecies() {
            JSONArray cat = arr("catalog");
            JSONObject stats = state.optJSONObject("stats");
            String key = indexQuery + "|" + indexElement + "|" + indexRarity + "|" + indexOwned + "|" + indexTitle
                    + "|" + cat.length() + "|" + arr("dragons").length()
                    + "|" + (stats == null ? 0 : stats.optInt("species_owned"));
            if (indexCache != null && key.equals(indexCacheKey)) return indexCache;
            Set<String> owned = new HashSet<>();
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < dragons.length(); i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d != null) owned.add(d.optString("species"));
            }
            String q = indexQuery.toLowerCase(Locale.FRANCE);
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < cat.length(); i++) {
                JSONObject sp = cat.optJSONObject(i);
                if (sp == null) continue;
                if (indexElement >= 0 && sp.optInt("element") != indexElement
                        && sp.optInt("element2", -1) != indexElement) continue;
                if (indexRarity >= 0 && sp.optInt("rarity") != indexRarity) continue;
                boolean isOwned = owned.contains(sp.optString("id"));
                if (indexOwned == 1 && !isOwned) continue;
                if (indexOwned == 2 && isOwned) continue;
                if (!indexTitle.isEmpty()) {
                    boolean hasTitle = false; JSONArray tt = sp.optJSONArray("titles");
                    if (tt != null) for (int ti = 0; ti < tt.length(); ti++) { JSONObject t = tt.optJSONObject(ti);
                        if (t != null && indexTitle.equals(t.optString("label"))) hasTitle = true; }
                    if (!hasTitle) continue;
                }
                if (!q.isEmpty() && !sp.optString("name").toLowerCase(Locale.FRANCE).contains(q)
                        && !sp.optString("id").toLowerCase(Locale.FRANCE).contains(q)
                        && !titlesText(sp, 8).toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(sp);
            }
            indexCache = list;
            indexCacheKey = key;
            return list;
        }

        private float drawIndex(Canvas c, float y) {
            text(c, "📖 Index des espèces", 3, y + 5, 5.2f, Color.WHITE, true);
            JSONObject stats = state.optJSONObject("stats");
            text(c, (stats == null ? 0 : stats.optInt("discovered_species")) + " découvertes • "
                            + (stats == null ? 0 : stats.optInt("species_owned")) + " possédées / "
                            + arr("catalog").length(),
                    48, y + 5, 3.6f, 0xFFB9F6CA, false);
            y += 8;
            button(c, 3, y, 30, 9, "🔍 " + (indexQuery.isEmpty() ? "Chercher" : indexQuery), 0xFF00897B,
                    () -> textDialog("Chercher une espèce", indexQuery,
                            v -> { indexQuery = v; indexPage = 0; scroll = 0; invalidate(); }));
            button(c, 35, y, 30, 9, indexElement < 0 ? "Élément : tous"
                            : "Élément : " + elementName(indexElement), 0xFF5E35B1,
                    () -> { int maxEl = Math.max(0, arr("elements").length() - 1);
                            indexElement = indexElement >= maxEl ? -1 : indexElement + 1;
                            indexPage = 0; invalidate(); });
            String rarityLabel = "Rareté : toutes";
            if (indexRarity >= 0) {
                rarityLabel = "Rareté " + indexRarity;
                JSONArray cat = arr("catalog");
                for (int i = 0; i < cat.length(); i++) {
                    JSONObject sp = cat.optJSONObject(i);
                    if (sp != null && sp.optInt("rarity") == indexRarity) {
                        rarityLabel = sp.optString("rarity_name", rarityLabel);
                        break;
                    }
                }
            }
            final String rl = rarityLabel;
            button(c, 67, y, 30, 9, rl, 0xFFAD1457,
                    () -> { indexRarity = indexRarity >= maxRarity ? -1 : indexRarity + 1; indexPage = 0; invalidate(); });
            y += 11;
            String[] ownedLabels = {"Toutes", "✓ Possédées", "Manquantes"};
            button(c, 3, y, 30, 9, ownedLabels[indexOwned], 0xFF3949AB,
                    () -> { indexOwned = (indexOwned + 1) % 3; indexPage = 0; invalidate(); });
            List<JSONObject> list = filteredSpecies();
            int pages = Math.max(1, (list.size() + 11) / 12);
            if (indexPage >= pages) indexPage = pages - 1;
            if (indexPage < 0) indexPage = 0;
            button(c, 35, y, 30, 9, "👑 " + (indexTitle.isEmpty() ? "Titre : tous" : indexTitle), 0xFF6A1B9A,
                    () -> { String[] cycle = {"", "Exclusif", "Événement", "Donjon", "Guilde", "Saison", "Collector", "Légendaire", "Mythique", "Tank", "Endurant", "Shiny"};
                            int cur = 0; for (int i = 0; i < cycle.length; i++) if (cycle[i].equals(indexTitle)) cur = i;
                            indexTitle = cycle[(cur + 1) % cycle.length]; indexPage = 0; invalidate(); });
            button(c, 67, y, 30, 9, "👑 Guide des titres", 0xFFAD1457,
                    () -> { screen = SCR_TITLES; scroll = 0; invalidate(); });
            y += 11;
            button(c, 35, y, 14, 9, "◀ Préc.", 0xFF546E7A,
                    () -> { if (indexPage > 0) { indexPage--; scroll = 0; } invalidate(); });
            textCenter(c, "Page " + (indexPage + 1) + "/" + pages + " • " + list.size(), 66, y + 6, 3.8f, Color.WHITE, true);
            button(c, 83, y, 14, 9, "Suiv. ▶", 0xFF546E7A,
                    () -> { if (indexPage < pages - 1) { indexPage++; scroll = 0; } invalidate(); });
            y += 12;
            int from = indexPage * 12;
            int to = Math.min(list.size(), from + 12);
            if (list.isEmpty()) {
                textCenter(c, "Aucune espèce ne correspond aux filtres", 50, y + 8, 4.2f, Color.WHITE, false);
                y += 14;
            }
            for (int i = from; i < to; i++) {
                JSONObject sp = list.get(i);
                int slot = i - from;
                float x = 3 + (slot % 3) * 32;
                if (slot % 3 == 0 && slot > 0) y += 36;
                JSONObject owned = ownedDragonForSpecies(sp.optString("id"));
                boolean selected = sp.optString("id").equals(selectedSpecies);
                card(c, x, y, 30, 34, rarityColor(sp.optInt("rarity")));
                card(c, x + 0.8f, y + 0.8f, 28.4f, 32.4f, selected ? 0xFF2E7D32 : 0xFF173F2C);
                if (sp.optBoolean("exclusive")) card(c, x + 1.6f, y + 1.6f, 26.8f, 30.8f, 0xFF3E2723);
                drawDragonEx(c, x + 15, y + 13, 9.5f, sp, 2, false, owned);
                if (owned != null && owned.optBoolean("shiny"))
                    textCenter(c, "✨ SHINY", x + 15, y + 5, 3.1f, 0xFFFFE58A, true);
                else
                    textCenter(c, trunc("👑 " + sp.optString("main_title"), 18), x + 15, y + 5, 3f, 0xFFFFD166, true);
                textCenter(c, trunc(sp.optString("name"), 16), x + 15, y + 24, 3.7f, Color.WHITE, true);
                textCenter(c, elementName(sp.optInt("element"))
                                + (sp.optInt("element2", -1) >= 0 ? "+" + elementName(sp.optInt("element2")) : "")
                                + " • " + sp.optString("rarity_name"),
                        x + 15, y + 28, 3f, 0xFFC8E6C9, false);
                textCenter(c, (owned != null ? "✓ " : "") + "Total " + sp.optInt("total")
                                + " • 🧩 " + fragSpecies(sp.optString("id")) + "/" + sp.optInt("fragment_cost"),
                        x + 15, y + 32, 3f, 0xFFFFE58A, false);
                final String sid = sp.optString("id");
                touch(x, y, 30, 34, () -> { selectedSpecies = sid; invalidate(); });
                if (slot == to - from - 1) y += 36;
            }
            y += 2;
            button(c, 20, y, 28, 9, "◀ Page précédente", 0xFF546E7A,
                    () -> { if (indexPage > 0) { indexPage--; scroll = 0; } invalidate(); });
            button(c, 52, y, 28, 9, "Page suivante ▶", 0xFF546E7A,
                    () -> { if (indexPage < pages - 1) { indexPage++; scroll = 0; } invalidate(); });
            y += 13;
            JSONObject sp = selectedSpecies.isEmpty() ? null : speciesOf(selectedSpecies);
            if (sp != null && sp.has("id")) {
                JSONObject owned = ownedDragonForSpecies(sp.optString("id"));
                card(c, 3, y, 94, 62, 0xFF1B4D3E);
                card(c, 3, y, 94, 3, rarityColor(sp.optInt("rarity")));
                drawDragonEx(c, 19, y + 18, 13, sp, 2, false, owned);
                text(c, sp.optString("name") + (sp.optBoolean("exclusive") ? " ⭐" : "")
                                + (owned != null && owned.optBoolean("shiny") ? " ✨" : ""),
                        35, y + 9, 5.2f, Color.WHITE, true);
                text(c, elementName(sp.optInt("element"))
                                + (sp.optInt("element2", -1) >= 0 ? " + " + elementName(sp.optInt("element2")) : "")
                                + " • " + sp.optString("rarity_name")
                                + (sp.optString("form_symbol").isEmpty() ? "" : " • " + sp.optString("form_symbol")),
                        35, y + 15, 3.8f, 0xFFC8E6C9, false);
                text(c, "PV " + sp.optInt("hp") + "  ATQ " + sp.optInt("atk") + "  DÉF " + sp.optInt("def")
                                + "  VIT " + sp.optInt("spd") + "  Total " + sp.optInt("total"),
                        35, y + 21, 3.8f, 0xFFFFE58A, true);
                text(c, "ATQ spé. " + sp.optInt("sp_atk") + "  DÉF spé. " + sp.optInt("sp_def")
                                + "  Préc. " + sp.optInt("acc") + "  Esquive " + sp.optInt("eva")
                                + "  Crit. " + sp.optInt("crit"),
                        35, y + 26.5f, 3.6f, Color.WHITE, false);
                text(c, "Taille " + sp.optDouble("height") + " m • Poids " + sp.optDouble("weight") + " kg"
                                + (owned != null ? " • ✓ Dans ton royaume" : " • Pas encore possédé"),
                        35, y + 32, 3.6f, 0xFFB9F6CA, false);
                String evo = sp.optString("evolution");
                JSONObject evoSp = speciesOf(evo);
                if (evoSp.has("name")) evo = evoSp.optString("name");
                titleBadges(c, sp, 6, y + 35, 88, 4);
                text(c, trunc("Titres : " + titlesText(sp, 8) + " • " + sp.optString("exclusivity_type") + " • " + sp.optString("exclusivity_source"), 64), 6, y + 44, 3.3f, 0xFFFFD166, false);
                text(c, trunc("Origine : " + sp.optString("origin"), 56), 6, y + 39, 3.6f, Color.WHITE, false);
                text(c, trunc("Talent : " + sp.optString("talent"), 56), 6, y + 44.5f, 3.6f, Color.WHITE, false);
                text(c, trunc("Faiblesse : " + sp.optString("weakness") + "   Évolution : " + evo, 56),
                        6, y + 50, 3.6f, Color.WHITE, false);
                final String sid = sp.optString("id");
                button(c, 15, y + 53, 70, 8, "🧩 Invoquer avec fragments ("
                                + fragSpecies(sid) + "+" + fragUniversal() + " / " + sp.optInt("fragment_cost") + ")",
                        0xFF8E24AA, () -> command("summon_species", extra("species", sid), true));
                y += 66;
            }
            return y;
        }

        // ---------------------------------------------------------- Îles
        private float drawIslands(Canvas c, float y) {
            text(c, "🏝️ Tes îles", 3, y + 5, 5.2f, Color.WHITE, true);
            button(c, 55, y, 20, 8, "🗺️ Archipel", 0xFF00897B, () -> { screen = SCR_ARCHIPEL; archipelMode = 0; scroll = 0; invalidate(); });
            button(c, 77, y, 20, 8, "🏝️ Vue île", 0xFF43A047, () -> { screen = SCR_ARCHIPEL; archipelMode = 1; scroll = 0; invalidate(); });
            y += 11;
            JSONArray islands = arr("islands");
            List<JSONObject> shown = new ArrayList<>();
            int unownedShown = 0;
            for (int i = 0; i < islands.length(); i++) {
                JSONObject isl = islands.optJSONObject(i);
                if (isl == null) continue;
                if (isl.optBoolean("owned")) shown.add(isl);
                else if (unownedShown < 3) { shown.add(isl); unownedShown++; }
            }
            int cur = state.optInt("current_island");
            for (JSONObject isl : shown) {
                boolean owned = isl.optBoolean("owned");
                boolean isCur = isl.optInt("id") == cur;
                card(c, 3, y, 94, 17, isCur ? 0xFF2E7D32 : owned ? 0xFF245C40 : 0xFF37474F);
                text(c, (owned ? "🏝️ " : "🔒 ") + trunc(isl.optString("name"), 24)
                                + (isCur ? "  (actuelle)" : ""), 6, y + 6.5f, 4.3f, Color.WHITE, true);
                text(c, trunc(isl.optString("theme"), 22) + " • Niv. " + isl.optInt("level")
                                + " • Taille " + isl.optInt("size")
                                + " • " + (isl.optJSONArray("placements") == null ? 0
                                        : isl.optJSONArray("placements").length()) + " éléments",
                        6, y + 12.5f, 3.5f, 0xFFC8E6C9, false);
                final int islandId = isl.optInt("id");
                final String islandName = isl.optString("name");
                if (!owned) {
                    button(c, 66, y + 4, 28, 9, "Acheter " + isl.optLong("cost") + "🪙", 0xFFEF6C00,
                            () -> confirmDialog("Acheter " + islandName + " ?",
                                    "Pour " + isl.optLong("cost") + " or.",
                                    () -> command("buy_island", extra("island_id", islandId), true)));
                } else {
                    if (!isCur) button(c, 50, y + 4, 15, 9, "Aller", 0xFF43A047,
                            () -> { command("select_island", extra("island_id", islandId), true);
                                    selectedPlacementUid = -1; });
                    button(c, 66, y + 4, 14, 9, "⬆ Grandir", 0xFF3949AB,
                            () -> command("expand_island", extra("island_id", islandId), true));
                    button(c, 81, y + 4, 14, 9, "✏️ Nom", 0xFF00897B,
                            () -> textDialog("Nom de l'île", islandName,
                                    v -> command("rename_island",
                                            extra("island_id", islandId, "name", v), true)));
                }
                y += 19;
            }
            JSONObject isl = currentIsland();
            if (isl == null) return y;
            final int islandId = isl.optInt("id");
            text(c, "🗺️ " + isl.optString("name") + " — touche un élément, puis une case vide pour le déplacer",
                    3, y + 5, 4.1f, Color.WHITE, true);
            y += 8;
            if (!decorSelected.isEmpty())
                text(c, "Placement en cours : " + decorEmoji(decorSelected) + " " + decorName(decorSelected)
                        + " — touche une case vide", 3, y + 4, 3.8f, 0xFFFFE58A, true);
            y += 6;
            Map<String, JSONObject> byCell = new HashMap<>();
            JSONArray placements = isl.optJSONArray("placements");
            if (placements != null) for (int i = 0; i < placements.length(); i++) {
                JSONObject pl = placements.optJSONObject(i);
                if (pl != null) byCell.put(pl.optInt("x") + "," + pl.optInt("y"), pl);
            }
            float cellW = 94f / 8f, cellH = 11f;
            int themeHue = Math.abs(isl.optString("theme").hashCode()) % 360;
            for (int gy = 0; gy < 6; gy++) {
                for (int gx = 0; gx < 8; gx++) {
                    float x = 3 + gx * cellW;
                    float cy = y + gy * cellH;
                    JSONObject pl = byCell.get(gx + "," + gy);
                    boolean selected = pl != null && pl.optInt("uid") == selectedPlacementUid;
                    int ground = shiftHue(0xFF43A047, themeHue - 120, 0.8f,
                            ((gx + gy) % 2 == 0) ? 0.85f : 1f);
                    if (selected) card(c, x - 0.4f, cy - 0.4f, cellW + 0.8f, cellH + 0.8f, 0xFFFFD54F);
                    card(c, x + 0.3f, cy + 0.3f, cellW - 0.6f, cellH - 0.6f, ground);
                    if (pl != null) {
                        String kind = pl.optString("kind");
                        String item = pl.optString("item");
                        String icon = "dragon".equals(kind) ? "🐉"
                                : "habitat".equals(kind) ? "🏠" : decorEmoji(item);
                        textCenter(c, icon, x + cellW / 2f, cy + 6.2f, 5.2f, Color.WHITE, true);
                        textCenter(c, trunc(pl.optString("label", decorName(item)), 9),
                                x + cellW / 2f, cy + 10.2f, 2.7f, Color.WHITE, false);
                    }
                    final int fx = gx, fy = gy;
                    final JSONObject fpl = pl;
                    touch(x, cy, cellW, cellH, () -> {
                        if (fpl != null) {
                            selectedPlacementUid = fpl.optInt("uid");
                            decorSelected = "";
                        } else if (selectedPlacementUid >= 0) {
                            command("move_item", extra("island_id", islandId,
                                    "uid", selectedPlacementUid, "x", fx, "y", fy), true);
                        } else if (!decorSelected.isEmpty()) {
                            command("place_item", extra("island_id", islandId, "kind", "decor",
                                    "item", decorSelected, "x", fx, "y", fy), true);
                        }
                        invalidate();
                    });
                }
            }
            y += 6 * cellH + 3;
            if (selectedPlacementUid >= 0) {
                button(c, 3, y, 94, 10, "🚪 Entrer dans ce bâtiment / décor (hasard, PNJ, coffre, mini-jeu)", 0xFF8E24AA,
                        () -> command("enter_place", extra("island_id", islandId, "uid", selectedPlacementUid), true));
                y += 13;
                button(c, 3, y, 45, 9, "📦 Ranger l'élément choisi", 0xFF546E7A,
                        () -> { command("store_item", extra("island_id", islandId,
                                "uid", selectedPlacementUid), true);
                                selectedPlacementUid = -1; });
                button(c, 52, y, 45, 9, "✖ Désélectionner", 0xFF37474F,
                        () -> { selectedPlacementUid = -1; invalidate(); });
                y += 12;
            }
            text(c, "🎨 Décors fonctionnels (chacun s'ouvre : intérieur + effet)", 3, y + 5, 4.6f, Color.WHITE, true);
            y += 9;
            JSONObject inventory = state.optJSONObject("decor_inventory");
            JSONArray decorCatalog = arr("decor_catalog");
            int decorCount = decorCatalog.length() > 0 ? decorCatalog.length() : DECOR_IDS.length;
            for (int i = 0; i < decorCount; i++) {
                JSONObject decorInfo = decorCatalog.length() > 0 ? decorCatalog.optJSONObject(i) : null;
                String decor = decorInfo == null ? DECOR_IDS[i] : decorInfo.optString("id");
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 16;
                int stock = inventory == null ? 0 : inventory.optInt(decor);
                card(c, x, y, 46, 14.5f, decor.equals(decorSelected) ? 0xFF2E7D32 : 0xFF245C40);
                text(c, decorEmoji(decor) + " " + trunc(decorName(decor), 18) + "  •  stock " + stock,
                        x + 3, y + 5.5f, 3.9f, Color.WHITE, true);
                if (decorInfo != null) text(c, trunc(decorInfo.optString("function") + " • " + decorInfo.optInt("cost") + "🪙", 30),
                        x + 3, y + 9, 3f, 0xFFC8E6C9, false);
                button(c, x + 2, y + 7.5f, 20, 6.5f, "🪙 Acheter", 0xFFEF6C00,
                        () -> command("buy_decor", extra("decor", decor), true));
                button(c, x + 24, y + 7.5f, 20, 6.5f, stock > 0 ? "📍 Placer" : "Stock 0",
                        stock > 0 ? 0xFF43A047 : 0xFF546E7A,
                        () -> { decorSelected = decor; selectedPlacementUid = -1; scroll = 0; invalidate(); });
                if (i == decorCount - 1) y += 16;
            }
            return y + 3;
        }

        // ---------------------------------------------------------- Explorer
        private float exploreZoneY = 0, exploreZoneH = 70;
        private boolean joyActive = false;
        private float joyDx = 0, joyDy = 0, faceDir = 1;
        private long lastExploreSend = 0;
        private final float[][] companionPos = new float[3][2];
        private boolean companionInit = false;

        private float drawExplore(Canvas c, float y) {
            JSONObject isl = currentIsland();
            JSONObject av = state.optJSONObject("avatar");
            if (!avatarInit) syncAvatarFromState();
            text(c, "🧭 Explorer " + (isl == null ? "" : isl.optString("name")), 3, y + 5, 5.2f, Color.WHITE, true);
            text(c, "Pas : " + (av == null ? 0 : av.optLong("steps"))
                            + " • Captures : " + (state.optJSONObject("stats") == null ? 0
                                    : state.optJSONObject("stats").optInt("captures")),
                    58, y + 5, 3.7f, 0xFFB9F6CA, false);
            y += 8;
            float viewportH = getHeight() / u();
            exploreZoneY = y;
            exploreZoneH = Math.max(56f, viewportH - 17 - 13 - y - 6);
            int seed = isl == null ? 7 : isl.optInt("seed", isl.optInt("id") + 7);
            int themeHue = Math.abs((isl == null ? "" : isl.optString("theme")).hashCode()) % 360;
            // Ciel + sol procédural selon le thème de l'île.
            card(c, 3, y, 94, exploreZoneH, shiftHue(0xFF81D4FA, themeHue - 200, 0.7f, 1f));
            paint.setColor(shiftHue(0xFF66BB6A, themeHue - 120, 0.85f, 1f));
            c.drawOval(new RectF(-10 * u(), (y + exploreZoneH * 0.25f) * u(),
                    110 * u(), (y + exploreZoneH * 1.25f) * u()), paint);
            paint.setColor(shiftHue(0xFF43A047, themeHue - 120, 0.85f, 0.9f));
            c.drawOval(new RectF(8 * u(), (y + exploreZoneH * 0.45f) * u(),
                    92 * u(), (y + exploreZoneH * 1.1f) * u()), paint);
            // Décor naturel déterministe (même île = même paysage).
            long rng = seed * 2654435761L + 97;
            String[] nature = {"🌳", "🌲", "🌸", "🪨", "🌿", "🍄", "🌼"};
            for (int i = 0; i < 26; i++) {
                rng = rng * 6364136223846793005L + 1442695040888963407L;
                float px = 6 + ((rng >>> 33) % 8800) / 100f;
                rng = rng * 6364136223846793005L + 1442695040888963407L;
                float py = y + 8 + ((rng >>> 33) % 1000) / 1000f * (exploreZoneH - 14);
                textCenter(c, nature[i % nature.length], px, py, 4.2f, Color.WHITE, false);
            }
            // Éléments placés sur l'île.
            if (isl != null) {
                JSONArray placements = isl.optJSONArray("placements");
                if (placements != null) for (int i = 0; i < placements.length(); i++) {
                    JSONObject pl = placements.optJSONObject(i);
                    if (pl == null) continue;
                    float px = 9 + pl.optInt("x") * 11.4f;
                    float py = y + 10 + pl.optInt("y") / 5f * (exploreZoneH - 18);
                    String icon = "dragon".equals(pl.optString("kind")) ? "🐉"
                            : "habitat".equals(pl.optString("kind")) ? "🏠"
                            : decorEmoji(pl.optString("item"));
                    textCenter(c, icon, px, py, 6f, Color.WHITE, true);
                }
            }
            // Dragons sauvages décoratifs déterministes.
            JSONArray cat = arr("catalog");
            if (cat.length() > 0) {
                for (int i = 0; i < 3; i++) {
                    int idx = Math.abs(seed * 31 + i * 337 + 13) % cat.length();
                    JSONObject sp = cat.optJSONObject(idx);
                    float px = 18 + ((seed * (i + 5) * 37) % 64);
                    float py = y + 14 + ((seed * (i + 3) * 53) % 40) / 40f * (exploreZoneH - 30);
                    drawDragon(c, px, py, 7, sp, 2, i % 2 == 1);
                }
            }
            float avatarScreenX = 5 + avatarLocalX / 100f * 90f;
            float avatarScreenY = y + 8 + avatarLocalY / 100f * (exploreZoneH - 14);
            // Compagnons qui suivent.
            List<JSONObject> companions = new ArrayList<>();
            JSONArray dragons = arr("dragons");
            for (int i = 0; i < dragons.length() && companions.size() < 3; i++) {
                JSONObject d = dragons.optJSONObject(i);
                if (d != null && d.optBoolean("companion")) companions.add(d);
            }
            if (!companionInit) {
                for (int i = 0; i < 3; i++) {
                    companionPos[i][0] = avatarScreenX;
                    companionPos[i][1] = avatarScreenY;
                }
                companionInit = true;
            }
            for (int i = 0; i < companions.size(); i++) {
                JSONObject d = companions.get(i);
                float targetX = avatarScreenX - faceDir * (11 + i * 9);
                float targetY = avatarScreenY + 3 + (i % 2) * 5;
                companionPos[i][0] += (targetX - companionPos[i][0]) * 0.14f;
                companionPos[i][1] += (targetY - companionPos[i][1]) * 0.14f;
                drawDragonEx(c, companionPos[i][0], companionPos[i][1], 8,
                        speciesOf(d.optString("species")), d.optInt("stage"), faceDir < 0, d);
            }
            // Dresseurs simulés visibles sur l'île.
            JSONArray bots = arr("bots");
            for (int i = 0; i < Math.min(7, bots.length()); i++) {
                JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                float bx = 6 + (float) b.optDouble("x", 50) * 0.88f;
                float by = y + 10 + (float) b.optDouble("y", 50) / 100f * (exploreZoneH - 18);
                paint.setColor(0x44000000); c.drawOval(new RectF((bx - 3) * u(), (by + 3.5f) * u(), (bx + 3) * u(), (by + 5.5f) * u()), paint);
                textCenter(c, "🧑", bx, by + 2, 5.5f, Color.WHITE, true);
                textCenter(c, trunc(b.optString("name") + " Niv." + b.optInt("level"), 16), bx, by + 7.5f, 2.7f, Color.WHITE, true);
            }
            JSONObject worldInfo = state.optJSONObject("world");
            if (worldInfo != null) text(c, worldInfo.optString("day_phase") + " • " + worldInfo.optString("weather") + " • " + worldInfo.optString("season"),
                    4, y + 6, 3.5f, 0xFF102018, true);
            // Avatar.
            paint.setColor(0x55000000);
            c.drawOval(new RectF((avatarScreenX - 4) * u(), (avatarScreenY + 4.5f) * u(),
                    (avatarScreenX + 4) * u(), (avatarScreenY + 7) * u()), paint);
            paint.setColor(0xFF3949AB);
            c.drawRoundRect(new RectF((avatarScreenX - 3.2f) * u(), (avatarScreenY - 1) * u(),
                    (avatarScreenX + 3.2f) * u(), (avatarScreenY + 5.5f) * u()), 2 * u(), 2 * u(), paint);
            paint.setColor(0xFFFFCC80);
            c.drawCircle(avatarScreenX * u(), (avatarScreenY - 4) * u(), 3.4f * u(), paint);
            paint.setColor(0xFF2E7D32);
            c.drawArc(new RectF((avatarScreenX - 3.8f) * u(), (avatarScreenY - 8.2f) * u(),
                    (avatarScreenX + 3.8f) * u(), (avatarScreenY - 2.6f) * u()), 180, 180, true, paint);
            textCenter(c, "🍃", avatarScreenX + 3.4f, avatarScreenY - 7.5f, 3.6f, Color.WHITE, false);
            paint.setColor(0xFF263238);
            c.drawCircle((avatarScreenX + faceDir * 1.3f) * u(), (avatarScreenY - 4) * u(), 0.45f * u(), paint);
            y += exploreZoneH + 3;
            textCenter(c, companions.isEmpty()
                            ? "Joystick en bas à gauche • choisis un compagnon dans Dragons (🧭 Suivre)"
                            : "Joystick en bas à gauche • ✋ Interagir près d'un dragon sauvage",
                    50, y + 4, 3.6f, 0xFFB9F6CA, false);
            return y + 8;
        }

        private void drawExploreOverlay(Canvas c) {
            float hUnits = getHeight() / u();
            JSONObject encounter = state.optJSONObject("encounter");
            if (encounter != null && !encounter.isNull("species")) {
                joyActive = false; joyDx = 0; joyDy = 0;
                paint.setColor(0xAA000000);
                c.drawRect(0, 0, getWidth(), getHeight(), paint);
                float top = hUnits * 0.2f;
                card(c, 6, top, 88, 62, 0xFF1B4D3E);
                JSONObject sp = speciesOf(encounter.optString("species"));
                JSONObject wild = new JSONObject();
                try {
                    wild.put("shiny", encounter.optBoolean("shiny"));
                } catch (Exception ignored) {}
                drawDragonEx(c, 50, top + 18, 14, sp, 2, true, wild);
                textCenter(c, (encounter.optBoolean("monster") ? "👹 Monstre : " : "🐉 Sauvage : ")
                                + encounter.optString("name", sp.optString("name"))
                                + "  Niv. " + encounter.optInt("level")
                                + (encounter.optBoolean("shiny") ? "  ✨ SHINY" : ""),
                        50, top + 33, 4.8f, Color.WHITE, true);
                bar(c, 22, top + 35.5f, 56, 3.5f,
                        encounter.optInt("max_hp") == 0 ? 0
                                : encounter.optInt("hp") / (float) encounter.optInt("max_hp"),
                        0xFFEF5350);
                textCenter(c, "PV " + encounter.optInt("hp") + "/" + encounter.optInt("max_hp")
                                + " • Capture " + Math.round(encounter.optDouble("catch_rate") > 1
                                        ? encounter.optDouble("catch_rate")
                                        : encounter.optDouble("catch_rate") * 100) + " %"
                                + " • 🔮 Orbes : " + state.optLong("orbs"),
                        50, top + 43, 3.9f, 0xFFFFE58A, true);
                button(c, 10, top + 46, 38, 10, "⚔️ Attaquer", 0xFFEF6C00,
                        () -> command("encounter_action", extra("action", "attack"), true));
                button(c, 52, top + 46, 38, 10, "🍖 Nourrir", 0xFF43A047,
                        () -> command("encounter_action", extra("action", "feed"), true));
                button(c, 10, top + 57.5f, 38, 10, "🔮 Lancer une orbe", 0xFF8E24AA,
                        () -> command("encounter_action", extra("action", "orb"), true));
                button(c, 52, top + 57.5f, 38, 10, "🏃 Fuir", 0xFF546E7A,
                        () -> command("encounter_action", extra("action", "flee"), true));
                return;
            }
            // Déplacement local fluide + envoi throttlé au moteur C++.
            if (joyActive && (Math.abs(joyDx) > 0.08f || Math.abs(joyDy) > 0.08f)) {
                avatarLocalX = Math.max(2f, Math.min(98f, avatarLocalX + joyDx * 1.15f));
                avatarLocalY = Math.max(2f, Math.min(98f, avatarLocalY + joyDy * 1.15f));
                if (Math.abs(joyDx) > 0.15f) faceDir = joyDx > 0 ? 1 : -1;
                long now = System.currentTimeMillis();
                if (now - lastExploreSend >= 600) {
                    lastExploreSend = now;
                    command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                }
            }
            float jx = 18, jy = hUnits - 30;
            paint.setColor(0x66000000);
            c.drawCircle(jx * u(), jy * u(), 11.5f * u(), paint);
            paint.setColor(0xFF2E7D32);
            paint.setAlpha(210);
            c.drawCircle(jx * u(), jy * u(), 10.5f * u(), paint);
            paint.setAlpha(255);
            paint.setColor(0xFFA5D6A7);
            c.drawCircle((jx + joyDx * 6.5f) * u(), (jy + joyDy * 6.5f) * u(), 5f * u(), paint);
            textCenter(c, "🕹️", jx + joyDx * 6.5f, jy + joyDy * 6.5f + 1.6f, 4.5f, Color.WHITE, true);
            button(c, 70, hUnits - 38, 27, 12, "✋ Interagir", 0xFFEF6C00,
                    () -> command("explore_interact", null, true));
            button(c, 70, hUnits - 52, 27, 12, "🚪 Entrer lieu", 0xFF8E24AA,
                    () -> command("enter_place", extra("island_id", state.optInt("current_island")), true));
            button(c, 70, hUnits - 66, 27, 12, "🗺️ Vue archipel", 0xFF00897B,
                    () -> { screen = SCR_ARCHIPEL; archipelMode = 0; scroll = 0; invalidate(); });
        }

        private float drawBreed(Canvas c, float y) {
            text(c, "🥚 Nurserie", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONArray eggs = arr("eggs");
            if (eggs.length() == 0) {
                textCenter(c, "Aucun œuf. Reproduis deux dragons jeunes ou adultes !", 50, y + 6, 4, 0xFFC8E6C9, false);
                y += 12;
            }
            for (int i = 0; i < eggs.length(); i++) {
                JSONObject egg = eggs.optJSONObject(i);
                if (egg == null) continue;
                float x = (i % 2 == 0) ? 3 : 51;
                if (i % 2 == 0 && i > 0) y += 30;
                card(c, x, y, 46, 28, 0xFF245C40);
                drawEgg(c, x + 23, y + 11, 9, egg.optInt("element"), egg.optInt("rarity"));
                long readyIn = egg.optLong("ready_in");
                textCenter(c, "Œuf " + elementName(egg.optInt("element")), x + 23, y + 21, 4, Color.WHITE, true);
                final int eggId = egg.optInt("id");
                button(c, x + 5, y + 22.5f, 36, 5.5f,
                        readyIn <= 0 ? "🐣 Faire éclore !" : "⏳ " + fmtTime(readyIn) + " (💎 accélérer)",
                        readyIn <= 0 ? 0xFF43A047 : 0xFFEF6C00,
                        () -> command("egg_hatch", extra("egg_id", eggId, "speedup", readyIn > 0), true));
                if (i == eggs.length() - 1) y += 30;
            }
            y += 4;
            text(c, "💞 Reproduction (100 🪙)", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONObject breed = state.optJSONObject("breed");
            if (breed != null && breed.optInt("a") >= 0) {
                JSONObject a = dragonById(breed.optInt("a"));
                JSONObject b = dragonById(breed.optInt("b"));
                card(c, 3, y, 94, 30, 0xFF4A2C5A);
                if (a != null) drawDragonEx(c, 22, y + 14, 10, speciesOf(a.optString("species")), a.optInt("stage"), false, a);
                textCenter(c, "💞", 50, y + 15, 7, Color.WHITE, true);
                if (b != null) drawDragonEx(c, 78, y + 14, 10, speciesOf(b.optString("species")), b.optInt("stage"), true, b);
                long readyIn = breed.optLong("ready_in");
                button(c, 20, y + 22, 60, 7.5f,
                        readyIn <= 0 ? "🥚 Récupérer l'œuf !" : "⏳ Œuf dans " + fmtTime(readyIn) + " (💎 accélérer)",
                        readyIn <= 0 ? 0xFF43A047 : 0xFF8E24AA,
                        () -> command("breed_claim", extra("speedup", readyIn > 0), true));
                y += 34;
            } else {
                JSONObject a = dragonById(breedA), b = dragonById(breedB);
                textCenter(c, "Parent A : " + (a == null ? "touche un dragon" : a.optString("name"))
                                + "   •   Parent B : " + (b == null ? "touche un dragon" : b.optString("name")),
                        50, y + 5, 4, Color.WHITE, true);
                y += 8;
                if (a != null && b != null) {
                    button(c, 20, y, 60, 10, "💞 Lancer la reproduction", 0xFFAD1457,
                            () -> command("breed_start", extra("a", breedA, "b", breedB), true));
                    y += 13;
                }
                JSONArray dragons = arr("dragons");
                int shown = 0;
                for (int i = 0; i < dragons.length(); i++) {
                    JSONObject d = dragons.optJSONObject(i);
                    if (d == null || d.optInt("stage") < 1) continue;
                    float x = (shown % 2 == 0) ? 3 : 51;
                    if (shown % 2 == 0 && shown > 0) y += 26;
                    boolean picked = d.optInt("id") == breedA || d.optInt("id") == breedB;
                    card(c, x, y, 46, 24, picked ? 0xFFAD1457 : 0xFF245C40);
                    drawDragonEx(c, x + 14, y + 11, 8, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
                    text(c, d.optString("name"), x + 25, y + 9, 4, Color.WHITE, true);
                    text(c, elementName(d.optInt("element")) + " Niv." + d.optInt("level"),
                            x + 25, y + 15, 3.4f, 0xFFC8E6C9, false);
                    final int id = d.optInt("id");
                    touch(x, y, 46, 24, () -> {
                        if (breedA == id) breedA = -1;
                        else if (breedB == id) breedB = -1;
                        else if (breedA < 0) breedA = id;
                        else if (breedB < 0) breedB = id;
                        else breedA = id;
                        invalidate();
                    });
                    shown++;
                    if (i == dragons.length() - 1 && shown > 0) y += 26;
                }
                if (shown == 0) {
                    textCenter(c, "Aucun dragon jeune/adulte : nourris un bébé jusqu'au niveau 4,",
                            50, y + 6, 3.8f, 0xFFFFE58A, false);
                    textCenter(c, "puis fais-le évoluer dans l'onglet Dragons.", 50, y + 11.5f, 3.8f, 0xFFFFE58A, false);
                    y += 16;
                }
            }
            return y;
        }

        private float drawBattle(Canvas c, float y) {
            JSONObject battle = state.optJSONObject("battle");
            if (battle == null || battle.optBoolean("finished", false) && false) {
                // fallthrough to menu when no battle object
            }
            if (battle == null) {
                text(c, "⚔️ Combats en équipe de 3", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 10;
                textCenter(c, "Ton équipe : tes 3 dragons les plus puissants", 50, y + 5, 4, 0xFFC8E6C9, false);
                y += 9;
                List<JSONObject> list = filteredDragons();
                for (int i = 0; i < Math.min(3, list.size()); i++) {
                    JSONObject d = list.get(i);
                    drawDragonEx(c, 20 + i * 30, y + 12, 11, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
                    textCenter(c, d.optString("name") + " Niv." + d.optInt("level"), 20 + i * 30, y + 24, 3.6f, Color.WHITE, true);
                }
                y += 29;
                button(c, 8, y, 84, 11, "🗺️ Aventure (carte)", 0xFF43A047,
                        () -> { screen = SCR_ADVENTURE; scroll = 0; invalidate(); });
                y += 14;
                button(c, 8, y, 84, 11, "🏆 Arène — " + state.optString("arena_league")
                                + " (" + state.optInt("arena_points") + " pts)", 0xFFEF6C00,
                        () -> command("battle_start", extra("mode", "arene", "level", 0), true));
                y += 14;
                button(c, 8, y, 84, 11, "👹 Boss gardien (gros butin)", 0xFF8E24AA,
                        () -> command("battle_start", extra("mode", "boss", "level", 0), true));
                y += 14;
                button(c, 8, y, 41, 11, "🕳️ Donjons ↓", 0xFF6A1B9A, () -> { scroll = 55; invalidate(); });
                button(c, 51, y, 41, 11, "🏟️ Tournoi", 0xFFAD1457,
                        () -> command("tournament_start", null, true));
                y += 14;
                button(c, 8, y, 41, 11, "🛡️ Boss de guilde", 0xFF3949AB,
                        () -> command("guild_boss", null, true));
                button(c, 51, y, 41, 11, "👹 Monstre sauvage", 0xFF6A1B9A,
                        () -> command("battle_start", extra("mode", "monstre", "level", 0), true));
                y += 16;
                JSONObject strategy = state.optJSONObject("strategy");
                if (strategy != null) {
                    card(c, 3, y, 94, 22, 0xFF1B4D3E);
                    text(c, "♟️ Analyse d'équipe • puissance " + strategy.optInt("team_power"), 6, y + 6, 4.3f, Color.WHITE, true);
                    text(c, trunc(strategy.optString("advice"), 62), 6, y + 12, 3.5f, 0xFFC8E6C9, false);
                    JSONArray weak = strategy.optJSONArray("weaknesses");
                    text(c, weak == null || weak.length() == 0 ? "Aucune faiblesse majeure" : trunc("⚠️ " + weak.optString(0), 62),
                            6, y + 18, 3.5f, 0xFFFFE58A, false);
                    y += 26;
                }
                text(c, "🕳️ Donjons — entrée directe, aucun verrou opaque", 3, y + 5, 5f, Color.WHITE, true);
                y += 9;
                JSONArray dungeons = arr("dungeons");
                for (int i = 0; i < dungeons.length(); i++) {
                    JSONObject d = dungeons.optJSONObject(i); if (d == null) continue;
                    card(c, 3, y, 94, 18, 0xFF263238);
                    JSONObject excl = speciesOf(d.optString("exclusive_species"));
                    text(c, trunc(d.optString("name"), 30) + " • étage " + d.optInt("floor") + " • puissance conseillée " + d.optInt("recommended_power"),
                            6, y + 6.5f, 4.1f, Color.WHITE, true);
                    text(c, trunc("👑 Donjon • " + (excl.has("name") ? excl.optString("name") + " • " : "") + d.optString("desc"), 58),
                            6, y + 13, 3.4f, 0xFFFFD166, false);
                    final int dungeonId = d.optInt("id");
                    button(c, 74, y + 4.5f, 20, 9, "⚔️ Entrer", 0xFFEF6C00,
                            () -> command("dungeon_start", extra("dungeon_id", dungeonId), true));
                    y += 20;
                }
                textCenter(c, "Chaque élément bat les deux suivants du cercle :", 50, y + 4, 3.7f, 0xFFB9F6CA, false);
                textCenter(c, "Feu→Eau→Nature→Terre→Foudre→Glace→Lumière→Ombre→Métal→Esprit→Feu",
                        50, y + 9.5f, 3.3f, 0xFFFFE58A, false);
                return y + 14;
            }
            // Active or finished battle.
            text(c, "⚔️ " + battle.optString("mode") + " — tour " + battle.optInt("turn"),
                    3, y + 5, 5, Color.WHITE, true);
            text(c, "Terrain " + battle.optString("terrain") + " • Météo " + battle.optString("weather") + " • Combo " + battle.optInt("combo"),
                    48, y + 5, 3.4f, 0xFFFFE58A, false);
            y += 8;
            JSONArray enemy = battle.optJSONArray("enemy");
            JSONArray player = battle.optJSONArray("player");
            if (enemy != null) {
                for (int i = 0; i < enemy.length(); i++) {
                    JSONObject f = enemy.optJSONObject(i);
                    if (f == null) continue;
                    float cx = enemy.length() == 1 ? 50 : 20 + i * 30;
                    drawDragonEx(c, cx, y + 13, enemy.length() == 1 ? 15 : 11,
                            speciesOf(f.optString("species")), f.optInt("stage"), true, f);
                    textCenter(c, f.optString("name") + " Niv." + f.optInt("level"), cx, y + 25, 3.6f, Color.WHITE, true);
                    textCenter(c, trunc("👑 " + f.optString("main_title") + " • " + f.optString("role"), 22), cx, y + 29, 2.9f, 0xFFFFD166, true);
                    bar(c, cx - 13, y + 30.5f, 26, 3,
                            f.optInt("max_hp") == 0 ? 0 : f.optInt("hp") / (float) f.optInt("max_hp"),
                            0xFFEF5350);
                    textCenter(c, f.optInt("hp") + "/" + f.optInt("max_hp")
                                    + (f.optInt("shield") > 0 ? " 🛡️" + f.optInt("shield") : ""),
                            cx, y + 33, 3.3f, 0xFFFFCDD2, false);
                }
            }
            y += 37;
            textCenter(c, "— VS —", 50, y + 4, 4.5f, 0xFFFFE58A, true);
            y += 7;
            JSONObject hero = null;
            if (player != null) {
                for (int i = 0; i < player.length(); i++) {
                    JSONObject f = player.optJSONObject(i);
                    if (f == null) continue;
                    if (hero == null && f.optInt("hp") > 0) hero = f;
                    float cx = 20 + i * 30;
                    drawDragonEx(c, cx, y + 13, 11, speciesOf(f.optString("species")), f.optInt("stage"), false, f);
                    textCenter(c, f.optString("name") + " Niv." + f.optInt("level"), cx, y + 25, 3.6f, Color.WHITE, true);
                    textCenter(c, trunc("👑 " + f.optString("main_title") + " • Force " + f.optInt("force") + " End. " + f.optInt("endurance"), 26), cx, y + 29, 2.8f, 0xFFFFD166, true);
                    bar(c, cx - 13, y + 30.5f, 26, 3,
                            f.optInt("max_hp") == 0 ? 0 : f.optInt("hp") / (float) f.optInt("max_hp"),
                            0xFF66BB6A);
                    textCenter(c, f.optInt("hp") + "/" + f.optInt("max_hp")
                                    + (f.optInt("shield") > 0 ? " 🛡️" + f.optInt("shield") : ""),
                            cx, y + 33, 3.3f, 0xFFC8E6C9, false);
                }
            }
            y += 37;
            JSONArray log = battle.optJSONArray("log");
            if (log != null) {
                int from = Math.max(0, log.length() - 5);
                for (int i = from; i < log.length(); i++) {
                    textCenter(c, log.optString(i), 50, y + 4, 3.5f, 0xFFE8F5E9, false);
                    y += 5.2f;
                }
            }
            y += 2;
            if (battle.optBoolean("finished", false)) {
                textCenter(c, battle.optBoolean("won", false) ? "🏆 VICTOIRE !" : "💤 Défaite…",
                        50, y + 6, 6.5f, battle.optBoolean("won", false) ? 0xFFFFE58A : 0xFFFFAB91, true);
                y += 10;
                if ("donjon".equals(battle.optString("mode")) && battle.optBoolean("won", false)) {
                    button(c, 8, y, 41, 11, "⬇ Étage suivant", 0xFF6A1B9A, () -> command("dungeon_next", null, true));
                    button(c, 51, y, 41, 11, "Retour", 0xFF43A047, () -> command("battle_flee", null, false));
                } else {
                    button(c, 15, y, 70, 11, "Retour", 0xFF43A047, () -> command("battle_flee", null, false));
                }
                return y + 14;
            }
            if (hero != null) {
                int element = hero.optInt("element");
                JSONArray skills = arr("skills").optJSONArray(element);
                text(c, "Attaque de " + hero.optString("name") + " :", 3, y + 4, 4.2f, Color.WHITE, true);
                y += 7;
                if (skills != null) {
                    for (int i = 0; i < skills.length(); i++) {
                        JSONObject sk = skills.optJSONObject(i);
                        if (sk == null) continue;
                        float x = (i % 2 == 0) ? 3 : 51;
                        if (i % 2 == 0 && i > 0) y += 13;
                        final int idx = i;
                        String[] kinds = {"💥", "💚 Soin", "🛡️ Bouclier", "☠️ Poison", "💫 Étourdi"};
                        button(c, x, y, 46, 11, kinds[Math.min(4, sk.optInt("kind"))] + " " + sk.optString("name"),
                                elementColor(element) == 0xFFFFEE58 ? 0xFFEF6C00 : elementColor(element),
                                () -> { command("battle_action", extra("skill", idx), true); vibrate(60); });
                        if (i == skills.length() - 1) y += 13;
                    }
                }
            }
            if (hero != null) {
                text(c, "🃏 Cartes tactiques • énergie " + hero.optInt("energy") + "/5", 3, y + 5, 4.1f, Color.WHITE, true);
                y += 8;
                String[][] cards = {{"carte_soin", "💚 Soin"}, {"carte_bouclier", "🛡️ Bouclier"}, {"carte_tempete", "⛈️ Tempête"}, {"carte_terrain", "🌍 Terrain"}};
                for (int i = 0; i < cards.length; i++) {
                    final String cardId = cards[i][0];
                    button(c, 3 + i * 24, y, 22, 9, cards[i][1], 0xFF6A1B9A,
                            () -> command("battle_card", extra("card", cardId), true));
                }
                y += 12;
            }
            button(c, 30, y + 2, 40, 9, "🏃 Fuir", 0xFF546E7A,
                    () -> command("battle_flee", null, true));
            return y + 14;
        }

        private float drawAdventure(Canvas c, float y) {
            String[] islands = {"Île des Braises", "Île des Marées", "Île Sylvestre",
                    "Île des Tempêtes", "Île de Givre", "Île Astrale"};
            text(c, "🗺️ Aventure — " + state.optInt("total_stars") + " ⭐", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 10;
            JSONArray stars = arr("stars");
            for (int island = 0; island < 6; island++) {
                card(c, 3, y, 94, 30, 0xFF245C40);
                text(c, "🏝️ " + islands[island], 6, y + 7, 4.6f, Color.WHITE, true);
                for (int lvl = 0; lvl < 8; lvl++) {
                    int idx = island * 8 + lvl;
                    int s = stars.optInt(idx);
                    boolean locked = idx > 0 && stars.optInt(idx - 1) == 0;
                    float x = 5 + lvl * 11.4f;
                    final int level = idx;
                    button(c, x, y + 11, 10.4f, 13,
                            locked ? "🔒" : (lvl + 1) + "\n" + "⭐".repeat(Math.max(0, s)),
                            locked ? 0xFF546E7A : s > 0 ? 0xFF43A047 : 0xFFEF6C00,
                            () -> {
                                if (locked) {
                                    toastMsg = "Termine d'abord le niveau précédent";
                                    toastUntil = System.currentTimeMillis() + 3000;
                                    invalidate();
                                } else {
                                    command("battle_start", extra("mode", "aventure", "level", level), true);
                                    screen = SCR_BATTLE;
                                    scroll = 0;
                                }
                            });
                }
                y += 33;
            }
            return y;
        }

        // ---------------------------------------------------------- Titres attrayants
        private String titlesText(JSONObject obj, int max) {
            JSONArray titles = obj == null ? null : obj.optJSONArray("titles");
            if (titles == null || titles.length() == 0) return obj == null ? "" : obj.optString("main_title", "Commun");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(max, titles.length()); i++) {
                JSONObject t = titles.optJSONObject(i); if (t == null) continue;
                if (sb.length() > 0) sb.append(" • ");
                sb.append(t.optString("icon")).append(" ").append(t.optString("label"));
            }
            return sb.toString();
        }
        private void titleBadges(Canvas c, JSONObject obj, float x, float y, float w, int max) {
            JSONArray titles = obj == null ? null : obj.optJSONArray("titles");
            if (titles == null) return;
            float cx = x;
            for (int i = 0; i < Math.min(max, titles.length()); i++) {
                JSONObject t = titles.optJSONObject(i); if (t == null) continue;
                String label = t.optString("icon") + " " + t.optString("label");
                float bw = Math.min(w - (cx - x), 7 + label.length() * 1.65f);
                if (bw < 12) break;
                int color = 0xFF37474F;
                try { color = Color.parseColor(t.optString("color", "#FFD166")); } catch (Exception ignored) {}
                card(c, cx, y, bw, 6.5f, color);
                textCenter(c, trunc(label, 18), cx + bw / 2, y + 4.6f, 2.9f, 0xFF102018, true);
                cx += bw + 1.2f;
            }
        }
        private float drawTitles(Canvas c, float y) {
            text(c, "👑 Guide des titres attrayants", 3, y + 5, 5.2f, Color.WHITE, true);
            JSONArray titles = arr("title_catalog");
            text(c, titles.length() + " titres • cumulables • effets réels", 55, y + 5, 3.5f, 0xFFFFE58A, true);
            y += 9;
            String[] families = {"Toutes", "Prestige", "Source", "Forme", "Rôle", "Personnalité"};
            button(c, 3, y, 45, 9, "Famille : " + families[titleFamily], 0xFF6A1B9A,
                    () -> { titleFamily = (titleFamily + 1) % families.length; titlePage = 0; scroll = 0; invalidate(); });
            button(c, 52, y, 45, 9, "🔍 " + (titleQuery.isEmpty() ? "Chercher un titre" : titleQuery), 0xFF00897B,
                    () -> textDialog("Chercher un titre", titleQuery, v -> { titleQuery = v; titlePage = 0; scroll = 0; invalidate(); }));
            y += 12;
            List<JSONObject> list = new ArrayList<>();
            String q = titleQuery.toLowerCase(Locale.FRANCE);
            for (int i = 0; i < titles.length(); i++) {
                JSONObject t = titles.optJSONObject(i); if (t == null) continue;
                if (titleFamily > 0 && !families[titleFamily].equals(t.optString("family"))) continue;
                if (!q.isEmpty() && !t.optString("label").toLowerCase(Locale.FRANCE).contains(q)
                        && !t.optString("family").toLowerCase(Locale.FRANCE).contains(q)) continue;
                list.add(t);
            }
            int pages = Math.max(1, (list.size() + 9) / 10);
            titlePage = Math.max(0, Math.min(titlePage, pages - 1));
            text(c, list.size() + " titre(s) • page " + (titlePage + 1) + "/" + pages, 3, y + 4, 3.8f, 0xFFB9F6CA, false);
            button(c, 68, y, 13, 8, "◀", 0xFF546E7A, () -> { if (titlePage > 0) titlePage--; scroll = 0; invalidate(); });
            button(c, 83, y, 13, 8, "▶", 0xFF546E7A, () -> { if (titlePage < pages - 1) titlePage++; scroll = 0; invalidate(); });
            y += 11;
            for (int i = titlePage * 10; i < Math.min(list.size(), titlePage * 10 + 10); i++) {
                JSONObject t = list.get(i);
                int color = 0xFF37474F; try { color = Color.parseColor(t.optString("color", "#FFD166")); } catch (Exception ignored) {}
                card(c, 3, y, 94, 17, 0xFF1B4D3E); card(c, 3, y, 3, 17, color);
                text(c, t.optString("icon") + " " + t.optString("label") + "  •  " + t.optString("family")
                        + "  •  rareté titre " + t.optInt("rarity"), 8, y + 5.5f, 4.2f, Color.WHITE, true);
                text(c, trunc(t.optString("source") + " • " + t.optString("availability"), 62), 8, y + 10.5f, 3.3f, 0xFFC8E6C9, false);
                text(c, "Effet +" + t.optInt("power_bonus") + "% puissance • échange +" + t.optInt("trade_bonus")
                        + "% • désir bots " + t.optInt("bot_desire") + " • " + trunc(t.optString("effect"), 34),
                        8, y + 15, 3.2f, 0xFFFFE58A, false);
                y += 19;
            }
            button(c, 20, y, 60, 9, "Retour au Monde vivant", 0xFF00897B,
                    () -> { screen = SCR_WORLD; scroll = 0; invalidate(); });
            return y + 13;
        }

        // ---------------------------------------------------------- Archipel / vue île
        private float drawArchipel(Canvas c, float y) {
            JSONObject arch = state.optJSONObject("archipelago");
            text(c, archipelMode == 0 ? "🗺️ Vue archipel (balaye + pince)" : "🏝️ Vue île (balaye + pince)", 3, y + 5, 5f, Color.WHITE, true);
            y += 8;
            button(c, 3, y, 30, 9, archipelMode == 0 ? "🏝️ Voir mon île" : "🗺️ Voir archipel", 0xFF00897B,
                    () -> { archipelMode = 1 - archipelMode; camX = 0; camY = 0; camZoom = 1f; invalidate(); });
            button(c, 35, y, 30, 9, "🎯 Recentrer", 0xFF3949AB, () -> { camX = 0; camY = 0; camZoom = 1f; invalidate(); });
            button(c, 67, y, 30, 9, "🧭 Joystick", 0xFFEF6C00,
                    () -> { screen = SCR_EXPLORE; scroll = 0; syncAvatarFromState(); invalidate(); });
            y += 11;
            button(c, 3, y, 22, 8, "➖ Zoom", 0xFF546E7A, () -> { camZoom = Math.max(0.55f, camZoom - 0.2f); invalidate(); });
            button(c, 27, y, 22, 8, "➕ Zoom", 0xFF546E7A, () -> { camZoom = Math.min(2.6f, camZoom + 0.2f); invalidate(); });
            text(c, "Coordonnées " + (arch == null ? 0 : arch.optInt("x")) + "," + (arch == null ? 0 : arch.optInt("y"))
                    + " • découvertes " + (arch == null ? 0 : arch.optInt("discovered")), 52, y + 5.5f, 3.6f, 0xFFB9F6CA, false);
            y += 11;
            float mapY = y, mapH = 82;
            card(c, 2, mapY, 96, mapH, 0xFF0B3D5C);
            // water / weather sparkles
            paint.setColor(0x5533B5E5);
            for (int i = 0; i < 28; i++) c.drawCircle((6 + (i * 37 % 88)) * u(), (mapY + 6 + (i * 29 % 70)) * u(), 1.1f * u(), paint);
            if (archipelMode == 0 && arch != null) {
                JSONArray nodes = arch.optJSONArray("nodes");
                if (nodes != null) for (int i = 0; i < nodes.length(); i++) {
                    JSONObject n = nodes.optJSONObject(i); if (n == null) continue;
                    int dx = n.optInt("x") - arch.optInt("x"), dy = n.optInt("y") - arch.optInt("y");
                    float cx = 50 + camX + dx * 19 * camZoom, cy = mapY + mapH / 2 + camY + dy * 17 * camZoom;
                    if (cx < -8 || cx > 108 || cy < mapY - 8 || cy > mapY + mapH + 8) continue;
                    boolean center = dx == 0 && dy == 0;
                    float r = (center ? 10 : 8) * camZoom;
                    paint.setColor(center ? 0xFF66BB6A : n.optBoolean("discovered") ? 0xFF81C784 : 0xFF455A64);
                    c.drawOval(new RectF((cx - r) * u(), (cy - r * 0.62f) * u(), (cx + r) * u(), (cy + r * 0.62f) * u()), paint);
                    paint.setColor(0xFF2E7D32);
                    c.drawOval(new RectF((cx - r * 0.72f) * u(), (cy - r * 0.45f) * u(), (cx + r * 0.72f) * u(), (cy + r * 0.35f) * u()), paint);
                    String icon = n.optString("type").contains("Donjon") ? "🕳️" : n.optString("type").contains("Marché") ? "🧺"
                            : n.optString("type").contains("dresseur") ? "🧑" : n.optString("type").contains("Événement") ? "🎉"
                            : n.optString("type").contains("Guilde") ? "🛡️" : n.optString("type").contains("acheter") ? "🏝️" : "🌿";
                    textCenter(c, n.optBoolean("discovered") ? icon : "?", cx, cy + 2, 5 * camZoom, Color.WHITE, true);
                    textCenter(c, n.optInt("x") + "," + n.optInt("y"), cx, cy + r * 0.62f + 4, 2.8f, Color.WHITE, true);
                    final int nx = n.optInt("x"), ny = n.optInt("y");
                    touch(cx - r, cy - r * 0.7f, r * 2, r * 1.4f, () -> {
                        if (nx == arch.optInt("x") && ny == arch.optInt("y")) { archipelMode = 1; camX = 0; camY = 0; invalidate(); }
                        else command("travel_node", extra("x", nx, "y", ny), true);
                    });
                }
                // minimap
                card(c, 78, mapY + 3, 18, 18, 0xAA102018);
                paint.setColor(0xFFFFE58A); c.drawCircle(87 * u(), (mapY + 12) * u(), 1.8f * u(), paint);
                textCenter(c, "mini-carte", 87, mapY + 24, 2.7f, Color.WHITE, false);
            } else {
                // Island overview: grid + placements + dragons + bots, pan/zoom transform.
                paint.setColor(0xFF66BB6A);
                c.drawOval(new RectF((8 + camX) * u(), (mapY + 12 + camY) * u(), (92 + camX) * u(), (mapY + 76 + camY) * u()), paint);
                paint.setColor(0x442E7D32); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1f);
                for (int gx = 0; gx <= 8; gx++) c.drawLine((14 + camX + gx * 9 * camZoom) * u(), (mapY + 16 + camY) * u(), (14 + camX + gx * 9 * camZoom) * u(), (mapY + 70 + camY) * u(), paint);
                for (int gy = 0; gy <= 6; gy++) c.drawLine((14 + camX) * u(), (mapY + 16 + camY + gy * 9 * camZoom) * u(), (86 + camX) * u(), (mapY + 16 + camY + gy * 9 * camZoom) * u(), paint);
                paint.setStyle(Paint.Style.FILL);
                JSONObject island = currentIsland();
                JSONArray placements = island == null ? null : island.optJSONArray("placements");
                if (placements != null) for (int i = 0; i < placements.length(); i++) {
                    JSONObject pl = placements.optJSONObject(i); if (pl == null) continue;
                    float cx = 18 + camX + pl.optInt("x") * 9 * camZoom, cy = mapY + 20 + camY + pl.optInt("y") * 9 * camZoom;
                    textCenter(c, decorEmoji(pl.optString("item")), cx, cy + 3, 6 * camZoom, Color.WHITE, true);
                    final int uid = pl.optInt("uid");
                    touch(cx - 5, cy - 5, 10, 10, () -> command("enter_place", extra("island_id", state.optInt("current_island"), "uid", uid), true));
                }
                JSONArray dragons = arr("dragons");
                for (int i = 0; i < Math.min(8, dragons.length()); i++) {
                    JSONObject d = dragons.optJSONObject(i); if (d == null) continue;
                    float cx = 20 + camX + (i * 11 % 62) * camZoom, cy = mapY + 58 + camY + (i % 3) * 6 * camZoom;
                    drawDragonEx(c, cx, cy, 6 * camZoom, speciesOf(d.optString("species")), d.optInt("stage"), i % 2 == 1, d);
                    textCenter(c, trunc(d.optString("main_title"), 14), cx, cy + 7, 2.6f, 0xFFFFE58A, true);
                }
                JSONArray bots = arr("bots");
                for (int i = 0; i < Math.min(6, bots.length()); i++) {
                    JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                    float cx = 12 + camX + (float) b.optDouble("x", 50) * 0.76f * camZoom;
                    float cy = mapY + 14 + camY + (float) b.optDouble("y", 50) * 0.55f * camZoom;
                    textCenter(c, "🧑", cx, cy, 5, Color.WHITE, true);
                    textCenter(c, trunc(b.optString("name"), 12), cx, cy + 5, 2.5f, Color.WHITE, true);
                }
            }
            y += mapH + 3;
            text(c, "Balaye pour déplacer la vue • pince pour zoomer • touche un lieu pour voyager/entrer", 3, y + 4, 3.5f, 0xFFB9F6CA, false);
            y += 8;
            button(c, 3, y, 30, 9, "🕳️ Donjon", 0xFF6A1B9A, () -> { screen = SCR_BATTLE; scroll = 0; invalidate(); });
            button(c, 35, y, 30, 9, "🏝️ Acheter île", 0xFF00897B, () -> command("buy_island", null, true));
            button(c, 67, y, 30, 9, "🌍 Monde vivant", 0xFFAD1457, () -> { screen = SCR_WORLD; scroll = 0; invalidate(); });
            return y + 13;
        }
        // ---------------------------------------------------------- Intérieur
        private float drawInterior(Canvas c, float y) {
            JSONObject in = state.optJSONObject("interior");
            if (in == null || !in.optBoolean("active")) {
                textCenter(c, "Entre dans un bâtiment ou un décor depuis Îles / Vue île / Explorer", 50, y + 12, 4.5f, Color.WHITE, true);
                button(c, 20, y + 22, 60, 10, "🏝️ Voir mon île", 0xFF00897B, () -> { screen = SCR_ARCHIPEL; archipelMode = 1; scroll = 0; invalidate(); });
                return y + 40;
            }
            card(c, 3, y, 94, 52, 0xFF3E2723);
            paint.setColor(0xFF6D4C41); c.drawRect(8 * u(), (y + 34) * u(), 92 * u(), (y + 50) * u(), paint);
            paint.setColor(0xFFFFE58A); c.drawCircle(82 * u(), (y + 12) * u(), 5 * u(), paint);
            textCenter(c, decorEmoji(in.optString("item")) + " " + in.optString("label"), 50, y + 9, 5.2f, Color.WHITE, true);
            textCenter(c, in.optString("room") + " • pièce " + (in.optInt("room_index") + 1) + "/3", 50, y + 16, 4.2f, 0xFFFFE58A, true);
            textCenter(c, "🧑 " + in.optString("npc") + " (dresseur simulé)", 50, y + 24, 4, Color.WHITE, false);
            textCenter(c, "Le hasard change selon le lieu, l'heure et tes visites.", 50, y + 31, 3.6f, 0xFFD7CCC8, false);
            JSONArray dragons = arr("dragons");
            if (dragons.length() > 0) { JSONObject d = dragons.optJSONObject(0); if (d != null) drawDragonEx(c, 24, y + 42, 9, speciesOf(d.optString("species")), d.optInt("stage"), false, d); }
            textCenter(c, "🎁  🗝️  ✨  📜", 68, y + 44, 6, Color.WHITE, true);
            y += 56;
            String[] choices = {"🎲 Explorer le hasard", "💬 Parler / aider", "🎮 Mini-jeu / atelier", "🔎 Chercher un secret"};
            for (int i = 0; i < choices.length; i++) {
                final int choice = i;
                button(c, i % 2 == 0 ? 3 : 51, y + (i / 2) * 13, 46, 10, choices[i], i == 0 ? 0xFF8E24AA : i == 1 ? 0xFF00897B : i == 2 ? 0xFFEF6C00 : 0xFF3949AB,
                        () -> command("interior_action", extra("choice", choice), true));
            }
            y += 29;
            button(c, 20, y, 60, 10, "🚪 Ressortir sur l'île", 0xFF546E7A,
                    () -> { command("interior_exit", null, false); screen = SCR_ARCHIPEL; archipelMode = 1; scroll = 0; invalidate(); });
            return y + 14;
        }

        // ---------------------------------------------------------- Monde vivant
        private float drawWorld(Canvas c, float y) {
            JSONObject world = state.optJSONObject("world");
            text(c, "🌍 Monde vivant simulé", 3, y + 5, 5.4f, Color.WHITE, true);
            text(c, world == null ? "" : world.optString("season") + " • " + world.optString("day_phase") + " • " + world.optString("weather"),
                    52, y + 5, 3.5f, 0xFFB9F6CA, false);
            y += 9;
            String[] tabs = {"🎉 Événements", "🧑 Dresseurs", "🧺 Marché", "🛡️ Guilde", "👑 Titres"};
            for (int i = 0; i < tabs.length; i++) {
                final int tab = i;
                button(c, 2 + i * 19.4f, y, 18.4f, 9, tabs[i], worldTab == i ? 0xFFAD1457 : 0xFF37474F,
                        () -> { if (tab == 4) { screen = SCR_TITLES; } else worldTab = tab; scroll = 0; invalidate(); });
            }
            y += 13;
            if (worldTab == 0) {
                JSONArray events = arr("events");
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.optJSONObject(i); if (e == null) continue;
                    card(c, 3, y, 94, 27, 0xFF4A148C);
                    text(c, "🎉 " + e.optString("name") + " • " + e.optString("track") + " • étape " + e.optInt("stage"), 6, y + 6, 4.4f, Color.WHITE, true);
                    text(c, trunc(e.optString("desc"), 58), 6, y + 11.5f, 3.5f, 0xFFE1BEE7, false);
                    bar(c, 6, y + 14, 58, 3.4f, e.optInt("goal") == 0 ? 0 : e.optInt("progress") / (float) e.optInt("goal"), 0xFFFFD166);
                    text(c, e.optInt("progress") + "/" + e.optInt("goal") + " • reste " + fmtTime(e.optLong("ends_in"))
                            + " • œuf " + e.optString("exclusive_name") + " 👑 Événement", 6, y + 22.5f, 3.4f, 0xFFFFE58A, false);
                    final String eid = e.optString("id");
                    button(c, 68, y + 13, 26, 9, "Réclamer", 0xFFEF6C00, () -> command("event_claim", extra("event_id", eid), true));
                    y += 30;
                }
                JSONObject next = state.optJSONObject("next_event");
                if (next != null) { text(c, "Prochain : " + next.optString("name") + " — " + trunc(next.optString("desc"), 42), 3, y + 5, 3.8f, 0xFFB9F6CA, false); y += 10; }
                button(c, 3, y, 45, 10, "🕳️ Aller au donjon", 0xFF6A1B9A, () -> { screen = SCR_BATTLE; scroll = 0; invalidate(); });
                button(c, 52, y, 45, 10, "🗺️ Archipel", 0xFF00897B, () -> { screen = SCR_ARCHIPEL; scroll = 0; invalidate(); });
                y += 14;
            } else if (worldTab == 1) {
                text(c, "Dresseurs simulés hors ligne : ils progressent, visitent, négocient et défient.", 3, y + 4, 3.6f, 0xFFB9F6CA, false); y += 8;
                JSONArray bots = arr("bots");
                int shown = 0;
                for (int i = 0; i < bots.length() && shown < 14; i++) {
                    JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                    card(c, 3, y, 94, 25, 0xFF1B4D3E);
                    text(c, "🧑 " + b.optString("name") + " • Niv." + b.optInt("level") + " • " + b.optString("league") + " " + b.optInt("points"), 6, y + 6, 4.2f, Color.WHITE, true);
                    text(c, trunc(b.optString("personality") + " • " + b.optString("guild") + " • " + b.optString("role") + " • " + b.optString("activity"), 62), 6, y + 11.5f, 3.4f, 0xFFC8E6C9, false);
                    text(c, trunc("Équipe " + b.optString("team_name") + " • collection " + b.optInt("collection") + " • " + b.optString("want") + " • relation " + b.optInt("relation"), 62), 6, y + 16.5f, 3.3f, 0xFFFFE58A, false);
                    final String bid = b.optString("id");
                    button(c, 6, y + 18, 20, 6.5f, "💬 Parler", 0xFF00897B, () -> command("bot_chat", extra("bot_id", bid), true));
                    button(c, 28, y + 18, 20, 6.5f, "🏝️ Visiter", 0xFF3949AB, () -> command("bot_visit", extra("bot_id", bid), true));
                    button(c, 50, y + 18, 20, 6.5f, "🎁 Cadeau", 0xFFAD1457, () -> command("bot_gift", extra("bot_id", bid), true));
                    button(c, 72, y + 18, 20, 6.5f, "⚔️ Défier", 0xFFEF6C00, () -> { command("bot_challenge", extra("bot_id", bid), true); screen = SCR_BATTLE; scroll = 0; });
                    y += 28; shown++;
                }
            } else if (worldTab == 2) {
                text(c, "Marché simulé : prix fluctuants, contre-offres, enchères, échanges de dragons titrés.", 3, y + 4, 3.6f, 0xFFB9F6CA, false); y += 8;
                JSONArray market = arr("market");
                for (int i = 0; i < market.length(); i++) {
                    JSONObject o = market.optJSONObject(i); if (o == null) continue;
                    card(c, 3, y, 94, 30, o.optBoolean("sold") ? 0xFF37474F : 0xFF245C40);
                    text(c, (o.optBoolean("sold") ? "✓ Vendu • " : "") + o.optString("item_name") + " • " + o.optInt("price") + "🪙 • demande " + o.optInt("demand") + "%", 6, y + 6, 4.2f, Color.WHITE, true);
                    text(c, trunc(o.optString("bot_name") + " (simulé) • " + o.optString("want") + " • désir titres " + o.optInt("bot_desire"), 64), 6, y + 11.5f, 3.4f, 0xFFC8E6C9, false);
                    titleBadges(c, o, 6, y + 14, 88, 3);
                    final String oid = o.optString("id"); final int price = o.optInt("price"); final String kind = o.optString("kind");
                    if (!o.optBoolean("sold")) {
                        if ("dragon_trade".equals(kind)) {
                            button(c, 6, y + 22, 42, 7, "🔁 Échanger mon dragon sélectionné", 0xFF8E24AA,
                                    () -> { if (selectedDragon < 0) { toastMsg = "Sélectionne d'abord un dragon dans Dragons"; toastUntil = System.currentTimeMillis() + 2500; invalidate(); }
                                            else confirmDialog("Échanger ce dragon ?", "Protection : favoris/compagnons refusés. Les titres comptent dans la valeur.",
                                                    () -> command("trade_dragon", extra("offer_id", oid, "dragon_id", selectedDragon), true)); });
                        } else {
                            button(c, 6, y + 22, 26, 7, "Acheter", 0xFFEF6C00, () -> command("market_buy", extra("offer_id", oid), true));
                            button(c, 34, y + 22, 28, 7, "Contre-offre -15%", 0xFF00897B,
                                    () -> command("market_counter", extra("offer_id", oid, "price", (int) (price * 0.85)), true));
                            button(c, 64, y + 22, 28, 7, "Enchérir +10%", 0xFF6A1B9A,
                                    () -> command("market_auction", extra("offer_id", oid, "price", (int) (price * 1.10) + 10), true));
                        }
                    }
                    y += 33;
                }
                text(c, "Inventaire échangeable", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                JSONArray inv = arr("inventory");
                for (int i = 0; i < inv.length(); i++) {
                    JSONObject it = inv.optJSONObject(i); if (it == null) continue;
                    final String item = it.optString("id");
                    card(c, 3, y, 94, 12, 0xFF1B4D3E);
                    text(c, it.optString("name") + " x" + it.optInt("count") + " • valeur ~" + it.optInt("value") + "🪙", 6, y + 7.5f, 3.8f, Color.WHITE, false);
                    button(c, 72, y + 2.5f, 22, 7, "Vendre 1", 0xFFEF6C00, () -> command("market_sell", extra("item", item, "qty", 1), true));
                    y += 14;
                }
                JSONArray hist = arr("trade_history");
                if (hist.length() > 0) { text(c, "Historique récent", 3, y + 5, 4.4f, Color.WHITE, true); y += 9;
                    for (int i = Math.max(0, hist.length() - 6); i < hist.length(); i++) { text(c, trunc("• " + hist.optString(i), 64), 3, y + 4, 3.4f, 0xFFC8E6C9, false); y += 6; } }
            } else if (worldTab == 3) {
                JSONObject guild = state.optJSONObject("guild");
                card(c, 3, y, 94, 34, 0xFF1B4D3E);
                text(c, "🛡️ " + (guild == null ? "Guilde Leaf" : guild.optString("name")) + " • Niv." + (guild == null ? 1 : guild.optInt("level")), 6, y + 7, 5, Color.WHITE, true);
                text(c, guild == null ? "" : trunc(guild.optString("mission"), 60), 6, y + 14, 3.7f, 0xFFC8E6C9, false);
                text(c, "Boss " + (guild == null ? 0 : guild.optInt("boss_hp")) + "/" + (guild == null ? 0 : guild.optInt("boss_max"))
                        + " • Guerre points " + (guild == null ? 0 : guild.optInt("war_points")) + " • victoires " + (guild == null ? 0 : guild.optInt("war_wins")), 6, y + 21, 3.7f, 0xFFFFE58A, false);
                text(c, "Membres simulés visibles sur les îles, rôles et progression.", 6, y + 28, 3.6f, 0xFFB9F6CA, false);
                y += 38;
                button(c, 3, y, 30, 10, "💰 Donner 200", 0xFFEF6C00, () -> command("guild_donate", extra("amount", 200), true));
                button(c, 35, y, 30, 10, "👹 Boss guilde", 0xFF6A1B9A, () -> { command("guild_boss", null, true); screen = SCR_BATTLE; scroll = 0; });
                button(c, 67, y, 30, 10, "⚔️ Guerre simulée", 0xFFAD1457, () -> { command("guild_war", null, true); screen = SCR_BATTLE; scroll = 0; });
                y += 14;
                JSONArray bots = arr("bots"); int shown = 0;
                for (int i = 0; i < bots.length() && shown < 10; i++) {
                    JSONObject b = bots.optJSONObject(i); if (b == null || !b.optBoolean("simulated")) continue;
                    text(c, "🧑 " + b.optString("name") + " • " + b.optString("role") + " • Niv." + b.optInt("level") + " • " + b.optString("guild"), 3, y + 4, 3.7f, Color.WHITE, false);
                    y += 7; shown++;
                }
            }
            return y + 4;
        }

        private float drawMore(Canvas c, float y) {
            button(c, 3, y, 30, 10, "🌍 Monde vivant", 0xFFAD1457, () -> { screen = SCR_WORLD; scroll = 0; invalidate(); });
            button(c, 35, y, 30, 10, "🗺️ Archipel", 0xFF00897B, () -> { screen = SCR_ARCHIPEL; scroll = 0; invalidate(); });
            button(c, 67, y, 30, 10, "👑 Titres", 0xFF6A1B9A, () -> { screen = SCR_TITLES; scroll = 0; invalidate(); });
            y += 13;
            button(c, 3, y, 45, 10, "🥚 Élevage / Nurserie", 0xFFAD1457,
                    () -> { screen = SCR_BREED; scroll = 0; invalidate(); });
            button(c, 52, y, 45, 10, "🧭 Explorer les îles", 0xFFEF6C00,
                    () -> { screen = SCR_EXPLORE; scroll = 0; syncAvatarFromState(); invalidate(); });
            y += 13;
            // Événement en cours
            JSONObject event = state.optJSONObject("event");
            if (event != null && event.has("name")) {
                text(c, "🎉 Événement", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 8;
                card(c, 3, y, 94, 24, 0xFF4A2C5A);
                text(c, trunc(event.optString("name"), 34)
                                + (event.optInt("element", -1) >= 0
                                        ? " • " + elementName(event.optInt("element")) : ""),
                        6, y + 6.5f, 4.5f, Color.WHITE, true);
                text(c, trunc(event.optString("desc"), 54), 6, y + 12, 3.6f, 0xFFE1BEE7, false);
                bar(c, 6, y + 14, 58, 3.5f,
                        event.optInt("goal") == 0 ? 0
                                : event.optInt("progress") / (float) event.optInt("goal"), 0xFFFFCA28);
                text(c, event.optInt("progress") + "/" + event.optInt("goal")
                                + " • +" + event.optLong("reward_gold") + "🪙 +"
                                + event.optLong("reward_gems") + "💎 +"
                                + event.optLong("reward_fragments") + "🧩 • "
                                + fmtTime(event.optLong("ends_in")),
                        6, y + 21.5f, 3.5f, 0xFFFFE58A, false);
                boolean claimable = !event.optBoolean("claimed")
                        && event.optInt("progress") >= event.optInt("goal");
                button(c, 70, y + 13, 24, 9,
                        event.optBoolean("claimed") ? "✅ Récupéré" : "🎁 Récupérer",
                        claimable ? 0xFF43A047 : 0xFF546E7A,
                        () -> command("event_claim", null, true));
                y += 27;
            }
            // Donjons
            JSONArray dungeons = arr("dungeons");
            if (dungeons.length() > 0) {
                text(c, "🕳️ Donjons (dragons exclusifs)", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 9;
                for (int i = 0; i < dungeons.length(); i++) {
                    JSONObject d = dungeons.optJSONObject(i);
                    if (d == null) continue;
                    card(c, 3, y, 94, 17, 0xFF263238);
                    text(c, trunc(d.optString("name"), 30) + " • " + elementName(d.optInt("element")),
                            6, y + 6.5f, 4.3f, Color.WHITE, true);
                    JSONObject excl = speciesOf(d.optString("exclusive_species"));
                    text(c, "Étage " + d.optInt("floor") + " • Record " + d.optInt("best")
                                    + (excl.has("name") ? " • ⭐ " + excl.optString("name") : "")
                                    + " • " + trunc(d.optString("desc"), 26),
                            6, y + 12.5f, 3.5f, 0xFFB0BEC5, false);
                    final int dungeonId = d.optInt("id");
                    button(c, 74, y + 4, 20, 9, "⚔️ Entrer", 0xFFEF6C00, () -> {
                        command("dungeon_start", extra("dungeon_id", dungeonId), true);
                        screen = SCR_BATTLE; scroll = 0; invalidate();
                    });
                    y += 19;
                }
                y += 2;
            }
            // Tournoi + guilde
            JSONObject tournament = state.optJSONObject("tournament");
            JSONObject guild = state.optJSONObject("guild");
            text(c, "🏟️ Tournoi et guilde", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            card(c, 3, y, 46, 24, 0xFF4E342E);
            text(c, "🏟️ Tournoi", 6, y + 6.5f, 4.4f, Color.WHITE, true);
            if (tournament != null) {
                JSONObject reward = speciesOf(tournament.optString("reward_species"));
                text(c, "Victoires " + tournament.optInt("wins") + " • Manche "
                                + tournament.optInt("round") + (tournament.optBoolean("active") ? " • en cours" : ""),
                        6, y + 12.5f, 3.5f, 0xFFFFCCBC, false);
                text(c, reward.has("name") ? "Récompense : " + trunc(reward.optString("name"), 20) : "",
                        6, y + 17.5f, 3.5f, 0xFFFFE58A, false);
            }
            card(c, 51, y, 46, 24, 0xFF283593);
            text(c, "🛡️ " + trunc(guild == null ? "Guilde" : guild.optString("name", "Guilde"), 20),
                    54, y + 6.5f, 4.4f, Color.WHITE, true);
            if (guild != null) {
                text(c, "Niv. " + guild.optInt("level") + " • XP " + guild.optLong("xp")
                                + " • Dons " + guild.optLong("donations"),
                        54, y + 12.5f, 3.5f, 0xFFC5CAE9, false);
                bar(c, 54, y + 14.5f, 40, 3,
                        guild.optLong("boss_max") == 0 ? 0
                                : guild.optLong("boss_hp") / (float) guild.optLong("boss_max"), 0xFFEF5350);
                text(c, "Boss : " + guild.optLong("boss_hp") + "/" + guild.optLong("boss_max"),
                        54, y + 21.5f, 3.5f, 0xFFFFCDD2, false);
            }
            y += 27;
            button(c, 3, y, 30, 10, "🏟️ Lancer le tournoi", 0xFFAD1457, () -> {
                command("tournament_start", null, true);
                screen = SCR_BATTLE; scroll = 0; invalidate();
            });
            button(c, 35, y, 30, 10, "🎁 Donner à la guilde", 0xFF3949AB,
                    () -> command("guild_donate", null, true));
            button(c, 67, y, 30, 10, "👹 Boss de guilde", 0xFF6A1B9A, () -> {
                command("guild_boss", null, true);
                screen = SCR_BATTLE; scroll = 0; invalidate();
            });
            y += 14;
            // Classement des bots
            JSONArray bots = arr("bots");
            if (bots.length() > 0) {
                text(c, "🏆 Classement du royaume", 3, y + 5, 5.2f, Color.WHITE, true);
                y += 9;
                List<JSONObject> ranking = new ArrayList<>();
                for (int i = 0; i < bots.length(); i++) {
                    JSONObject b = bots.optJSONObject(i);
                    if (b != null) ranking.add(b);
                }
                Collections.sort(ranking, (a, b) -> Long.compare(b.optLong("points"), a.optLong("points")));
                for (int i = 0; i < Math.min(10, ranking.size()); i++) {
                    JSONObject b = ranking.get(i);
                    card(c, 3, y, 94, 9.5f, i == 0 ? 0xFF6D4C00 : 0xFF245C40);
                    text(c, (i + 1) + ". " + trunc(b.optString("name"), 24), 6, y + 6.5f, 4, Color.WHITE, true);
                    text(c, b.optLong("points") + " pts • " + trunc(b.optString("league"), 16)
                                    + " • " + trunc(b.optString("guild"), 18),
                            48, y + 6.5f, 3.7f, 0xFFC8E6C9, false);
                    y += 11;
                }
                y += 3;
            }
            // Conversion + orbes/packs/fragments
            JSONObject conversion = state.optJSONObject("conversion");
            text(c, "💱 Conversion et trésors", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            if (conversion != null) {
                text(c, "Aujourd'hui : " + conversion.optInt("count") + " conversion(s)"
                                + " • taux " + conversion.optLong("rate") + "🪙 = 1💎",
                        3, y + 4, 3.8f, 0xFFB9F6CA, false);
                y += 7;
            }
            long[] goldAmounts = {1000, 10000, 100000};
            for (int i = 0; i < goldAmounts.length; i++) {
                final long amount = goldAmounts[i];
                button(c, 3 + i * 32, y, 30, 10, amount + "🪙 → 💎", 0xFF3949AB,
                        () -> command("convert_gold", extra("amount", amount), true));
            }
            y += 13;
            long[] gemAmounts = {1, 10, 50};
            for (int i = 0; i < gemAmounts.length; i++) {
                final long amount = gemAmounts[i];
                button(c, 3 + i * 32, y, 30, 10, amount + "💎 → 🪙", 0xFF00897B,
                        () -> command("convert_gems", extra("amount", amount), true));
            }
            y += 13;
            button(c, 3, y, 30, 10, "🔮 Acheter des orbes", 0xFF8E24AA,
                    () -> command("buy_orbs", null, true));
            text(c, "🔮 " + state.optLong("orbs") + " orbes • 🧩 " + fragUniversal() + " fragments universels",
                    36, y + 6.5f, 3.9f, Color.WHITE, true);
            y += 13;
            String[] packs = {"petit", "moyen", "grand"};
            String[] packLabels = {"🎁 Pack petit", "🎁 Pack moyen", "🎁 Pack grand"};
            for (int i = 0; i < packs.length; i++) {
                final String pack = packs[i];
                button(c, 3 + i * 32, y, 30, 10, packLabels[i], 0xFFEF6C00,
                        () -> command("buy_pack", extra("pack", pack), true));
            }
            y += 13;
            JSONObject fragments = state.optJSONObject("fragments");
            JSONArray fragElements = fragments == null ? null : fragments.optJSONArray("elements");
            if (fragElements != null) {
                StringBuilder sb = new StringBuilder("🧩 Fragments par élément : ");
                for (int i = 0; i < Math.min(10, fragElements.length()); i++) {
                    if (i > 0) sb.append(" • ");
                    sb.append(elementName(i)).append(" ").append(fragElements.optLong(i));
                }
                text(c, trunc(sb.toString(), 58), 3, y + 4, 3.4f, 0xFFB9F6CA, false);
                y += 7;
                if (sb.length() > 58) {
                    text(c, trunc(sb.substring(58), 58), 3, y + 4, 3.4f, 0xFFB9F6CA, false);
                    y += 7;
                }
            }
            JSONObject stats2 = state.optJSONObject("stats");
            if (stats2 != null) {
                textCenter(c, "Captures " + stats2.optInt("captures")
                                + " • Donjons gagnés " + stats2.optInt("dungeons_won")
                                + " • Tournois " + stats2.optInt("tournament_wins")
                                + " • Dons guilde " + stats2.optInt("guild_donations")
                                + " • ✨ " + stats2.optInt("shiny_owned"),
                        50, y + 4, 3.5f, 0xFFFFE58A, false);
                y += 9;
            }
            text(c, "🎯 Quêtes du jour", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONArray quests = arr("quests");
            for (int i = 0; i < quests.length(); i++) {
                JSONObject q = quests.optJSONObject(i);
                if (q == null) continue;
                card(c, 3, y, 94, 14, 0xFF245C40);
                text(c, q.optString("name"), 6, y + 6, 4, Color.WHITE, true);
                text(c, q.optInt("progress") + "/" + q.optInt("goal")
                                + "  •  +" + q.optInt("gold") + "🪙"
                                + (q.optInt("gems") > 0 ? " +" + q.optInt("gems") + "💎" : ""),
                        6, y + 11.5f, 3.5f, 0xFFC8E6C9, false);
                boolean done = q.optInt("progress") >= q.optInt("goal") && !q.optBoolean("claimed");
                final String id = q.optString("id");
                button(c, 72, y + 3, 23, 8,
                        q.optBoolean("claimed") ? "✅ Fait" : done ? "🎁 Récupérer" : "En cours",
                        done ? 0xFF43A047 : 0xFF546E7A,
                        () -> command("quest_claim", extra("id", id), true));
                y += 16;
            }
            y += 2;
            text(c, "🎡 Roue, coffre et boutique (sans argent réel)", 3, y + 5, 5, Color.WHITE, true);
            y += 9;
            long wheelIn = state.optLong("wheel_ready_in");
            long chestIn = state.optLong("chest_ready_in");
            button(c, 3, y, 45, 11, wheelIn <= 0 ? "🎡 Tourner la roue !" : "🎡 Roue " + fmtTime(wheelIn),
                    wheelIn <= 0 ? 0xFF8E24AA : 0xFF546E7A, () -> command("wheel_spin", null, true));
            button(c, 52, y, 45, 11, chestIn <= 0 ? "🎁 Ouvrir le coffre !" : "🎁 Coffre " + fmtTime(chestIn),
                    chestIn <= 0 ? 0xFFEF6C00 : 0xFF546E7A, () -> command("chest_open", null, true));
            y += 14;
            button(c, 3, y, 45, 11, "🥚 Œuf " + elementName(shopElement) + " (toucher : changer)",
                    elementColor(shopElement) == 0xFFFFEE58 ? 0xFFEF6C00 : elementColor(shopElement),
                    () -> { shopElement = (shopElement + 1) % 10; invalidate(); });
            button(c, 52, y, 45, 11, "Acheter cet œuf", 0xFF43A047,
                    () -> command("buy_egg", extra("element", shopElement), true));
            y += 14;
            button(c, 3, y, 45, 11, "🍖 +250 nourriture", 0xFFEF6C00,
                    () -> command("buy_food", null, true));
            button(c, 52, y, 45, 11, "💎 1000🪙 → 1 gemme", 0xFF3949AB,
                    () -> command("exchange_gems", null, true));
            y += 16;
            text(c, "🧭 Expéditions", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            JSONArray expeditions = arr("expeditions");
            for (int i = 0; i < expeditions.length(); i++) {
                JSONObject e = expeditions.optJSONObject(i);
                if (e == null) continue;
                JSONObject d = dragonById(e.optInt("dragon_id"));
                card(c, 3, y, 94, 14, 0xFF283593);
                text(c, (d == null ? "Dragon" : d.optString("name")) + " — expédition "
                                + new String[]{"courte", "moyenne", "longue"}[Math.min(2, e.optInt("kind"))],
                        6, y + 6, 4.1f, Color.WHITE, true);
                long readyIn = e.optLong("ready_in");
                text(c, readyIn <= 0 ? "De retour !" : "Retour dans " + fmtTime(readyIn),
                        6, y + 11.5f, 3.6f, 0xFFC5CAE9, false);
                final int dragonId = e.optInt("dragon_id");
                button(c, 70, y + 3, 25, 8, readyIn <= 0 ? "🎁 Butin" : "⏳ Attendre",
                        readyIn <= 0 ? 0xFF43A047 : 0xFF546E7A,
                        () -> command("expedition_claim", extra("dragon_id", dragonId), true));
                y += 16;
            }
            JSONObject selected = dragonById(selectedDragon);
            textCenter(c, selected == null
                            ? "Choisis un dragon dans l'onglet Dragons, puis reviens ici."
                            : "Envoyer " + selected.optString("name") + " en expédition :",
                    50, y + 5, 4, 0xFFC8E6C9, false);
            y += 8;
            if (selected != null) {
                String[] kinds = {"Courte 5 min", "Moyenne 30 min", "Longue 2 h"};
                for (int k = 0; k < 3; k++) {
                    final int kind = k;
                    button(c, 3 + k * 32, y, 30, 10, kinds[k], 0xFF3949AB,
                            () -> command("expedition_start",
                                    extra("dragon_id", selectedDragon, "kind", kind), true));
                }
                y += 13;
            }
            y += 2;
            text(c, "👤 Profils (3 royaumes séparés)", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            for (int slot = 1; slot <= 3; slot++) {
                final int s = slot;
                button(c, 3 + (slot - 1) * 32, y, 30, 10,
                        (profileSlot == slot ? "✅ " : "") + "Profil " + slot,
                        profileSlot == slot ? 0xFF43A047 : 0xFF546E7A, () -> {
                            if (profileSlot != s) {
                                persist();
                                profileSlot = s;
                                prefs.edit().putInt("profile_slot", s).apply();
                                selectedDragon = -1;
                                loadProfile();
                                toastMsg = "Profil " + s + " chargé";
                                toastUntil = System.currentTimeMillis() + 3000;
                                invalidate();
                            }
                        });
            }
            y += 13;
            button(c, 3, y, 45, 10, "✏️ Nom du royaume", 0xFF00897B,
                    () -> textDialog("Nom du royaume", state.optString("profile"),
                            v -> command("set_profile", extra("profile", v), true)));
            button(c, 52, y, 45, 10, "📤 Partager la sauvegarde", 0xFF00897B, () -> {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, state.optString("save", "{}"));
                startActivity(Intent.createChooser(share, "Sauvegarde LeafDragons"));
            });
            y += 13;
            button(c, 3, y, 45, 10, "💾 Exporter JSON", 0xFF3949AB, MainActivity.this::exportSaveFile);
            button(c, 52, y, 45, 10, "📥 Importer JSON", 0xFF3949AB, MainActivity.this::importSaveFile);
            y += 15;
            text(c, "⚙️ Réglages", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            button(c, 3, y, 30, 10, soundOn() ? "🔊 Sons oui" : "🔇 Sons non", 0xFF546E7A,
                    () -> { prefs.edit().putBoolean("sound", !soundOn()).apply(); invalidate(); });
            button(c, 35, y, 30, 10, vibrationOn() ? "📳 Vibration oui" : "📴 Vibration non", 0xFF546E7A,
                    () -> { prefs.edit().putBoolean("vibration", !vibrationOn()).apply(); invalidate(); });
            button(c, 67, y, 30, 10, calmMode() ? "🌙 Mode calme oui" : "✨ Animations oui", 0xFF546E7A,
                    () -> { prefs.edit().putBoolean("calm", !calmMode()).apply(); invalidate(); });
            y += 13;
            button(c, 3, y, 45, 10, "🔤 Texte : " + Math.round(textScale() * 100) + " %", 0xFF546E7A,
                    () -> {
                        float next = textScale() >= 1.3f ? 0.9f : textScale() + 0.2f;
                        prefs.edit().putFloat("text_scale", next).apply();
                        invalidate();
                    });
            JSONObject worldSettings = state.optJSONObject("world");
            button(c, 52, y, 45, 10, worldSettings != null && worldSettings.optBoolean("notifications", true)
                            ? "🔔 Rappels événements oui" : "🔕 Rappels événements non", 0xFF546E7A,
                    () -> command("set_notifications", null, true));
            y += 13;
            button(c, 3, y, 45, 10, "🎨 Qualité graphique", 0xFF00897B, () -> command("set_quality", null, true));
            button(c, 52, y, 45, 10, "🗑️ Recommencer le royaume", 0xFFB71C1C,
                    () -> confirmDialog("Tout recommencer ?",
                            "Le royaume du profil " + profileSlot + " sera effacé. Les autres profils et LeafStudio2D ne sont pas touchés.",
                            () -> command("reset", extra("confirm", true), true)));
            y += 15;
            text(c, "📜 Journal du royaume", 3, y + 5, 5, Color.WHITE, true);
            y += 9;
            String journal = state.optString("journal", "");
            String[] lines = journal.split("\n");
            int from = Math.max(0, lines.length - 8);
            for (int i = from; i < lines.length; i++) {
                if (!lines[i].trim().isEmpty()) {
                    text(c, lines[i], 4, y + 4, 3.3f, 0xFFB9F6CA, false);
                    y += 5;
                }
            }
            y += 4;
            textCenter(c, "LeafDragons 3.0.0 — monde vivant simulé, C++ natif, aucun achat réel, aucune pub.",
                    50, y + 4, 3.4f, 0xFF81C784, false);
            return y + 9;
        }

        private boolean joystickTouch(MotionEvent event) {
            // Le joystick est prioritaire sur le défilement dans Explorer.
            if (screen != SCR_EXPLORE || state == null) return false;
            JSONObject encounter = state.optJSONObject("encounter");
            if (encounter != null && !encounter.isNull("species")) return false;
            float hUnits = getHeight() / u();
            float jx = 18, jy = hUnits - 30;
            float tx = event.getX() / u(), ty = event.getY() / u();
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                double dist = Math.hypot(tx - jx, ty - jy);
                if (dist > 15) return false;
                joyActive = true;
                dragged = true; // empêche le clic et le scroll
                updateJoystick(tx - jx, ty - jy);
                invalidate();
                return true;
            }
            if (!joyActive) return false;
            if (action == MotionEvent.ACTION_MOVE) {
                updateJoystick(tx - jx, ty - jy);
                invalidate();
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                joyActive = false;
                joyDx = 0; joyDy = 0;
                // Position finale envoyée à l'arrêt du joystick.
                command("explore_move", extra("x", avatarLocalX, "y", avatarLocalY), false);
                invalidate();
                return true;
            }
            return true;
        }
        private void updateJoystick(float dx, float dy) {
            double len = Math.hypot(dx, dy);
            double max = 9.0;
            if (len > max) { dx *= max / len; dy *= max / len; len = max; }
            joyDx = (float) (dx / max);
            joyDy = (float) (dy / max);
            if (Math.abs(joyDx) > 0.15f) faceDir = joyDx > 0 ? 1 : -1;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (joystickTouch(event)) return true;
            float x = event.getX(), y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = lastX = x; downY = lastY = y;
                    dragged = false;
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (screen == SCR_ARCHIPEL && event.getPointerCount() >= 2) {
                        pinchDist = (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
                        dragged = true;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (screen == SCR_ARCHIPEL && event.getPointerCount() >= 2 && pinchDist > 0) {
                        float nd = (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
                        camZoom = Math.max(0.55f, Math.min(2.6f, camZoom * nd / pinchDist));
                        pinchDist = nd; dragged = true; invalidate(); return true;
                    }
                    float dy = (lastY - y) / u();
                    if (Math.abs(y - downY) > 14 || Math.abs(x - downX) > 14) dragged = true;
                    if (dragged && screen == SCR_ARCHIPEL) {
                        camX = Math.max(-55f, Math.min(55f, camX + (x - lastX) / u()));
                        camY = Math.max(-45f, Math.min(45f, camY + (y - lastY) / u()));
                        invalidate();
                    } else if (dragged) {
                        scroll += dy;
                        if (scroll < 0) scroll = 0;
                        invalidate();
                    }
                    lastX = x; lastY = y;
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragged) {
                        // Buttons are stored in screen coordinates (see button()).
                        for (int i = buttons.size() - 1; i >= 0; i--) {
                            Btn b = buttons.get(i);
                            if (b.rect.contains(x, y)) {
                                b.action.run();
                                invalidate();
                                break;
                            }
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragged = false;
                    return true;
            }
            return super.onTouchEvent(event);
        }
    }
}
