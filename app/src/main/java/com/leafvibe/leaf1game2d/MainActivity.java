package com.leafvibe.leaf1game2d;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
            SCR_INTERIOR = 11, SCR_TITLES = 12, SCR_EVOLUTION = 13,
            SCR_SHOP = 14, SCR_CUSTOMIZE = 15; // écrans internes 4.0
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
    private int evolutionMode = 0;
    private String decorSelected = "";
    private String shopCategory = "Dragons";
    private int shopElementFilter = -1;
    private boolean shopOffersOnly = false;
    private long hatchAnimUntil = 0;
    private int hatchDragonId = -1;
    private float islandSceneTop = 19, islandSceneBottom = 105;
    private boolean islandPan = false;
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
    private void toast(String msg) {
        toastMsg = msg;
        toastUntil = System.currentTimeMillis() + 3800;
        if (view != null) view.invalidate();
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

        private int poseOverride = -1;
        private int applyMaterial(int color, int material) {
            switch (material) {
                case 1: return shiftHue(color, 25, 0.55f, 1.28f); // cristal
                case 2: return shiftHue(color, 0, 0.35f, 1.18f);  // métal
                case 3: return shiftHue(color, -8, 1.2f, 0.78f);  // lave
                case 4: return shiftHue(color, 12, 0.4f, 1.32f);  // glace
                case 5: return shiftHue(color, 40, 0.7f, 0.48f);  // ombre
                case 6: return 0xFFFFC107;                        // or
                case 7: return shiftHue(color, 0, 0.45f, 0.82f);  // pierre
                case 8: return shiftHue(color, 18, 0.5f, 1.35f);  // verre
                case 9: return shiftHue(color, 55, 0.75f, 0.95f); // esprit
                case 10: return shiftHue(color, 35, 1.45f, 1.25f);// néon
                case 11: return shiftHue(color, -18, 0.8f, 0.72f);// bois vivant
                default: return color;
            }
        }
        private Path bezier(float[][] pts) {
            // pts in design units, already scaled by caller via u() in coordinates
            Path p = new Path();
            p.moveTo(pts[0][0] * u(), pts[0][1] * u());
            for (int i = 1; i + 2 < pts.length; i += 3)
                p.cubicTo(pts[i][0] * u(), pts[i][1] * u(), pts[i + 1][0] * u(), pts[i + 1][1] * u(),
                        pts[i + 2][0] * u(), pts[i + 2][1] * u());
            return p;
        }
        private void strokeCurve(Canvas c, float x1, float y1, float cx1, float cy1,
                                 float cx2, float cy2, float x2, float y2, float width, int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(1.5f, width * u()));
            paint.setColor(color);
            Path p = new Path();
            p.moveTo(x1 * u(), y1 * u());
            p.cubicTo(cx1 * u(), cy1 * u(), cx2 * u(), cy2 * u(), x2 * u(), y2 * u());
            c.drawPath(p, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        private void drawWingOrganic(Canvas c, float ox, float oy, float s, int wingKind,
                                     float flap, int membrane, int bone, boolean far) {
            float a = far ? 0.62f : 1f;
            float tipX = ox - s * (far ? 1.05f : 1.25f);
            float tipY = oy - s * (far ? 0.95f : 1.12f) - flap;
            Path w = new Path();
            w.moveTo(ox * u(), oy * u());
            if (wingKind == 2) { // plume : lobes doux
                w.cubicTo((ox - s * 0.45f) * u(), (oy - s * 1.05f - flap) * u(),
                        (tipX + s * 0.25f) * u(), (tipY + s * 0.15f) * u(), tipX * u(), (tipY + s * 0.45f) * u());
                w.cubicTo((tipX + s * 0.38f) * u(), (oy - s * 0.28f) * u(),
                        (ox - s * 0.42f) * u(), (oy + s * 0.18f) * u(), ox * u(), (oy + s * 0.28f) * u());
            } else if (wingKind == 3) { // feuille
                w.cubicTo((ox - s * 0.75f) * u(), (oy - s * 1.05f - flap) * u(),
                        (tipX - s * 0.1f) * u(), (tipY + s * 0.55f) * u(), (ox - s * 0.28f) * u(), (oy + s * 0.42f) * u());
                w.cubicTo((ox - s * 0.62f) * u(), (oy - s * 0.05f) * u(), (ox - s * 0.25f) * u(), (oy - s * 0.28f) * u(), ox * u(), oy * u());
            } else if (wingKind == 4) { // libellule / cristal : deux membranes fines
                w.moveTo(ox * u(), oy * u());
                w.cubicTo((ox - s * 0.7f) * u(), (oy - s * 0.95f - flap) * u(), (tipX - s * 0.25f) * u(), (tipY + s * 0.3f) * u(), (ox - s * 0.35f) * u(), (oy - s * 0.12f) * u());
                w.cubicTo((ox - s * 0.85f) * u(), (oy - s * 0.25f) * u(), (tipX - s * 0.05f) * u(), (oy + s * 0.22f) * u(), (ox - s * 0.2f) * u(), (oy + s * 0.3f) * u());
                w.close();
            } else { // membrane festonnée
                w.cubicTo((ox - s * 0.38f) * u(), (oy - s * 0.92f - flap) * u(),
                        (tipX + s * 0.28f) * u(), (tipY - s * 0.08f) * u(), tipX * u(), tipY * u());
                w.cubicTo((tipX + s * 0.34f) * u(), (tipY + s * 0.42f) * u(),
                        (ox - s * 0.78f) * u(), (oy - s * 0.28f) * u(), (ox - s * 0.62f) * u(), (oy + s * 0.08f) * u());
                w.cubicTo((ox - s * 0.42f) * u(), (oy - s * 0.1f) * u(),
                        (ox - s * 0.3f) * u(), (oy + s * 0.3f) * u(), ox * u(), (oy + s * 0.34f) * u());
            }
            w.close();
            paint.setColor(membrane);
            paint.setAlpha((int) (225 * a));
            c.drawPath(w, paint);
            paint.setAlpha(255);
            // Doigts de l'aile
            for (int i = 0; i < 3; i++) {
                float fx = tipX + s * (0.08f + i * 0.3f);
                float fy = tipY + s * (0.05f + i * 0.3f);
                strokeCurve(c, ox, oy, (ox + fx) / 2, oy - s * 0.62f - flap * 0.7f,
                        (ox + fx) / 2, (oy + fy) / 2, fx, fy, s * 0.045f, bone);
            }
            strokeCurve(c, ox, oy, ox - s * 0.42f, oy - s * 0.9f - flap,
                    tipX + s * 0.3f, tipY - s * 0.05f, tipX, tipY, s * 0.07f, bone);
        }
        private void drawLegOrganic(Canvas c, float hipX, float hipY, float s, float swing,
                                    int color, int clawColor, boolean far) {
            float kneeX = hipX + s * 0.16f + swing;
            float kneeY = hipY + s * 0.42f;
            float footX = hipX + s * 0.3f + swing * 1.5f;
            float footY = hipY + s * 0.82f;
            int col = far ? shiftHue(color, 0, 1f, 0.72f) : color;
            strokeCurve(c, hipX, hipY, hipX - s * 0.08f, hipY + s * 0.28f, kneeX - s * 0.1f, kneeY - s * 0.12f, kneeX, kneeY, s * 0.3f, col);
            strokeCurve(c, kneeX, kneeY, kneeX + s * 0.02f, kneeY + s * 0.24f, footX - s * 0.12f, footY - s * 0.08f, footX, footY, s * 0.2f, col);
            paint.setColor(col);
            Path foot = bezier(new float[][]{{footX - s * 0.14f, footY - s * 0.06f},
                    {footX + s * 0.18f, footY - s * 0.14f}, {footX + s * 0.34f, footY + s * 0.02f}, {footX + s * 0.3f, footY + s * 0.1f},
                    {footX + s * 0.05f, footY + s * 0.14f}, {footX - s * 0.16f, footY + s * 0.1f}, {footX - s * 0.14f, footY - s * 0.06f}});
            foot.close(); c.drawPath(foot, paint);
            paint.setColor(clawColor);
            for (int i = 0; i < 3; i++) {
                float cxp = footX + s * (0.2f + i * 0.09f);
                Path claw = new Path();
                claw.moveTo(cxp * u(), (footY + s * 0.05f) * u());
                claw.quadTo((cxp + s * 0.14f) * u(), (footY + s * 0.08f) * u(), (cxp + s * 0.05f) * u(), (footY + s * 0.16f) * u());
                claw.close(); c.drawPath(claw, paint);
            }
        }

        /**
         * Dragon organique original 4.0 : silhouettes Bézier, cou/tête/museau,
         * ailes membraneuses, pattes/griffes, queue, ventre/écailles, motifs,
         * matériaux par zone, aura et animations. Aucun asset copié.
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
            int rarity = species.optInt("rarity");
            float colorShift = (float) species.optDouble("color_shift", 0);
            boolean shiny = dragon != null && dragon.optBoolean("shiny");
            int form = dragon == null ? 0 : dragon.optInt("form");
            int aura = dragon == null ? 0 : dragon.optInt("aura");
            int pose = poseOverride >= 0 ? poseOverride : (dragon == null ? 0 : dragon.optInt("anim_pose"));
            int mat1 = dragon != null && dragon.optInt("material1", -1) >= 0 ? dragon.optInt("material1")
                    : dragon != null && dragon.optInt("custom_material", -1) >= 0 ? dragon.optInt("custom_material")
                    : Math.abs(species.optInt("material", 0)) % 7;
            int mat2 = dragon == null ? 0 : Math.max(0, dragon.optInt("material2", 0));
            int mat3 = dragon == null ? 0 : Math.max(0, dragon.optInt("material3", 0));
            int main = shiftHue(elementColor(element), colorShift, 1f, 1f);
            int accent = shiftHue(elementColor2(element), colorShift * 0.7f, 1f, 1f);
            int third = shiftHue(accent, 55, 1.05f, 1.05f);
            if (dragon != null) {
                main = paletteColor(dragon.optInt("custom1"), main);
                accent = paletteColor(dragon.optInt("custom2"), accent);
                third = paletteColor(dragon.optInt("custom3"), third);
            }
            main = applyMaterial(main, mat1);
            accent = applyMaterial(accent, mat2);
            third = applyMaterial(third, mat3);
            if (shiny) { main = shiftHue(main, 140, 1.1f, 1.12f); accent = shiftHue(accent, 140, 1f, 1.1f); third = 0xFFFFD54F; }
            int formColor = form == 1 ? 0xFF29B6F6 : form == 2 ? 0xFFAB47BC : form == 3 ? 0xFFFF7043 : 0;
            if (form > 0) third = formColor;
            int outline = shiftHue(main, 0, 1.05f, 0.42f);
            long nowMs = System.currentTimeMillis();
            float t = calmMode() ? 0.22f : (nowMs % 2400) / 2400f;
            double ph = t * Math.PI * 2 + seed * 0.37;
            float s = size * (stage == 0 ? 0.66f : stage == 1 ? 0.85f : 1f) * (form > 0 ? 1.07f : 1f);
            float bob = 0, lean = 0, headLift = 0, wingSpread = 0;
            if (!calmMode()) {
                if (pose == 1) bob = (float) Math.abs(Math.sin(ph * 2)) * s * 0.07f;          // marche
                else if (pose == 2) { bob = (float) Math.abs(Math.sin(ph * 3.2)) * s * 0.12f; lean = s * 0.1f; } // course
                else if (pose == 3) { headLift = -s * 0.08f; lean = s * 0.06f; }              // souffle
                else if (pose == 4) { wingSpread = s * 0.22f; bob = s * 0.05f; }              // pose
                else if (pose == 6) bob = (float) Math.abs(Math.sin(ph * 2.4)) * s * 0.16f;   // heureux
                else if (pose == 7) { lean = s * 0.22f; wingSpread = s * 0.18f; }             // attaque
                else if (pose == 8) { lean = -s * 0.14f; bob = -s * 0.05f; }                  // blessé
                else bob = (float) Math.sin(ph) * s * 0.045f;                                 // repos
            }
            float breath = calmMode() ? 1f : 1f + (float) Math.sin(ph) * 0.018f;
            // Proportions selon morphologie et âge
            float bw = s * (body == 1 ? 0.86f : body == 3 ? 0.52f : body == 5 ? 0.95f : body == 4 ? 0.72f : 0.66f);
            float bh = s * (body == 2 ? 0.62f : body == 3 ? 0.66f : body == 5 ? 0.34f : 0.52f) * breath;
            float headS = s * (stage == 0 ? 0.52f : stage == 1 ? 0.44f : 0.4f) * (body == 2 ? 1.12f : body == 3 ? 0.88f : 1f);
            float neckLen = s * (body == 3 ? 0.62f : body == 5 ? 0.55f : 0.42f);
            float headX = bw * 0.72f + neckLen + lean;
            float headY = -bh * 1.28f + headLift + (pose == 5 ? s * 0.22f : 0);
            float dir = flip ? -1 : 1;
            c.save();
            c.translate(cx * u(), (cy - bob / u()) * u());
            c.scale(dir, 1);
            // Ombre au sol douce
            paint.setShader(null);
            paint.setColor(0x3D000000);
            c.drawOval(new RectF(-bw * 1.25f * u(), (bh + s * 0.42f) * u(), bw * 1.3f * u(), (bh + s * 0.72f) * u()), paint);
            // Aura / shiny / forme
            int halo = form > 0 ? formColor : shiny ? 0xFFFFD54F : aura > 0 ? paletteColor(aura, accent) : rarity >= 5 ? third : 0;
            if (halo != 0) {
                paint.setColor(halo); paint.setAlpha(40);
                c.drawCircle(0, -s * 0.25f * u(), s * 1.32f * u(), paint);
                paint.setAlpha(200);
                for (int i = 0; i < (calmMode() ? 4 : 9); i++) {
                    double a = ph * 0.7 + i * Math.PI * 2 / 9 + seed;
                    float px = (float) Math.cos(a) * s * 1.22f;
                    float py = -s * 0.25f + (float) Math.sin(a) * s * 1.02f;
                    c.drawCircle(px * u(), py * u(), s * (0.035f + (i % 3) * 0.014f) * u(), paint);
                }
                paint.setAlpha(255);
            }
            float flap = calmMode() ? 0 : (float) Math.sin(ph * (pose == 2 || pose == 4 ? 3.2 : 1.8)) * s * 0.13f + wingSpread;
            // Queue organique effilée, ondulante
            float tailWave = calmMode() ? 0 : (float) Math.sin(ph * 1.6 + 1.2) * s * 0.14f;
            float tailLen = s * (tailKind == 4 ? 1.45f : 1.28f);
            float tx = -bw - tailLen * 0.72f, ty = -s * 0.12f + tailWave;
            strokeCurve(c, -bw * 0.72f, bh * 0.28f, -bw - tailLen * 0.28f, bh * 0.72f,
                    -bw - tailLen * 0.62f, ty + s * 0.34f, tx, ty, s * 0.34f, shiftHue(main, 0, 1f, 0.88f));
            strokeCurve(c, -bw * 0.72f, bh * 0.12f, -bw - tailLen * 0.3f, bh * 0.45f,
                    -bw - tailLen * 0.62f, ty + s * 0.16f, tx, ty, s * 0.16f, main);
            // Embout de queue
            paint.setColor(third);
            if (tailKind == 1) {
                Path arrow = bezier(new float[][]{{tx + s * 0.08f, ty - s * 0.24f},
                        {tx - s * 0.3f, ty - s * 0.1f}, {tx - s * 0.42f, ty}, {tx - s * 0.3f, ty + s * 0.12f},
                        {tx - s * 0.05f, ty + s * 0.26f}, {tx + s * 0.1f, ty + s * 0.08f}, {tx + s * 0.08f, ty - s * 0.24f}});
                arrow.close(); c.drawPath(arrow, paint);
            } else if (tailKind == 2) {
                paint.setColor(0xFFFF7043);
                Path flame = bezier(new float[][]{{tx, ty + s * 0.2f},
                        {tx - s * 0.34f, ty + s * 0.05f}, {tx - s * 0.2f, ty - s * 0.28f}, {tx - s * 0.02f, ty - s * 0.42f},
                        {tx + s * 0.22f, ty - s * 0.12f}, {tx + s * 0.18f, ty + s * 0.14f}, {tx, ty + s * 0.2f}});
                flame.close(); c.drawPath(flame, paint);
                paint.setColor(0xFFFFCA28); c.drawCircle(tx * u(), ty * u(), s * 0.1f * u(), paint);
            } else if (tailKind == 3) {
                paint.setColor(0xFF80DEEA);
                Path cry = bezier(new float[][]{{tx, ty - s * 0.36f},
                        {tx + s * 0.2f, ty - s * 0.1f}, {tx + s * 0.16f, ty + s * 0.18f}, {tx, ty + s * 0.36f},
                        {tx - s * 0.18f, ty + s * 0.12f}, {tx - s * 0.16f, ty - s * 0.16f}, {tx, ty - s * 0.36f}});
                cry.close(); c.drawPath(cry, paint);
            } else if (tailKind == 4) {
                paint.setAlpha(205);
                Path fin = bezier(new float[][]{{tx, ty},
                        {tx - s * 0.42f, ty - s * 0.36f}, {tx - s * 0.3f, ty - s * 0.05f}, {tx - s * 0.46f, ty + s * 0.3f},
                        {tx - s * 0.14f, ty + s * 0.18f}, {tx + s * 0.05f, ty + s * 0.08f}, {tx, ty}});
                fin.close(); c.drawPath(fin, paint); paint.setAlpha(255);
            } else if (tailKind == 5) {
                c.drawCircle(tx * u(), ty * u(), s * 0.21f * u(), paint);
                paint.setColor(main);
                for (int i = 0; i < 5; i++) {
                    double a = i * Math.PI * 2 / 5 + 0.4;
                    c.drawCircle((tx + (float) Math.cos(a) * s * 0.2f) * u(), (ty + (float) Math.sin(a) * s * 0.2f) * u(), s * 0.065f * u(), paint);
                }
            } else {
                paint.setColor(0xFF66BB6A);
                Path leaf = bezier(new float[][]{{tx, ty + s * 0.18f},
                        {tx - s * 0.36f, ty + s * 0.1f}, {tx - s * 0.34f, ty - s * 0.26f}, {tx - s * 0.02f, ty - s * 0.34f},
                        {tx + s * 0.2f, ty - s * 0.08f}, {tx + s * 0.14f, ty + s * 0.14f}, {tx, ty + s * 0.18f}});
                leaf.close(); c.drawPath(leaf, paint);
            }
            // Aile lointaine + patte lointaine
            if (wingKind > 0 || form > 0)
                drawWingOrganic(c, -s * 0.12f, -bh * 0.62f, s * (stage == 0 ? 0.62f : 0.92f), wingKind, flap * 0.8f,
                        shiftHue(accent, 0, 1f, 0.78f), outline, true);
            float legSwing = calmMode() ? 0 : (pose == 1 ? (float) Math.sin(ph * 2) * s * 0.12f
                    : pose == 2 ? (float) Math.sin(ph * 3.2) * s * 0.2f : 0);
            if (body != 5) {
                drawLegOrganic(c, -bw * 0.52f, bh * 0.42f, s, -legSwing, main, third, true);
                drawLegOrganic(c, bw * 0.34f, bh * 0.42f, s, legSwing, main, third, true);
            }
            // Corps fuselé Bézier avec dégradé
            Path bodyPath = bezier(new float[][]{
                    {-bw, bh * 0.18f},
                    {-bw * 0.96f, -bh * 0.72f}, {-bw * 0.34f, -bh * 1.08f}, {bw * 0.18f, -bh * 0.98f},
                    {bw * 0.78f, -bh * 0.88f}, {bw * 1.08f, -bh * 0.28f}, {bw * 0.94f, bh * 0.34f},
                    {bw * 0.72f, bh * 0.92f}, {bw * 0.08f, bh * 1.08f}, {-bw * 0.42f, bh * 0.98f},
                    {-bw * 0.88f, bh * 0.88f}, {-bw * 1.06f, bh * 0.52f}, {-bw, bh * 0.18f}});
            bodyPath.close();
            paint.setShader(new LinearGradient(0, -bh * u(), 0, bh * u(),
                    shiftHue(main, 0, 0.92f, 1.22f), shiftHue(main, 0, 1.05f, 0.78f), Shader.TileMode.CLAMP));
            c.drawPath(bodyPath, paint);
            paint.setShader(null);
            // Motifs et écailles découpés dans le corps
            c.save();
            c.clipPath(bodyPath);
            paint.setColor(accent); paint.setAlpha(165);
            if (pattern == 1) {
                for (int i = 0; i < 4; i++) {
                    float px = -bw * 0.72f + i * bw * 0.42f;
                    Path stripe = bezier(new float[][]{{px, -bh}, {px + s * 0.16f, -bh * 0.4f}, {px + s * 0.05f, bh * 0.25f}, {px - s * 0.08f, bh * 0.7f},
                            {px - s * 0.2f, bh * 0.2f}, {px - s * 0.14f, -bh * 0.5f}, {px, -bh}});
                    stripe.close(); c.drawPath(stripe, paint);
                }
            } else if (pattern == 2) {
                paint.setColor(0xFFFFF59D);
                for (int i = 0; i < 7; i++) {
                    float px = (-0.75f + ((seed * (i + 3)) % 140) / 100f) * bw;
                    float py = (-0.8f + ((seed * (i + 7)) % 120) / 100f) * bh;
                    c.drawCircle(px * u(), py * u(), s * 0.045f * u(), paint);
                }
            } else if (pattern == 4) {
                for (int i = 0; i < 3; i++) {
                    float px = -bw * 0.5f + i * bw * 0.5f, py = -bh * 0.3f;
                    Path dia = bezier(new float[][]{{px, py - s * 0.16f}, {px + s * 0.13f, py - s * 0.05f}, {px + s * 0.12f, py + s * 0.08f}, {px, py + s * 0.17f},
                            {px - s * 0.12f, py + s * 0.06f}, {px - s * 0.12f, py - s * 0.07f}, {px, py - s * 0.16f}});
                    dia.close(); c.drawPath(dia, paint);
                }
            } else {
                for (int i = 0; i < 4 + seed % 3; i++) {
                    float px = (-0.78f + ((seed * (i + 3)) % 145) / 100f) * bw;
                    float py = (-0.82f + ((seed * (i + 7)) % 110) / 100f) * bh;
                    c.drawOval(new RectF((px - s * 0.1f) * u(), (py - s * 0.07f) * u(), (px + s * 0.1f) * u(), (py + s * 0.07f) * u()), paint);
                }
            }
            paint.setAlpha(255);
            // Écailles en arcs
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, s * 0.028f * u()));
            paint.setColor(0x553E2723);
            for (int row = 0; row < 3; row++) for (int col = 0; col < 5; col++) {
                float sx = -bw * 0.72f + col * bw * 0.36f + (row % 2) * bw * 0.15f;
                float sy = -bh * 0.55f + row * bh * 0.48f;
                c.drawArc(new RectF((sx - s * 0.14f) * u(), (sy - s * 0.1f) * u(),
                        (sx + s * 0.14f) * u(), (sy + s * 0.17f) * u()), 15, 150, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            // Reflet dos
            paint.setColor(0x40FFFFFF);
            Path shine = bezier(new float[][]{{-bw * 0.72f, -bh * 0.72f},
                    {-bw * 0.2f, -bh * 1.02f}, {bw * 0.42f, -bh * 0.92f}, {bw * 0.55f, -bh * 0.62f},
                    {bw * 0.05f, -bh * 0.52f}, {-bw * 0.48f, -bh * 0.42f}, {-bw * 0.72f, -bh * 0.72f}});
            shine.close(); c.drawPath(shine, paint);
            c.restore();
            // Contour doux
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, s * 0.04f * u()));
            paint.setColor(outline);
            c.drawPath(bodyPath, paint);
            paint.setStyle(Paint.Style.FILL);
            // Ventre en plaques arrondies
            paint.setColor(accent); paint.setAlpha(232);
            Path belly = bezier(new float[][]{{-bw * 0.38f, bh * 0.88f},
                    {-bw * 0.18f, bh * 0.18f}, {bw * 0.28f, -bh * 0.18f}, {bw * 0.62f, bh * 0.08f},
                    {bw * 0.72f, bh * 0.58f}, {bw * 0.28f, bh * 1.0f}, {-bw * 0.38f, bh * 0.88f}});
            belly.close(); c.drawPath(belly, paint); paint.setAlpha(255);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, s * 0.03f * u()));
            paint.setColor(shiftHue(accent, 0, 1f, 0.62f));
            for (int i = 0; i < 3; i++) {
                float yy = bh * (0.18f + i * 0.28f);
                Path line = new Path();
                line.moveTo((-bw * 0.18f + i * bw * 0.08f) * u(), yy * u());
                line.quadTo((bw * 0.22f) * u(), (yy + bh * 0.16f) * u(), (bw * 0.6f - i * bw * 0.05f) * u(), (yy - bh * 0.02f) * u());
                c.drawPath(line, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            // Crête dorsale courbe
            if (pattern == 5 || rarity >= 4 || form > 0) {
                paint.setColor(third);
                for (int i = 0; i < 5; i++) {
                    float px = -bw * 0.78f + i * bw * 0.38f;
                    float py = -bh * (0.82f - Math.abs(i - 2) * 0.1f);
                    Path spike = bezier(new float[][]{{px, py},
                            {px + s * 0.05f, py - s * 0.3f}, {px + s * 0.16f, py - s * 0.34f}, {px + s * 0.22f, py - s * 0.18f},
                            {px + s * 0.24f, py + s * 0.02f}, {px + s * 0.1f, py + s * 0.05f}, {px, py}});
                    spike.close(); c.drawPath(spike, paint);
                }
            }
            // Pattes proches
            if (body != 5) {
                drawLegOrganic(c, -bw * 0.34f, bh * 0.5f, s, legSwing, main, third, false);
                drawLegOrganic(c, bw * 0.52f, bh * 0.5f, s, -legSwing, main, third, false);
            } else {
                // Corps serpent : anneaux
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1.2f, s * 0.04f * u()));
                paint.setColor(outline);
                for (int i = 0; i < 4; i++) {
                    float px = -bw * 0.6f + i * bw * 0.42f;
                    c.drawArc(new RectF((px - s * 0.12f) * u(), -bh * u(), (px + s * 0.12f) * u(), bh * u()), 70, 220, false, paint);
                }
                paint.setStyle(Paint.Style.FILL);
            }
            // Cou épais courbé
            strokeCurve(c, bw * 0.58f, -bh * 0.42f, bw * 0.92f, -bh * 0.95f,
                    headX - headS * 0.55f, headY + headS * 0.55f, headX - headS * 0.25f, headY + headS * 0.3f,
                    s * (body == 3 ? 0.34f : 0.44f), main);
            strokeCurve(c, bw * 0.66f, -bh * 0.18f, bw * 0.98f, -bh * 0.62f,
                    headX - headS * 0.4f, headY + headS * 0.62f, headX - headS * 0.08f, headY + headS * 0.48f,
                    s * 0.2f, accent);
            // Aile proche par-dessus le dos
            if (wingKind > 0 || form > 0)
                drawWingOrganic(c, s * 0.02f, -bh * 0.66f, s * (stage == 0 ? 0.7f : 1.02f), wingKind, flap,
                        accent, outline, false);
            // Tête organique : crâne + museau + mâchoire
            Path head = bezier(new float[][]{
                    {headX - headS * 0.72f, headY + headS * 0.28f},
                    {headX - headS * 0.86f, headY - headS * 0.42f}, {headX - headS * 0.34f, headY - headS * 0.92f}, {headX + headS * 0.18f, headY - headS * 0.88f},
                    {headX + headS * 0.72f, headY - headS * 0.72f}, {headX + headS * 1.28f, headY - headS * 0.34f}, {headX + headS * 1.42f, headY + headS * 0.02f},
                    {headX + headS * 1.3f, headY + headS * 0.34f}, {headX + headS * 0.72f, headY + headS * 0.52f}, {headX + headS * 0.3f, headY + headS * 0.72f},
                    {headX - headS * 0.28f, headY + headS * 0.78f}, {headX - headS * 0.66f, headY + headS * 0.62f}, {headX - headS * 0.72f, headY + headS * 0.28f}});
            head.close();
            paint.setShader(new LinearGradient(0, (headY - headS) * u(), 0, (headY + headS) * u(),
                    shiftHue(main, 0, 0.92f, 1.24f), shiftHue(main, 0, 1.05f, 0.82f), Shader.TileMode.CLAMP));
            c.drawPath(head, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, s * 0.038f * u()));
            paint.setColor(outline);
            c.drawPath(head, paint);
            paint.setStyle(Paint.Style.FILL);
            // Museau clair + joue
            paint.setColor(accent); paint.setAlpha(220);
            Path snout = bezier(new float[][]{{headX + headS * 0.42f, headY - headS * 0.28f},
                    {headX + headS * 0.95f, headY - headS * 0.42f}, {headX + headS * 1.36f, headY - headS * 0.12f}, {headX + headS * 1.34f, headY + headS * 0.24f},
                    {headX + headS * 0.95f, headY + headS * 0.48f}, {headX + headS * 0.5f, headY + headS * 0.34f}, {headX + headS * 0.42f, headY - headS * 0.28f}});
            snout.close(); c.drawPath(snout, paint); paint.setAlpha(255);
            paint.setColor(0x55FF8A80);
            c.drawOval(new RectF((headX - headS * 0.28f) * u(), (headY + headS * 0.08f) * u(),
                    (headX + headS * 0.22f) * u(), (headY + headS * 0.42f) * u()), paint);
            // Oreille / frange
            paint.setColor(third); paint.setAlpha(225);
            Path ear = bezier(new float[][]{{headX - headS * 0.52f, headY - headS * 0.18f},
                    {headX - headS * 1.18f, headY - headS * 0.72f}, {headX - headS * 1.34f, headY - headS * 0.22f}, {headX - headS * 1.12f, headY + headS * 0.28f},
                    {headX - headS * 0.82f, headY + headS * 0.52f}, {headX - headS * 0.58f, headY + headS * 0.3f}, {headX - headS * 0.52f, headY - headS * 0.18f}});
            ear.close(); c.drawPath(ear, paint); paint.setAlpha(255);
            // Cornes courbées
            float horn = s * (0.2f + stage * 0.16f) * (form > 0 ? 1.45f : 1f);
            paint.setColor(form > 0 ? formColor : third);
            if (hornKind == 1 || hornKind == 2 || form > 0) {
                int count = hornKind == 2 || form > 0 ? 2 : 1;
                for (int i = 0; i < count; i++) {
                    float hx = headX - headS * (0.38f - i * 0.52f);
                    float hy = headY - headS * 0.72f;
                    Path hpath = bezier(new float[][]{{hx, hy},
                            {hx - horn * 0.42f, hy - horn * 0.72f}, {hx - horn * 0.62f, hy - horn * 1.05f}, {hx - horn * 0.38f, hy - horn * 1.18f},
                            {hx - horn * 0.05f, hy - horn * 0.72f}, {hx + headS * 0.34f, hy - headS * 0.18f}, {hx + headS * 0.42f, hy + headS * 0.05f},
                            {hx + headS * 0.12f, hy + headS * 0.12f}, {hx - headS * 0.08f, hy + headS * 0.1f}, {hx, hy}});
                    hpath.close(); c.drawPath(hpath, paint);
                }
            } else if (hornKind == 3) {
                strokeCurve(c, headX - headS * 0.3f, headY - headS * 0.78f,
                        headX - headS * 0.62f, headY - headS * 0.78f - horn * 0.7f,
                        headX - headS * 0.5f, headY - headS * 0.78f - horn, headX - headS * 0.72f, headY - headS * 0.85f - horn * 1.25f,
                        s * 0.07f, third);
                strokeCurve(c, headX - headS * 0.48f, headY - headS * 0.85f - horn * 0.55f,
                        headX - headS * 0.2f, headY - headS * 0.9f - horn * 0.8f,
                        headX - headS * 0.05f, headY - headS * 0.95f - horn, headX + headS * 0.08f, headY - headS - horn * 1.15f,
                        s * 0.055f, third);
            } else if (hornKind == 4) {
                for (int i = 0; i < 3; i++) {
                    float hx = headX - headS * 0.55f + i * headS * 0.5f;
                    float hy = headY - headS * 0.76f;
                    Path spike = bezier(new float[][]{{hx, hy},
                            {hx + headS * 0.08f, hy - horn * 0.72f}, {hx + headS * 0.24f, hy - horn * 0.82f}, {hx + headS * 0.34f, hy - horn * 0.4f},
                            {hx + headS * 0.4f, hy + headS * 0.04f}, {hx + headS * 0.16f, hy + headS * 0.1f}, {hx, hy}});
                    spike.close(); c.drawPath(spike, paint);
                }
            } else if (stage == 2) {
                // Petite crête adulte même sans cornes
                for (int i = 0; i < 3; i++) {
                    float hx = headX - headS * 0.45f + i * headS * 0.42f;
                    paint.setColor(third);
                    c.drawOval(new RectF(hx * u(), (headY - headS * 1.02f) * u(),
                            (hx + headS * 0.34f) * u(), (headY - headS * 0.68f) * u()), paint);
                }
            }
            // Œil expressif, paupière, clignement
            boolean blink = !calmMode() && (nowMs + seed * 137L) % 3400 < 130;
            float eyeX = headX + headS * 0.18f, eyeY = headY - headS * 0.28f;
            float eyeR = headS * (stage == 0 ? 0.34f : 0.29f);
            if (pose == 5 || blink) {
                strokeCurve(c, eyeX - eyeR, eyeY, eyeX - eyeR * 0.3f, eyeY + eyeR * 0.45f,
                        eyeX + eyeR * 0.4f, eyeY + eyeR * 0.45f, eyeX + eyeR, eyeY, s * 0.045f, outline);
                if (pose == 5) {
                    paint.setColor(0xFF90CAF9);
                    paint.setTextSize(s * 0.42f * u()); paint.setFakeBoldText(true);
                    c.drawText("Z", (headX + headS * 0.75f) * u(), (headY - headS * 0.95f - bob) * u(), paint);
                    paint.setFakeBoldText(false);
                }
            } else {
                paint.setColor(Color.WHITE);
                c.drawOval(new RectF((eyeX - eyeR) * u(), (eyeY - eyeR * 1.08f) * u(),
                        (eyeX + eyeR) * u(), (eyeY + eyeR * 1.08f) * u()), paint);
                paint.setColor(shiny ? 0xFF6A1B9A : shiftHue(elementColor(element), 0, 1.1f, 0.75f));
                c.drawOval(new RectF((eyeX - eyeR * 0.58f) * u(), (eyeY - eyeR * 0.78f) * u(),
                        (eyeX + eyeR * 0.62f) * u(), (eyeY + eyeR * 0.78f) * u()), paint);
                paint.setColor(0xFF1A1A2E);
                c.drawOval(new RectF((eyeX - eyeR * 0.26f) * u(), (eyeY - eyeR * 0.58f) * u(),
                        (eyeX + eyeR * 0.34f) * u(), (eyeY + eyeR * 0.58f) * u()), paint);
                paint.setColor(Color.WHITE);
                c.drawCircle((eyeX + eyeR * 0.22f) * u(), (eyeY - eyeR * 0.42f) * u(), eyeR * 0.2f * u(), paint);
                c.drawCircle((eyeX - eyeR * 0.18f) * u(), (eyeY + eyeR * 0.32f) * u(), eyeR * 0.1f * u(), paint);
                // Paupière supérieure
                strokeCurve(c, eyeX - eyeR * 1.02f, eyeY - eyeR * 0.55f,
                        eyeX - eyeR * 0.3f, eyeY - eyeR * 1.22f, eyeX + eyeR * 0.55f, eyeY - eyeR * 1.18f,
                        eyeX + eyeR * 1.02f, eyeY - eyeR * 0.45f, s * 0.055f, outline);
            }
            // Narine, bouche, dent
            paint.setColor(outline);
            c.drawOval(new RectF((headX + headS * 1.08f) * u(), (headY + headS * 0.02f) * u(),
                    (headX + headS * 1.22f) * u(), (headY + headS * 0.16f) * u()), paint);
            float mouthOpen = pose == 3 || pose == 7 ? headS * 0.34f : pose == 6 ? headS * 0.2f : headS * 0.06f;
            strokeCurve(c, headX + headS * 0.52f, headY + headS * 0.34f,
                    headX + headS * 0.9f, headY + headS * 0.34f + mouthOpen,
                    headX + headS * 1.18f, headY + headS * 0.3f + mouthOpen * 0.6f,
                    headX + headS * 1.36f, headY + headS * 0.2f, s * 0.04f, outline);
            if (stage >= 1) {
                paint.setColor(Color.WHITE);
                Path tooth = new Path();
                tooth.moveTo((headX + headS * 1.02f) * u(), (headY + headS * 0.36f + mouthOpen * 0.5f) * u());
                tooth.lineTo((headX + headS * 1.14f) * u(), (headY + headS * 0.36f + mouthOpen * 0.5f) * u());
                tooth.lineTo((headX + headS * 1.08f) * u(), (headY + headS * 0.56f + mouthOpen * 0.5f) * u());
                tooth.close(); c.drawPath(tooth, paint);
            }
            // Souffle élémentaire
            if (pose == 3 || pose == 7) {
                int breathColor = elementColor(element);
                for (int i = 0; i < (calmMode() ? 5 : 14); i++) {
                    float dist = headS * (1.55f + i * 0.22f);
                    float spread = (float) Math.sin(ph * 3 + i * 1.7) * headS * (0.08f + i * 0.045f);
                    paint.setColor(i % 3 == 0 ? Color.WHITE : breathColor);
                    paint.setAlpha(Math.max(35, 225 - i * 14));
                    c.drawCircle((headX + dist) * u(), (headY + headS * 0.22f + spread) * u(),
                            headS * (0.1f + i * 0.035f) * u(), paint);
                }
                paint.setAlpha(255);
            }
            if (pose == 6) {
                paint.setColor(0xFFEC407A);
                paint.setTextSize(s * 0.4f * u());
                c.drawText("♥", (headX - headS * 0.2f) * u(), (headY - headS * 1.25f - bob) * u(), paint);
            }
            // Symbole de forme
            if (form > 0) {
                paint.setColor(formColor);
                paint.setTextSize(s * 0.5f * u());
                paint.setFakeBoldText(true);
                paint.setTextAlign(Paint.Align.CENTER);
                c.drawText(form == 1 ? "X" : form == 2 ? "Y" : "Z", -bw * 0.1f * u(), bh * 0.28f * u(), paint);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setFakeBoldText(false);
            }
            paint.setShader(null);
            paint.setAlpha(255);
            c.restore();
        }

        private void drawPerson(Canvas c, float cx, float cy, float size, JSONObject bot, boolean bubble) {
            int seed = bot == null ? 7 : bot.optInt("avatar_seed", 7);
            int[] skins = {0xFFFFCC99, 0xFFF1C27D, 0xFFE0AC69, 0xFFC68642, 0xFF8D5524};
            int[] hairs = {0xFF3E2723, 0xFF6D4C41, 0xFFFFCA28, 0xFFEF5350, 0xFF42A5F5, 0xFFAB47BC, 0xFF26A69A, 0xFFECEFF1};
            int skin = skins[Math.abs(seed) % skins.length];
            int hair = hairs[Math.abs(seed / 3) % hairs.length];
            int clothes = paletteColor(1 + Math.abs(seed / 5) % 12, 0xFF43A047);
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 1600) / 1600f;
            float walk = calmMode() ? 0 : (float) Math.sin(t * Math.PI * 4 + seed) * size * 0.08f;
            float bob = calmMode() ? 0 : (float) Math.abs(Math.sin(t * Math.PI * 4 + seed)) * size * 0.05f;
            paint.setColor(0x3D000000);
            c.drawOval(new RectF((cx - size * 0.42f) * u(), (cy + size * 0.82f) * u(),
                    (cx + size * 0.42f) * u(), (cy + size * 1.02f) * u()), paint);
            // Jambes + chaussures
            strokeCurve(c, cx - size * 0.16f, cy + size * 0.42f, cx - size * 0.2f, cy + size * 0.62f,
                    cx - size * 0.18f + walk, cy + size * 0.78f, cx - size * 0.16f + walk, cy + size * 0.9f, size * 0.16f, 0xFF37474F);
            strokeCurve(c, cx + size * 0.16f, cy + size * 0.42f, cx + size * 0.2f, cy + size * 0.62f,
                    cx + size * 0.18f - walk, cy + size * 0.78f, cx + size * 0.16f - walk, cy + size * 0.9f, size * 0.16f, 0xFF37474F);
            // Corps / tenue
            paint.setColor(clothes);
            Path body = bezier(new float[][]{{cx - size * 0.34f, cy + size * 0.48f},
                    {cx - size * 0.42f, cy - size * 0.05f}, {cx - size * 0.22f, cy - size * 0.34f}, {cx, cy - size * 0.38f},
                    {cx + size * 0.28f, cy - size * 0.34f}, {cx + size * 0.42f, cy - size * 0.02f}, {cx + size * 0.34f, cy + size * 0.48f},
                    {cx + size * 0.12f, cy + size * 0.58f}, {cx - size * 0.14f, cy + size * 0.58f}, {cx - size * 0.34f, cy + size * 0.48f}});
            body.close(); c.drawPath(body, paint);
            paint.setColor(0xFFFFFFFF); paint.setAlpha(210);
            c.drawCircle(cx * u(), (cy + size * 0.08f) * u(), size * 0.13f * u(), paint);
            paint.setAlpha(255);
            // Bras
            strokeCurve(c, cx - size * 0.32f, cy - size * 0.18f, cx - size * 0.52f, cy + size * 0.05f,
                    cx - size * 0.5f - walk, cy + size * 0.3f, cx - size * 0.44f - walk, cy + size * 0.42f, size * 0.15f, clothes);
            strokeCurve(c, cx + size * 0.32f, cy - size * 0.18f, cx + size * 0.52f, cy + size * 0.05f,
                    cx + size * 0.5f + walk, cy + size * 0.3f, cx + size * 0.44f + walk, cy + size * 0.42f, size * 0.15f, clothes);
            paint.setColor(skin);
            c.drawCircle((cx - size * 0.44f - walk) * u(), (cy + size * 0.44f) * u(), size * 0.11f * u(), paint);
            c.drawCircle((cx + size * 0.44f + walk) * u(), (cy + size * 0.44f) * u(), size * 0.11f * u(), paint);
            // Tête
            float hy = cy - size * 0.72f - bob;
            paint.setColor(skin);
            c.drawCircle(cx * u(), hy * u(), size * 0.42f * u(), paint);
            // Cheveux / chapeau selon graine
            paint.setColor(hair);
            if (seed % 4 == 0) {
                c.drawArc(new RectF((cx - size * 0.46f) * u(), (hy - size * 0.48f) * u(),
                        (cx + size * 0.46f) * u(), (hy + size * 0.18f) * u()), 180, 180, true, paint);
                c.drawRoundRect(new RectF((cx - size * 0.55f) * u(), (hy - size * 0.18f) * u(),
                        (cx + size * 0.55f) * u(), (hy - size * 0.02f) * u()), size * 0.08f * u(), size * 0.08f * u(), paint);
            } else {
                Path hairPath = bezier(new float[][]{{cx - size * 0.44f, hy + size * 0.05f},
                        {cx - size * 0.48f, hy - size * 0.42f}, {cx - size * 0.1f, hy - size * 0.58f}, {cx + size * 0.22f, hy - size * 0.5f},
                        {cx + size * 0.48f, hy - size * 0.34f}, {cx + size * 0.44f, hy + size * 0.08f}, {cx + size * 0.24f, hy - size * 0.12f},
                        {cx, hy + size * 0.02f}, {cx - size * 0.24f, hy - size * 0.14f}, {cx - size * 0.44f, hy + size * 0.05f}});
                hairPath.close(); c.drawPath(hairPath, paint);
            }
            // Visage
            paint.setColor(0xFF263238);
            c.drawCircle((cx - size * 0.15f) * u(), hy * u(), size * 0.045f * u(), paint);
            c.drawCircle((cx + size * 0.15f) * u(), hy * u(), size * 0.045f * u(), paint);
            strokeCurve(c, cx - size * 0.12f, hy + size * 0.16f, cx - size * 0.04f, hy + size * 0.26f,
                    cx + size * 0.06f, hy + size * 0.26f, cx + size * 0.13f, hy + size * 0.15f, size * 0.035f, 0xFF6D4C41);
            paint.setColor(0x55FF8A80);
            c.drawCircle((cx - size * 0.28f) * u(), (hy + size * 0.14f) * u(), size * 0.09f * u(), paint);
            c.drawCircle((cx + size * 0.28f) * u(), (hy + size * 0.14f) * u(), size * 0.09f * u(), paint);
            if (bubble && bot != null) {
                String line = trunc(bot.optString("dialogue", "Salut !"), 26);
                float bw = Math.max(22, line.length() * 1.55f);
                float bx = Math.max(2, Math.min(98 - bw, cx - bw / 2));
                float by = hy - size * 1.55f - 7;
                card(c, bx, by, bw, 7, 0xF2FFFFFF);
                paint.setColor(0xF2FFFFFF);
                Path tail = new Path();
                tail.moveTo((cx - 1.2f) * u(), (by + 7) * u());
                tail.lineTo(cx * u(), (by + 9.2f) * u());
                tail.lineTo((cx + 1.2f) * u(), (by + 7) * u());
                tail.close(); c.drawPath(tail, paint);
                textCenter(c, line, bx + bw / 2, by + 4.7f, 2.7f, 0xFF263238, true);
            }
        }
        private void drawTree(Canvas c, float x, float y, float s, int leafColor) {
            strokeCurve(c, x, y, x - s * 0.08f, y - s * 0.45f, x + s * 0.05f, y - s * 0.7f, x, y - s * 0.95f, s * 0.16f, 0xFF6D4C41);
            paint.setColor(leafColor);
            c.drawCircle((x - s * 0.34f) * u(), (y - s * 1.05f) * u(), s * 0.42f * u(), paint);
            c.drawCircle((x + s * 0.34f) * u(), (y - s * 1.05f) * u(), s * 0.42f * u(), paint);
            c.drawCircle(x * u(), (y - s * 1.38f) * u(), s * 0.52f * u(), paint);
            paint.setColor(0x55FFFFFF);
            c.drawCircle((x - s * 0.18f) * u(), (y - s * 1.5f) * u(), s * 0.18f * u(), paint);
        }
        private void drawHabitatParcel(Canvas c, float cx, float cy, float w, JSONObject hab) {
            int e = hab.optInt("element");
            int lvl = hab.optInt("level");
            int col = elementColor(e), col2 = elementColor2(e);
            // Socle isométrique
            paint.setColor(lvl > 0 ? shiftHue(col, 0, 0.75f, 0.72f) : 0xFF78909C);
            Path base = new Path();
            base.moveTo(cx * u(), (cy - w * 0.34f) * u());
            base.lineTo((cx + w * 0.55f) * u(), cy * u());
            base.lineTo(cx * u(), (cy + w * 0.34f) * u());
            base.lineTo((cx - w * 0.55f) * u(), cy * u());
            base.close(); c.drawPath(base, paint);
            paint.setColor(lvl > 0 ? shiftHue(col, 0, 0.65f, 1.12f) : 0xFFB0BEC5);
            Path top = new Path();
            top.moveTo(cx * u(), (cy - w * 0.42f) * u());
            top.lineTo((cx + w * 0.55f) * u(), (cy - w * 0.08f) * u());
            top.lineTo(cx * u(), (cy + w * 0.26f) * u());
            top.lineTo((cx - w * 0.55f) * u(), (cy - w * 0.08f) * u());
            top.close(); c.drawPath(top, paint);
            if (lvl <= 0) {
                textCenter(c, "🔒", cx, cy + 1, 4.2f, Color.WHITE, true);
                textCenter(c, elementName(e) + " " + hab.optInt("buy_cost") + "🪙", cx, cy + w * 0.42f, 2.7f, Color.WHITE, true);
                return;
            }
            // Thème par élément
            switch (e) {
                case 0: // feu
                    paint.setColor(0xFF4E342E);
                    c.drawOval(new RectF((cx - w * 0.34f) * u(), (cy - w * 0.2f) * u(), (cx + w * 0.1f) * u(), (cy + w * 0.08f) * u()), paint);
                    paint.setColor(0xFFFF7043);
                    c.drawCircle((cx - w * 0.16f) * u(), (cy - w * 0.12f) * u(), w * 0.09f * u(), paint);
                    paint.setColor(0xFFFFCA28);
                    c.drawCircle((cx - w * 0.16f) * u(), (cy - w * 0.16f) * u(), w * 0.05f * u(), paint);
                    break;
                case 1: // eau
                    paint.setColor(0xFF29B6F6);
                    c.drawOval(new RectF((cx - w * 0.42f) * u(), (cy - w * 0.24f) * u(), (cx + w * 0.28f) * u(), (cy + w * 0.14f) * u()), paint);
                    paint.setColor(0xAAFFFFFF);
                    c.drawOval(new RectF((cx - w * 0.3f) * u(), (cy - w * 0.18f) * u(), (cx - w * 0.02f) * u(), (cy - w * 0.05f) * u()), paint);
                    break;
                case 2:
                    drawTree(c, cx - w * 0.34f, cy + w * 0.08f, w * 0.34f, 0xFF43A047);
                    drawTree(c, cx + w * 0.38f, cy + w * 0.1f, w * 0.26f, 0xFF66BB6A);
                    break;
                case 3:
                    paint.setColor(0xFF8D6E63);
                    c.drawCircle((cx - w * 0.3f) * u(), (cy - w * 0.08f) * u(), w * 0.18f * u(), paint);
                    c.drawCircle((cx + w * 0.34f) * u(), (cy - w * 0.02f) * u(), w * 0.14f * u(), paint);
                    break;
                case 4:
                    paint.setColor(0xFFFFEE58);
                    Path bolt = new Path();
                    bolt.moveTo((cx - w * 0.3f) * u(), (cy - w * 0.42f) * u());
                    bolt.lineTo((cx - w * 0.42f) * u(), (cy - w * 0.05f) * u());
                    bolt.lineTo((cx - w * 0.28f) * u(), (cy - w * 0.05f) * u());
                    bolt.lineTo((cx - w * 0.38f) * u(), (cy + w * 0.22f) * u());
                    bolt.lineTo((cx - w * 0.12f) * u(), (cy - w * 0.14f) * u());
                    bolt.lineTo((cx - w * 0.26f) * u(), (cy - w * 0.14f) * u());
                    bolt.close(); c.drawPath(bolt, paint);
                    break;
                case 5:
                    paint.setColor(0xFFE1F5FE);
                    Path ice = new Path();
                    ice.moveTo((cx - w * 0.38f) * u(), (cy + w * 0.1f) * u());
                    ice.lineTo((cx - w * 0.24f) * u(), (cy - w * 0.42f) * u());
                    ice.lineTo((cx - w * 0.05f) * u(), (cy + w * 0.1f) * u());
                    ice.close(); c.drawPath(ice, paint);
                    break;
                case 6:
                    paint.setColor(0xFFFFF59D);
                    for (int i = 0; i < 5; i++)
                        c.drawCircle((cx - w * 0.36f + i * w * 0.18f) * u(), (cy - w * 0.12f + (i % 2) * w * 0.14f) * u(), w * 0.045f * u(), paint);
                    drawTree(c, cx + w * 0.4f, cy + w * 0.1f, w * 0.24f, 0xFFAED581);
                    break;
                case 7:
                    paint.setColor(0xFF4527A0); paint.setAlpha(170);
                    c.drawOval(new RectF((cx - w * 0.44f) * u(), (cy - w * 0.3f) * u(), (cx + w * 0.3f) * u(), (cy + w * 0.16f) * u()), paint);
                    paint.setAlpha(255);
                    break;
                case 8:
                    paint.setColor(0xFF90A4AE);
                    c.drawCircle((cx - w * 0.32f) * u(), (cy - w * 0.12f) * u(), w * 0.16f * u(), paint);
                    paint.setColor(0xFF546E7A);
                    c.drawCircle((cx - w * 0.32f) * u(), (cy - w * 0.12f) * u(), w * 0.07f * u(), paint);
                    break;
                default:
                    paint.setColor(col2);
                    c.drawCircle((cx - w * 0.32f) * u(), (cy - w * 0.2f) * u(), w * 0.12f * u(), paint);
                    drawTree(c, cx + w * 0.4f, cy + w * 0.1f, w * 0.26f, 0xFF80CBC4);
                    break;
            }
            // Dragons visibles dans l'habitat
            JSONArray ids = hab.optJSONArray("housed_ids");
            if (ids != null) {
                int shown = Math.min(4, ids.length());
                float tt = calmMode() ? 0 : (System.currentTimeMillis() % 5000) / 5000f;
                for (int i = 0; i < shown; i++) {
                    JSONObject d = dragonById(ids.optInt(i));
                    if (d == null) continue;
                    double a = tt * Math.PI * 2 + i * 1.7 + e;
                    float dx = cx + (float) Math.cos(a) * w * 0.24f + (i % 2 == 0 ? -w * 0.08f : w * 0.1f);
                    float dy = cy + (float) Math.sin(a) * w * 0.07f + (i / 2) * w * 0.13f - w * 0.02f;
                    int savedPose = poseOverride;
                    poseOverride = d.optInt("anim_pose") == 5 ? 5 : (i % 3 == 0 ? 1 : 0);
                    drawDragonEx(c, dx, dy, w * 0.34f, speciesOf(d.optString("species")), d.optInt("stage"), i % 2 == 1, d);
                    poseOverride = savedPose;
                }
            }
            textCenter(c, elementName(e) + " Niv." + lvl + " " + hab.optInt("housed") + "/" + hab.optInt("capacity"),
                    cx, cy + w * 0.46f, 2.7f, Color.WHITE, true);
            if (hab.optLong("bank") > 0) {
                float bx = cx + w * 0.42f, by = cy - w * 0.48f;
                paint.setColor(0xFFFFC107);
                c.drawCircle(bx * u(), by * u(), 3.4f * u(), paint);
                paint.setColor(0xFFFFECB3);
                c.drawCircle((bx - 1) * u(), (by - 1) * u(), 1.2f * u(), paint);
                textCenter(c, "🪙" + hab.optLong("bank"), bx, by + 5.6f, 2.6f, 0xFFFFE58A, true);
            }
        }
        private void touchScene(float x, float y, float w, float h, float sceneY, Runnable action) {
            float cx0 = 50, cy0 = sceneY + 43;
            float sx = cx0 + camX + (x - cx0) * camZoom;
            float sy = cy0 + camY + (y - cy0) * camZoom;
            touch(sx - w * camZoom / 2, sy - h * camZoom / 2, w * camZoom, h * camZoom, action);
        }
        private float drawIslandScene(Canvas c, float y) {
            float sceneH = 86;
            islandSceneTop = y; islandSceneBottom = y + sceneH;
            card(c, 2, y, 96, sceneH, 0xFF0288D1);
            c.save();
            c.clipRect(2 * u(), y * u(), 98 * u(), (y + sceneH) * u());
            // Ciel + mer + nuages
            Paint sky = new Paint();
            sky.setShader(new LinearGradient(0, y * u(), 0, (y + sceneH) * u(), 0xFF81D4FA, 0xFF0277BD, Shader.TileMode.CLAMP));
            c.drawRect(2 * u(), y * u(), 98 * u(), (y + sceneH) * u(), sky);
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 20000) / 20000f;
            paint.setColor(0xE6FFFFFF);
            for (int i = 0; i < 5; i++) {
                float nx = 8 + ((i * 23 + t * 18) % 92);
                float ny = y + 5 + (i % 3) * 5;
                c.drawOval(new RectF((nx - 7) * u(), ny * u(), (nx + 7) * u(), (ny + 4.5f) * u()), paint);
                c.drawOval(new RectF((nx - 4) * u(), (ny - 2.4f) * u(), (nx + 4) * u(), (ny + 2.6f) * u()), paint);
            }
            // Vagues
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, 0.32f * u()));
            paint.setColor(0x88FFFFFF);
            for (int i = 0; i < 7; i++) {
                float wy = y + 62 + i * 3.4f;
                Path wave = new Path();
                wave.moveTo(2 * u(), wy * u());
                for (int x = 2; x <= 98; x += 8)
                    wave.quadTo((x + 4) * u(), (wy - 1.1f + (float) Math.sin(t * 6 + x) * 0.5f) * u(), (x + 8) * u(), wy * u());
                c.drawPath(wave, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            // Monde transformé (balayer / zoomer)
            c.save();
            c.translate((50 + camX) * u(), (y + 43 + camY) * u());
            c.scale(camZoom, camZoom);
            c.translate(-50 * u(), -(y + 43) * u());
            // Falaise de l'île flottante
            paint.setColor(0xFF6D4C41);
            Path cliff = bezier(new float[][]{{14, y + 34}, {24, y + 30}, {76, y + 30}, {86, y + 34},
                    {82, y + 58}, {68, y + 78}, {52, y + 84}, {42, y + 76}, {24, y + 62}, {16, y + 48}, {14, y + 34}});
            cliff.close(); c.drawPath(cliff, paint);
            paint.setColor(0xFF8D6E63);
            for (int i = 0; i < 6; i++) {
                float fx = 24 + i * 10;
                Path strata = new Path();
                strata.moveTo(fx * u(), (y + 42 + (i % 2) * 5) * u());
                strata.lineTo((fx + 5) * u(), (y + 58 + (i % 3) * 4) * u());
                strata.lineTo((fx + 8) * u(), (y + 44) * u());
                strata.close(); c.drawPath(strata, paint);
            }
            // Herbe organique
            paint.setShader(new LinearGradient(0, (y + 12) * u(), 0, (y + 72) * u(), 0xFF8BC34A, 0xFF43A047, Shader.TileMode.CLAMP));
            Path grass = bezier(new float[][]{{50, y + 10},
                    {72, y + 12}, {88, y + 24}, {87, y + 40},
                    {86, y + 56}, {70, y + 70}, {50, y + 72},
                    {30, y + 70}, {14, y + 56}, {13, y + 40},
                    {12, y + 24}, {28, y + 12}, {50, y + 10}});
            grass.close(); c.drawPath(grass, paint);
            paint.setShader(null);
            // Rivière + cascade
            strokeCurve(c, 50, y + 12, 44, y + 28, 57, y + 38, 50, y + 50, 3.6f, 0xFF29B6F6);
            strokeCurve(c, 50, y + 50, 44, y + 60, 53, y + 66, 50, y + 74, 3.2f, 0xFF29B6F6);
            strokeCurve(c, 50, y + 74, 49, y + 80, 51, y + 84, 50, y + 88, 2.6f, 0xB3E5FC);
            strokeCurve(c, 48.6f, y + 16, 43, y + 30, 55, y + 40, 48.8f, y + 50, 0.8f, 0xCCFFFFFF);
            // Chemins
            strokeCurve(c, 18, y + 58, 34, y + 52, 42, y + 58, 50, y + 52, 1.5f, 0xFFD7CCC8);
            strokeCurve(c, 82, y + 58, 66, y + 52, 58, y + 58, 50, y + 52, 1.5f, 0xFFD7CCC8);
            // Habitats en parcelles vivantes
            float[][] pos = {{22, 24}, {38, 18}, {62, 18}, {78, 24}, {18, 42}, {82, 42}, {24, 60}, {76, 60}, {38, 68}, {62, 68}};
            JSONArray habitats = arr("habitats");
            // Tri par profondeur (y croissant)
            int[] order = {1, 2, 0, 3, 4, 5, 6, 7, 8, 9};
            for (int oi : order) {
                if (oi >= habitats.length()) continue;
                JSONObject hab = habitats.optJSONObject(oi);
                if (hab == null) continue;
                float hx = pos[oi][0], hy = y + pos[oi][1];
                drawHabitatParcel(c, hx, hy, 17, hab);
                final int el = oi;
                if (hab.optInt("level") <= 0) {
                    touchScene(hx, hy, 17, 13, y, () -> { shopCategory = "Habitats"; screen = SCR_SHOP; scroll = 0; invalidate(); });
                } else if (hab.optLong("bank") > 0) {
                    touchScene(hx + 7, hy - 8, 11, 11, y, () -> command("collect_habitat", extra("element", el), true));
                    touchScene(hx, hy + 2, 16, 10, y, () -> { screen = SCR_DRAGONS; scroll = 0; invalidate(); });
                } else {
                    touchScene(hx, hy, 17, 13, y, () -> { screen = SCR_DRAGONS; scroll = 0; invalidate(); });
                }
            }
            // Nurserie centrale + œufs
            paint.setColor(0xFFFFF3E0);
            c.drawOval(new RectF(43 * u(), (y + 40) * u(), 57 * u(), (y + 52) * u()), paint);
            paint.setColor(0xFF8D6E63);
            c.drawOval(new RectF(44.5f * u(), (y + 41.5f) * u(), 55.5f * u(), (y + 50.5f) * u()), paint);
            JSONArray eggs = arr("eggs");
            int eggShown = Math.min(3, eggs.length());
            for (int i = 0; i < eggShown; i++) {
                JSONObject egg = eggs.optJSONObject(i);
                if (egg == null) continue;
                drawEgg(c, 46 + i * 4.2f, y + 45, 3.6f, egg.optInt("element"), egg.optInt("rarity"));
                if (egg.optLong("ready_in") <= 0)
                    textCenter(c, "🐣!", 46 + i * 4.2f, y + 39.5f, 3.4f, 0xFFFFE58A, true);
            }
            if (eggShown == 0) textCenter(c, "🪺 Nurserie", 50, y + 47.5f, 3.2f, Color.WHITE, true);
            else {
                JSONObject firstEgg = eggs.optJSONObject(0);
                textCenter(c, firstEgg != null && firstEgg.optLong("ready_in") <= 0 ? "🐣 Prêt à éclore !" : "⏳ " + fmtTime(firstEgg == null ? 0 : firstEgg.optLong("ready_in")),
                        50, y + 54.5f, 3.1f, 0xFFFFE58A, true);
            }
            touchScene(50, y + 46, 16, 14, y, () -> { screen = SCR_BREED; scroll = 0; invalidate(); });
            // Décors placés sur l'île actuelle (miniatures)
            JSONObject isl = currentIsland();
            if (isl != null) {
                JSONArray placements = isl.optJSONArray("placements");
                if (placements != null) for (int i = 0; i < Math.min(10, placements.length()); i++) {
                    JSONObject pl = placements.optJSONObject(i);
                    if (pl == null) continue;
                    float px = 16 + pl.optInt("x") * 9.5f;
                    float py = y + 16 + pl.optInt("y") * 8.5f;
                    textCenter(c, decorEmoji(pl.optString("item")), px, py, 4.6f, Color.WHITE, true);
                }
            }
            // Personnages simulés qui se déplacent
            JSONArray bots = arr("bots");
            int people = 0;
            for (int i = 0; i < bots.length() && people < 4; i++) {
                JSONObject b = bots.optJSONObject(i);
                if (b == null || !b.optBoolean("simulated")) continue;
                float px = 16 + (float) b.optDouble("presence_x", 50) * 0.68f;
                float py = y + 18 + (float) b.optDouble("presence_y", 40) * 0.62f;
                drawPerson(c, px, py, 4.6f, b, people == 0);
                textCenter(c, trunc(b.optString("name"), 12), px, py + 6.4f, 2.5f, Color.WHITE, true);
                final String bid = b.optString("id");
                touchScene(px, py, 10, 12, y, () -> command("bot_chat", extra("bot_id", bid), true));
                people++;
            }
            // Éclosion animée récente
            if (System.currentTimeMillis() < hatchAnimUntil && hatchDragonId > 0) {
                JSONObject baby = dragonById(hatchDragonId);
                if (baby != null) {
                    paint.setColor(0xFFFFD54F); paint.setAlpha(90);
                    c.drawCircle(50 * u(), (y + 34) * u(), 13 * u(), paint);
                    paint.setAlpha(255);
                    int savedPose = poseOverride; poseOverride = 6;
                    drawDragonEx(c, 50, y + 36, 13, speciesOf(baby.optString("species")), 0, false, baby);
                    poseOverride = savedPose;
                    textCenter(c, "🐣 " + baby.optString("name") + " est né !", 50, y + 24, 4.4f, 0xFFFFE58A, true);
                }
            }
            c.restore();
            c.restore();
            // Cadre + aide
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, 0.4f * u()));
            paint.setColor(0xFF0D47A1);
            c.drawRoundRect(new RectF(2 * u(), y * u(), 98 * u(), (y + sceneH) * u()), 3 * u(), 3 * u(), paint);
            paint.setStyle(Paint.Style.FILL);
            card(c, 4, y + 2, 52, 7, 0xAA0D2B1F);
            text(c, "🏝️ " + (isl == null ? "Ton île" : isl.optString("name")) + " • balaye / pince", 6, y + 6.8f, 3.3f, Color.WHITE, true);
            button(c, 78, y + 2, 18, 7, "🎯 Recentrer", 0xFF3949AB, () -> { camX = 0; camY = 0; camZoom = 1f; invalidate(); });
            return y + sceneH + 3;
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
                case SCR_EVOLUTION: y = drawEvolution(c, y); break;
                case SCR_SHOP: y = drawShop(c, y); break;
                case SCR_CUSTOMIZE: y = drawCustomize(c, y); break;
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
            // Île principale 4.0 : habitats vivants, dragons dedans, œufs, personnages.
            y = drawIslandScene(c, y);
            long bankTotal = 0;
            JSONArray habitatsBank = arr("habitats");
            for (int i = 0; i < habitatsBank.length(); i++) {
                JSONObject hb = habitatsBank.optJSONObject(i);
                if (hb != null) bankTotal += hb.optLong("bank");
            }
            button(c, 3, y, 45, 10, bankTotal > 0 ? "🪙 Collecter bulles " + bankTotal : "🪙 Récolter", 0xFFEF6C00, () -> command("collect", null, true));
            long chestIn = state.optLong("chest_ready_in");
            button(c, 52, y, 45, 10, chestIn <= 0 ? "🎁 Coffre prêt !" : "🎁 Coffre " + fmtTime(chestIn),
                    chestIn <= 0 ? 0xFF8E24AA : 0xFF546E7A, () -> command("chest_open", null, true));
            y += 13;
            button(c, 3, y, 94, 11, "🛍️ Boutique — Dragons • Habitats • Bâtiments • Décor • Agrandir • Packs", 0xFFAD1457,
                    () -> { screen = SCR_SHOP; scroll = 0; invalidate(); });
            y += 14;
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
                    text(c, "Niv. " + level + "  •  " + hab.optInt("housed") + "/" + hab.optInt("capacity")
                                    + "  •  " + hab.optInt("income_per_min") + "🪙/min",
                            x + 3, y + 13.5f, 3.3f, 0xFFC8E6C9, false);
                    if (hab.optLong("bank") > 0) text(c, "🫧 " + hab.optLong("bank") + " or à collecter sur l'île",
                            x + 3, y + 17.5f, 3.1f, 0xFFFFE58A, true);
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

        private void hatchEgg(int eggId, int element) {
            JSONObject extra = new JSONObject();
            try { extra.put("egg_id", eggId); extra.put("element", element); } catch (Exception ignored) {}
            JSONObject resp = commandRaw("hatch_place", extra);
            if (resp != null && !resp.optString("msg").isEmpty()) toast(resp.optString("msg"));
            if (resp != null && resp.optBoolean("ok")) {
                JSONArray dragons = arr("dragons");
                int best = -1;
                for (int i = 0; i < dragons.length(); i++) {
                    JSONObject d = dragons.optJSONObject(i);
                    if (d != null) best = Math.max(best, d.optInt("id"));
                }
                hatchDragonId = best;
                hatchAnimUntil = System.currentTimeMillis() + 6000;
                screen = SCR_KINGDOM; scroll = 0; camX = 0; camY = 0; camZoom = 1f;
                vibrate(120); beep(ToneGenerator.TONE_PROP_ACK);
            }
            invalidate();
        }
        private void saveDragonPhoto(JSONObject d) {
            try {
                int w = Math.max(720, getWidth());
                Bitmap bmp = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
                Canvas bc = new Canvas(bmp);
                Paint bg = new Paint();
                bg.setShader(new LinearGradient(0, 0, 0, w, 0xFF81D4FA, 0xFF1B4D3E, Shader.TileMode.CLAMP));
                bc.drawRect(0, 0, w, w, bg);
                drawDragonEx(bc, 50, 52, 30, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
                java.io.File dir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
                if (dir == null) dir = getFilesDir();
                java.io.File file = new java.io.File(dir, "LeafDragons-" + d.optString("name", "dragon") + ".png");
                java.io.FileOutputStream out = new java.io.FileOutputStream(file);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                out.close();
                toast("📸 Photo sauvée : " + file.getName());
            } catch (Exception e) {
                toast("Photo impossible : " + e.getMessage());
            }
        }
        private float drawShop(Canvas c, float y) {
            text(c, "🛍️ Boutique du royaume", 3, y + 5, 5.4f, Color.WHITE, true);
            text(c, "Or et gemmes du jeu seulement — aucun achat réel", 3, y + 10.5f, 3.5f, 0xFFC8E6C9, false);
            y += 14;
            String[] cats = {"Dragons", "Habitats", "Bâtiments", "Décor", "Agrandir", "Packs"};
            String[] icons = {"🥚", "🏝️", "🏠", "🌳", "↔️", "🎁"};
            for (int i = 0; i < cats.length; i++) {
                float x = 3 + (i % 3) * 32;
                if (i % 3 == 0 && i > 0) y += 25;
                boolean sel = cats[i].equals(shopCategory);
                card(c, x, y, 30, 23, sel ? 0xFFAD1457 : 0xFF245C40);
                // Vignette procédurale originale
                paint.setColor(0xFF81D4FA);
                c.drawRoundRect(new RectF((x + 2) * u(), (y + 2) * u(), (x + 28) * u(), (y + 15) * u()), 2 * u(), 2 * u(), paint);
                if (i == 0) {
                    drawEgg(c, x + 11, y + 9, 7, 0, 3);
                    drawEgg(c, x + 20, y + 10, 6, 1, 2);
                } else if (i == 1) {
                    JSONObject fake = new JSONObject();
                    try { fake.put("element", 2); fake.put("level", 1); fake.put("housed", 0); fake.put("capacity", 3); } catch (Exception ignored) {}
                    drawHabitatParcel(c, x + 15, y + 10, 17, fake);
                } else if (i == 2) {
                    paint.setColor(0xFFFFF3E0);
                    c.drawRoundRect(new RectF((x + 8) * u(), (y + 7) * u(), (x + 22) * u(), (y + 14) * u()), 1 * u(), 1 * u(), paint);
                    paint.setColor(0xFFEF5350);
                    Path roof = new Path();
                    roof.moveTo((x + 6) * u(), (y + 7.5f) * u());
                    roof.lineTo((x + 15) * u(), (y + 3) * u());
                    roof.lineTo((x + 24) * u(), (y + 7.5f) * u());
                    roof.close(); c.drawPath(roof, paint);
                } else if (i == 3) {
                    drawTree(c, x + 15, y + 14, 7, 0xFF43A047);
                } else if (i == 4) {
                    paint.setColor(0xFF8BC34A);
                    c.drawOval(new RectF((x + 6) * u(), (y + 7) * u(), (x + 24) * u(), (y + 14) * u()), paint);
                    textCenter(c, "↔️", x + 15, y + 11.5f, 5, Color.WHITE, true);
                } else {
                    textCenter(c, "🎁", x + 15, y + 12, 7, Color.WHITE, true);
                }
                textCenter(c, icons[i] + " " + cats[i], x + 15, y + 20.5f, 3.9f, Color.WHITE, true);
                final String cat = cats[i];
                touch(x, y, 30, 23, () -> { shopCategory = cat; scroll = 0; invalidate(); });
                if (i == cats.length - 1) y += 25;
            }
            y += 3;
            button(c, 3, y, 45, 9, shopElementFilter < 0 ? "Élément : Tous" : "Élément : " + elementName(shopElementFilter),
                    0xFF00897B, () -> { shopElementFilter = shopElementFilter >= 9 ? -1 : shopElementFilter + 1; invalidate(); });
            button(c, 52, y, 45, 9, shopOffersOnly ? "🏷️ Offres seulement" : "Tout afficher",
                    0xFF5E35B1, () -> { shopOffersOnly = !shopOffersOnly; invalidate(); });
            y += 12;
            JSONArray shop = arr("shop");
            int shown = 0;
            for (int i = 0; i < shop.length(); i++) {
                JSONObject item = shop.optJSONObject(i);
                if (item == null || !shopCategory.equals(item.optString("category"))) continue;
                if (shopElementFilter >= 0 && item.optInt("element", -1) != shopElementFilter) continue;
                if (shopOffersOnly && item.optInt("price") > 900 && item.optInt("gems") == 0) continue;
                float x = (shown % 2 == 0) ? 3 : 51;
                if (shown % 2 == 0 && shown > 0) y += 37;
                boolean locked = item.optBoolean("locked");
                card(c, x, y, 46, 35, locked ? 0xFF37474F : 0xFF245C40);
                // Illustration
                if ("Dragons".equals(shopCategory)) {
                    drawEgg(c, x + 23, y + 12, 10, item.optInt("element"), item.optInt("rarity"));
                } else if ("Habitats".equals(shopCategory)) {
                    JSONArray habitats = arr("habitats");
                    JSONObject hab = item.optInt("element") >= 0 && item.optInt("element") < habitats.length()
                            ? habitats.optJSONObject(item.optInt("element")) : null;
                    if (hab != null) drawHabitatParcel(c, x + 23, y + 12, 24, hab);
                } else if ("Décor".equals(shopCategory)) {
                    textCenter(c, decorEmoji(item.optString("id")), x + 23, y + 15, 9, Color.WHITE, true);
                } else if ("Packs".equals(shopCategory)) {
                    textCenter(c, "🎁💎", x + 23, y + 15, 8, Color.WHITE, true);
                } else if ("Agrandir".equals(shopCategory)) {
                    textCenter(c, "🏝️↔️", x + 23, y + 15, 8, Color.WHITE, true);
                } else {
                    textCenter(c, "🏠", x + 23, y + 15, 9, Color.WHITE, true);
                }
                if (locked) textCenter(c, "🔒 Niveau " + item.optInt("required_level") + " requis", x + 23, y + 21, 3.5f, 0xFFFFAB91, true);
                textCenter(c, trunc(item.optString("name"), 26), x + 23, y + 25, 3.9f, Color.WHITE, true);
                textCenter(c, trunc(item.optString("desc"), 34), x + 23, y + 29, 2.9f, 0xFFC8E6C9, false);
                String price = item.optInt("gems") > 0 ? item.optInt("gems") + " 💎"
                        : item.optInt("price") + " 🪙";
                final String cat2 = shopCategory;
                final String id = item.optString("id");
                button(c, x + 6, y + 30.5f, 34, 6.5f, locked ? "🔒 " + price : "Acheter " + price,
                        locked ? 0xFF546E7A : 0xFF43A047,
                        () -> command("shop_buy", extra("category", cat2, "id", id), true));
                shown++;
            }
            if (shown > 0) y += 37;
            if (shown == 0) {
                textCenter(c, "Rien ici avec ce filtre : change d'élément ou affiche tout.", 50, y + 7, 3.8f, 0xFFFFE58A, false);
                y += 13;
            }
            button(c, 25, y + 2, 50, 10, "🏝️ Retour à l'île", 0xFF2E7D32,
                    () -> { screen = SCR_KINGDOM; scroll = 0; invalidate(); });
            return y + 15;
        }
        private float drawCustomize(Canvas c, float y) {
            JSONObject d = dragonById(selectedDragon);
            if (d == null) {
                textCenter(c, "Choisis d'abord un dragon dans l'onglet Dragons.", 50, y + 10, 4.2f, Color.WHITE, true);
                button(c, 25, y + 16, 50, 10, "🐉 Mes dragons", 0xFF2E7D32,
                        () -> { screen = SCR_DRAGONS; scroll = 0; invalidate(); });
                return y + 30;
            }
            text(c, "🎨 Personnaliser " + d.optString("name"), 3, y + 5, 5.2f, Color.WHITE, true);
            text(c, speciesOf(d.optString("species")).optString("name") + " • " + elementName(d.optInt("element"))
                    + " • Niv." + d.optInt("level"), 3, y + 10.5f, 3.6f, 0xFFC8E6C9, false);
            y += 13;
            // Piédestal + dragon animé
            card(c, 14, y, 72, 52, 0xFF123B2A);
            paint.setColor(0xFF81D4FA); paint.setAlpha(70);
            c.drawCircle(50 * u(), (y + 25) * u(), 23 * u(), paint);
            paint.setAlpha(255);
            paint.setColor(0xFF8D6E63);
            c.drawOval(new RectF(30 * u(), (y + 42) * u(), 70 * u(), (y + 50) * u()), paint);
            paint.setColor(0xFFBCAAA4);
            c.drawOval(new RectF(33 * u(), (y + 40.5f) * u(), 67 * u(), (y + 47) * u()), paint);
            drawDragonEx(c, 50, y + 27, 24, speciesOf(d.optString("species")), d.optInt("stage"), false, d);
            y += 55;
            // Animations
            String[] poses = {"🧍 Repos", "🚶 Marche", "🏃 Course", "🔥 Souffle", "✨ Pose", "😴 Sommeil", "😊 Heureux"};
            for (int i = 0; i < poses.length; i++) {
                float x = 3 + (i % 4) * 24;
                if (i % 4 == 0 && i > 0) y += 11;
                final int pose = i;
                button(c, x, y, 22, 9, poses[i], d.optInt("anim_pose") == i ? 0xFFAD1457 : 0xFF37474F,
                        () -> command("customize_set", extra("dragon_id", d.optInt("id"), "field", "anim_pose", "value", pose), false));
                if (i == poses.length - 1) y += 11;
            }
            y += 3;
            // Couleurs par zone
            String[] zones = {"Primaire (corps)", "Secondaire (ventre/ailes)", "Tertiaire (cornes/crête)"};
            String[] fields = {"custom1", "custom2", "custom3"};
            int[] current = {d.optInt("custom1"), d.optInt("custom2"), d.optInt("custom3")};
            for (int z = 0; z < 3; z++) {
                text(c, zones[z], 3, y + 4.5f, 4.1f, Color.WHITE, true);
                y += 7;
                for (int i = -1; i < 12; i++) {
                    float x = 3 + (i + 1) * 7.25f;
                    int col = i < 0 ? 0xFF546E7A : paletteColor(i, 0xFF888888);
                    paint.setColor(col);
                    c.drawCircle((x + 3) * u(), (y + 3.4f) * u(), 3.1f * u(), paint);
                    if (current[z] == i) {
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Math.max(2f, 0.55f * u()));
                        paint.setColor(0xFFFFE58A);
                        c.drawCircle((x + 3) * u(), (y + 3.4f) * u(), 3.6f * u(), paint);
                        paint.setStyle(Paint.Style.FILL);
                    }
                    if (i < 0) textCenter(c, "∅", x + 3, y + 4.8f, 3.4f, Color.WHITE, true);
                    final int value = i;
                    final String field = fields[z];
                    touch(x, y, 7, 7, () -> command("customize_set",
                            extra("dragon_id", d.optInt("id"), "field", field, "value", value), false));
                }
                y += 9;
            }
            // Matériaux par zone + aura
            JSONArray matNames = d.optJSONArray("material_names");
            String[] matFields = {"material1", "material2", "material3"};
            int[] matCurrent = {d.optInt("material1"), d.optInt("material2"), d.optInt("material3")};
            for (int z = 0; z < 3; z++) {
                final String field = matFields[z];
                final int next = (Math.max(0, matCurrent[z]) + 1) % 12;
                button(c, 3, y, 94, 9,
                        "Matériau " + zones[z] + " : " + (matNames == null ? "Naturel" : matNames.optString(z, "Naturel")) + " → changer",
                        0xFF5E35B1,
                        () -> command("customize_set", extra("dragon_id", d.optInt("id"), "field", field, "value", next), false));
                y += 11;
            }
            button(c, 3, y, 45, 10, "🌈 Aura : " + d.optInt("aura") + " →", 0xFFAD1457,
                    () -> command("customize_set", extra("dragon_id", d.optInt("id"), "field", "aura",
                            "value", (d.optInt("aura") + 1) % 12), false));
            button(c, 52, y, 45, 10, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori", 0xFFEF6C00,
                    () -> command("favorite", extra("dragon_id", d.optInt("id")), false));
            y += 13;
            button(c, 3, y, 45, 10, "📸 Photo PNG", 0xFF00897B, () -> saveDragonPhoto(d));
            button(c, 52, y, 45, 10, "↩️ Fiche du dragon", 0xFF2E7D32,
                    () -> { screen = SCR_DRAGONS; scroll = 0; invalidate(); });
            return y + 14;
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
                card(c, 3, y, 94, 90, 0xFF1B4D3E);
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
                JSONArray compat = d.optJSONArray("habitat_compatible");
                String compatText = compat == null ? elementName(d.optInt("element"))
                        : elementName(compat.optInt(0)) + (compat.length() > 1 ? " + " + elementName(compat.optInt(1)) : "");
                text(c, "🪙 Revenus " + d.optInt("income_per_min") + "/min (" + d.optInt("income_per_hour") + "/h)"
                                + "  •  Habitats : " + compatText,
                        6, y + 37, 3.6f, 0xFFFFE58A, true);
                text(c, "💞 Reproduction : " + d.optString("breeding_label") + " (" + d.optInt("breeding_odds") + "%)"
                                + "  •  🥚 Incubation " + fmtTime(d.optLong("incubation_sec")),
                        6, y + 42.5f, 3.5f, 0xFFC8E6C9, false);
                JSONArray traits = d.optJSONArray("traits");
                text(c, "🧬 Traits : " + (traits == null ? "" : traits.optString(0) + " • " + traits.optString(1) + " • " + traits.optString(2)),
                        6, y + 48, 3.5f, 0xFFB9F6CA, false);
                int stars = d.optInt("stars");
                text(c, "★".repeat(Math.max(0, Math.min(10, stars))) + (stars == 0 ? "☆" : "")
                                + "  Rang " + Math.max(1, d.optInt("rank", 1))
                                + "  Grade " + Math.max(1, d.optInt("grade", 1))
                                + (d.optBoolean("shiny") ? "  ✨ SHINY" : "")
                                + (d.optInt("form") > 0 ? "  " + formLabel(d.optInt("form")) : ""),
                        6, y + 53.5f, 3.8f, 0xFFFFE58A, true);
                long frags = Math.max(d.optLong("fragments_species"), fragSpecies(sp.optString("id")));
                text(c, (d.optBoolean("companion") ? "🧭 Compagnon d'exploration  •  " : "")
                                + "🧩 Fragments espèce : " + frags + "/" + sp.optInt("fragment_cost")
                                + "  (universels : " + fragUniversal() + ")",
                        6, y + 59, 3.6f, 0xFFB9F6CA, false);
                titleBadges(c, d, 6, y + 60.5f, 88, 4);
                text(c, trunc(titlesText(d, 8) + " • échange +" + d.optInt("title_trade_bonus") + "% • puissance +" + d.optInt("title_power_bonus") + "%", 64),
                        6, y + 70.5f, 3.3f, 0xFFFFD166, false);
                text(c, "Force " + d.optInt("force") + " • Endurance " + d.optInt("endurance") + " • Rôle " + d.optString("role")
                        + " • Position " + d.optInt("formation") + " • Lien " + d.optInt("bond") + " • Talent " + d.optInt("talent_level"),
                        6, y + 75.5f, 3.4f, 0xFFC8E6C9, false);
                bar(c, 36, y + 33.5f, 56, 3, d.optInt("xp_next") == 0 ? 0
                        : d.optInt("xp") / (float) d.optInt("xp_next"), 0xFF69F0AE);
                final int id = d.optInt("id");
                float by = y + 79;
                button(c, 4, by, 22, 8, "🍖 " + d.optInt("feed_cost"), 0xFFEF6C00,
                        () -> command("feed", extra("dragon_id", id), true));
                button(c, 27.5f, by, 22, 8, d.optInt("stage") >= 2 ? "Adulte" : "✨ Évoluer", 0xFF8E24AA,
                        () -> command("evolve", extra("dragon_id", id), true));
                button(c, 51, by, 22, 8, "✏️ Nom", 0xFF00897B,
                        () -> textDialog("Nouveau nom", d.optString("name"),
                                v -> command("rename", extra("dragon_id", id, "name", v), true)));
                button(c, 74.5f, by, 22, 8, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori", 0xFFAD1457,
                        () -> command("favorite", extra("dragon_id", id), true));
                y += 93;
                button(c, 3, y, 22, 9, "🎨 Personnaliser", 0xFFAD1457,
                        () -> { selectedDragon = id; screen = SCR_CUSTOMIZE; scroll = 0; invalidate(); });
                int otherHabitat = compat != null && compat.length() > 1
                        ? (d.optInt("habitat") == compat.optInt(0) ? compat.optInt(1) : compat.optInt(0))
                        : d.optInt("element");
                button(c, 27, y, 22, 9, "↔️ Déplacer", 0xFF00897B,
                        () -> command("house", extra("dragon_id", id, "element", otherHabitat), true));
                button(c, 51, y, 22, 9, d.optBoolean("wishlist") ? "💖 Souhait ✓" : "🤍 Souhaits", 0xFF8E24AA,
                        () -> command("wishlist_toggle", extra("dragon_id", id), true));
                button(c, 75, y, 22, 9, "💰 Vendre " + d.optInt("sell_value"), 0xFFEF6C00,
                        () -> confirmDialog("Vendre " + d.optString("name") + " ?",
                                "Vente pour " + d.optInt("sell_value") + " or. Favori et compagnon sont protégés. Irréversible.",
                                () -> command("sell_dragon", extra("dragon_id", id, "confirm", true), true)));
                y += 12;
                button(c, 3, y, 18, 9, "🎯 Rôle", 0xFF3949AB, () -> command("set_role", extra("dragon_id", id), true));
                button(c, 22, y, 18, 9, "♟️ Position", 0xFF00897B, () -> command("set_formation", extra("dragon_id", id), true));
                button(c, 41, y, 18, 9, "💪 Endurance", 0xFFEF6C00, () -> command("train_endurance", extra("dragon_id", id), true));
                button(c, 60, y, 18, 9, "🌟 Talent", 0xFF8E24AA, () -> command("talent_up", extra("dragon_id", id), true));
                button(c, 79, y, 18, 9, "🎒 Équiper", 0xFFAD1457, () -> command("equip_item", extra("dragon_id", id), true));
                y += 12;
                button(c, 3, y, 94, 10, "🌿 Arbre d'évolutions à chances (branches, raretés, pitié)", 0xFF2E7D32,
                        () -> { selectedDragon = id; screen = SCR_EVOLUTION; scroll = 0; invalidate(); });
                y += 13;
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
                        () -> { selectedDragon = id; screen = SCR_CUSTOMIZE; scroll = 0; invalidate(); });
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
                if (readyIn <= 0) {
                    JSONArray compat = egg.optJSONArray("habitat_compatible");
                    int e0 = compat == null ? egg.optInt("element") : compat.optInt(0);
                    int e1 = compat != null && compat.length() > 1 ? compat.optInt(1) : -1;
                    button(c, x + 2, y + 21.5f, e1 >= 0 ? 20 : 28, 6.5f,
                            "🐣→" + elementName(e0), 0xFF43A047, () -> hatchEgg(eggId, e0));
                    if (e1 >= 0) button(c, x + 23, y + 21.5f, 20, 6.5f,
                            "🐣→" + elementName(e1), 0xFF00897B, () -> hatchEgg(eggId, e1));
                    else button(c, x + 31, y + 21.5f, 13, 6.5f, "Réserve", 0xFF546E7A,
                            () -> hatchEgg(eggId, -1));
                } else {
                    button(c, x + 5, y + 22.5f, 36, 5.5f,
                            "⏳ " + fmtTime(readyIn) + " (💎 accélérer)", 0xFFEF6C00,
                            () -> command("egg_hatch", extra("egg_id", eggId, "speedup", true), true));
                }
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
                JSONObject tourney = state.optJSONObject("tournament");
                if (tourney != null) {
                    card(c, 3, y, 94, 20, 0xFF4A2C5A);
                    text(c, "🏆 Tournoi — manche " + tourney.optInt("wins") + "/" + tourney.optInt("rounds_total", 5)
                            + " • récompense : " + tourney.optString("reward_name"), 6, y + 7, 4.1f, Color.WHITE, true);
                    bar(c, 6, y + 10, 88, 3.2f, tourney.optInt("rounds_total", 5) == 0 ? 0
                            : tourney.optInt("wins") / (float) tourney.optInt("rounds_total", 5), 0xFFFFD54F);
                    text(c, "Sélectionne ton équipe (3 plus puissants), adversaire et récompense visibles avant de combattre.",
                            6, y + 17.5f, 3.3f, 0xFFC8E6C9, false);
                    y += 23;
                }
                JSONArray eventIsland = arr("event_island");
                if (eventIsland.length() > 0) {
                    text(c, "🌋 Île événement — boss et tâches", 3, y + 5, 4.8f, Color.WHITE, true);
                    y += 8;
                    for (int i = 0; i < eventIsland.length(); i++) {
                        JSONObject boss = eventIsland.optJSONObject(i);
                        if (boss == null) continue;
                        float x = 3 + i * 19;
                        card(c, x, y, 17.5f, 30, boss.optBoolean("locked") ? 0xFF37474F : 0xFF6A1B9A);
                        JSONObject bsp = speciesOf(boss.optString("species"));
                        drawDragonEx(c, x + 8.75f, y + 11, 7.5f, bsp, 2, true, null);
                        if (boss.optBoolean("locked")) textCenter(c, "🔒", x + 8.75f, y + 12, 5, Color.WHITE, true);
                        textCenter(c, trunc(boss.optString("name"), 14), x + 8.75f, y + 21, 2.7f, Color.WHITE, true);
                        textCenter(c, boss.optInt("progress") + "/" + boss.optInt("goal"), x + 8.75f, y + 25, 3, 0xFFFFE58A, true);
                        textCenter(c, trunc(boss.optString("task"), 16), x + 8.75f, y + 28.5f, 2.4f, 0xFFC8E6C9, false);
                    }
                    y += 33;
                }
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
                    paint.setColor(0xFF5D4037);
                    c.drawOval(new RectF((cx - 15) * u(), (y + 19) * u(), (cx + 15) * u(), (y + 25) * u()), paint);
                    paint.setColor(0xFF8D6E63);
                    c.drawOval(new RectF((cx - 15) * u(), (y + 17.5f) * u(), (cx + 15) * u(), (y + 23.5f) * u()), paint);
                    int savedPoseE = poseOverride; poseOverride = f.optInt("hp") > 0 ? 7 : 5;
                    drawDragonEx(c, cx, y + 13, enemy.length() == 1 ? 15 : 11,
                            speciesOf(f.optString("species")), f.optInt("stage"), true, f);
                    poseOverride = savedPoseE;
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
                    paint.setColor(0xFF5D4037);
                    c.drawOval(new RectF((cx - 15) * u(), (y + 19) * u(), (cx + 15) * u(), (y + 25) * u()), paint);
                    paint.setColor(0xFFA1887F);
                    c.drawOval(new RectF((cx - 15) * u(), (y + 17.5f) * u(), (cx + 15) * u(), (y + 23.5f) * u()), paint);
                    int savedPoseP = poseOverride; poseOverride = f.optInt("hp") > 0 ? 3 : 5;
                    drawDragonEx(c, cx, y + 13, 11, speciesOf(f.optString("species")), f.optInt("stage"), false, f);
                    poseOverride = savedPoseP;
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
                        boolean lockedSkill = idx >= 3 && hero.optInt("level") < 10;
                        button(c, x, y, 46, 11, lockedSkill ? "🔒 " + sk.optString("name") + " (Niv.10)"
                                        : kinds[Math.min(4, sk.optInt("kind"))] + " " + sk.optString("name"),
                                lockedSkill ? 0xFF546E7A : elementColor(element) == 0xFFFFEE58 ? 0xFFEF6C00 : elementColor(element),
                                () -> {
                                    if (lockedSkill) toast("🔒 Attaque verrouillée : dragon niveau 10 requis");
                                    else { command("battle_action", extra("skill", idx), true); vibrate(60); }
                                });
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
                    card(c, 3, y, 94, 27, 0xFF1B4D3E);
                    drawPerson(c, 10, y + 11, 6.5f, b, false);
                    text(c, b.optString("name") + " (simulé) • Niv." + b.optInt("level") + " • " + b.optString("league") + " " + b.optInt("points"), 18, y + 6, 4.1f, Color.WHITE, true);
                    text(c, trunc(b.optString("personality") + " • " + b.optString("mood") + " • " + b.optString("location") + " • " + b.optString("guild"), 58), 18, y + 11.5f, 3.3f, 0xFFC8E6C9, false);
                    text(c, trunc("💬 « " + b.optString("dialogue") + " »", 58), 18, y + 16, 3.3f, Color.WHITE, false);
                    text(c, trunc("Collection " + b.optInt("collection") + " • souhaite " + b.optString("wishlist_name")
                            + " • réputation " + b.optInt("reputation") + " • relation " + b.optInt("relation"), 62), 6, y + 20.5f, 3.2f, 0xFFFFE58A, false);
                    final String bid = b.optString("id");
                    button(c, 6, y + 21.5f, 20, 5.5f, "💬 Parler", 0xFF00897B, () -> command("bot_chat", extra("bot_id", bid), true));
                    button(c, 28, y + 21.5f, 20, 5.5f, "🏝️ Visiter", 0xFF3949AB, () -> command("bot_visit", extra("bot_id", bid), true));
                    button(c, 50, y + 21.5f, 20, 5.5f, "🎁 Cadeau", 0xFFAD1457, () -> command("bot_gift", extra("bot_id", bid), true));
                    button(c, 72, y + 21.5f, 20, 5.5f, "⚔️ Défier", 0xFFEF6C00, () -> { command("bot_challenge", extra("bot_id", bid), true); screen = SCR_BATTLE; scroll = 0; });
                    y += 30; shown++;
                }
            } else if (worldTab == 2) {
                text(c, "Marché simulé : prix fluctuants, contre-offres, enchères, échanges de dragons titrés.", 3, y + 4, 3.6f, 0xFFB9F6CA, false); y += 8;
                JSONArray market = arr("market");
                for (int i = 0; i < market.length(); i++) {
                    JSONObject o = market.optJSONObject(i); if (o == null) continue;
                    card(c, 3, y, 94, 34, o.optBoolean("sold") ? 0xFF37474F : 0xFF245C40);
                    text(c, (o.optBoolean("sold") ? "✓ Vendu • " : "") + o.optString("item_name") + " • " + o.optInt("price") + "🪙 • demande " + o.optInt("demand") + "%", 6, y + 6, 4.2f, Color.WHITE, true);
                    text(c, trunc(o.optString("bot_name") + " (simulé) • " + o.optString("want") + " • désir titres " + o.optInt("bot_desire"), 64), 6, y + 11.5f, 3.4f, 0xFFC8E6C9, false);
                    text(c, "Valeur comparée ~" + o.optInt("value") + "🪙 • prix " + o.optInt("price") + "🪙 • anti-arnaque : confirme avant échange",
                            6, y + 20.5f, 3.2f, 0xFFFFE58A, false);
                    titleBadges(c, o, 6, y + 14, 88, 3);
                    final String oid = o.optString("id"); final int price = o.optInt("price"); final String kind = o.optString("kind");
                    if (!o.optBoolean("sold")) {
                        if ("dragon_trade".equals(kind)) {
                            button(c, 6, y + 24, 60, 7.5f, "🔁 Échanger mon dragon sélectionné (valeur comparée)", 0xFF8E24AA,
                                    () -> { if (selectedDragon < 0) { toastMsg = "Sélectionne d'abord un dragon dans Dragons"; toastUntil = System.currentTimeMillis() + 2500; invalidate(); }
                                            else confirmDialog("Échanger ce dragon ?", "Protection : favoris/compagnons refusés. Les titres comptent dans la valeur.",
                                                    () -> command("trade_dragon", extra("offer_id", oid, "dragon_id", selectedDragon), true)); });
                        } else {
                            button(c, 6, y + 24, 21, 7.5f, "Acheter", 0xFFEF6C00, () -> command("market_buy", extra("offer_id", oid), true));
                            button(c, 29, y + 24, 24, 7.5f, "💬 Négocier -15%", 0xFF00897B,
                                    () -> command("negotiate", extra("offer_id", oid, "price", (int) (price * 0.85)), true));
                            button(c, 55, y + 24, 18, 7.5f, "Accord -5%", 0xFF2E7D32,
                                    () -> command("negotiate", extra("offer_id", oid, "price", (int) (price * 0.95)), true));
                            button(c, 75, y + 24, 19, 7.5f, "🔨 Enchère", 0xFF6A1B9A,
                                    () -> command("auction_bid", extra("offer_id", oid, "price", (int) (price * 1.10) + 50), true));
                        }
                    }
                    y += 37;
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

        // ---------------------------------------------------------- Arbre d'évolutions à chances
        private float drawEvolution(Canvas c, float y) {
            JSONObject d = dragonById(selectedDragon);
            if (d == null && arr("dragons").length() > 0) d = arr("dragons").optJSONObject(0);
            text(c, "🌿 Arbre d'évolutions à chances", 3, y + 5, 5.2f, Color.WHITE, true);
            y += 9;
            if (d == null) { textCenter(c, "Aucun dragon", 50, y + 10, 4.5f, Color.WHITE, false); return y + 20; }
            JSONObject sp = speciesOf(d.optString("species"));
            JSONObject tree = d.optJSONObject("evolution_tree");
            card(c, 3, y, 94, 30, 0xFF1B4D3E);
            drawDragonEx(c, 18, y + 15, 11, sp, d.optInt("stage"), false, d);
            text(c, d.optString("name") + " • " + sp.optString("name") + " • Niv." + d.optInt("level"), 32, y + 7, 4.6f, Color.WHITE, true);
            titleBadges(c, d, 32, y + 10, 62, 3);
            text(c, "Stade " + d.optInt("stage") + " • Pitié " + (tree == null ? 0 : tree.optInt("pity")) + "/5"
                    + (tree != null && tree.optInt("pity") >= 5 ? " • PROCHAINE GARANTIE" : " • garantie après 5 échecs")
                    + " • Tentatives " + (tree == null ? 0 : tree.optInt("attempts")), 32, y + 22, 3.7f, 0xFFFFE58A, true);
            text(c, "Échec = jamais de perte : fragments + pitié. Chances affichées avant confirmation.", 32, y + 27, 3.4f, 0xFFC8E6C9, false);
            y += 34;
            String[] modes = {"aucun", "securiser", "mutation"};
            String[] modeLabels = {"Mode : aucun objet", "🛡️ Sécuriser (+15%, Carte Bouclier)", "🧬 Mutation (+rare, Minerai astral)"};
            button(c, 3, y, 94, 9, modeLabels[evolutionMode], 0xFF6A1B9A,
                    () -> { evolutionMode = (evolutionMode + 1) % 3; invalidate(); });
            y += 12;
            JSONArray branches = tree == null ? null : tree.optJSONArray("branches");
            if (branches != null) for (int i = 0; i < branches.length(); i++) {
                JSONObject b = branches.optJSONObject(i); if (b == null) continue;
                JSONObject target = speciesOf(b.optString("target_species"));
                int chance = b.optInt("chance");
                // Mode adjustment preview (engine recalculates exactly at attempt).
                int shownChance = chance;
                if (evolutionMode == 1) shownChance = Math.min(b.optInt("cap"), chance + 15);
                if (evolutionMode == 2) shownChance = Math.min(b.optInt("cap"), chance + (i >= 4 ? 12 : -5));
                if (tree.optInt("pity") >= 5) shownChance = 100;
                card(c, 3, y, 94, 42, i >= 4 ? 0xFF311B92 : i >= 2 ? 0xFF4A2C5A : 0xFF245C40);
                drawDragonEx(c, 15, y + 16, 10, target, Math.min(2, d.optInt("stage") + 1), false, null);
                text(c, b.optString("name") + " → " + b.optString("target_name"), 27, y + 7, 4.5f, Color.WHITE, true);
                text(c, elementName(b.optInt("target_element")) + " • rareté " + b.optInt("target_rarity")
                        + " • " + b.optString("target_role") + " • 👑 " + b.optString("main_title")
                        + " + " + b.optString("branch_title"), 27, y + 12.5f, 3.5f, 0xFFFFD166, false);
                JSONObject stats = b.optJSONObject("stats");
                text(c, stats == null ? "" : "PV " + stats.optInt("hp") + " ATQ " + stats.optInt("atk")
                        + " DÉF " + stats.optInt("def") + " VIT " + stats.optInt("spd")
                        + " End. " + stats.optInt("endurance") + " Total " + stats.optInt("total"), 27, y + 17.5f, 3.5f, Color.WHITE, false);
                JSONObject bd = b.optJSONObject("breakdown");
                text(c, bd == null ? "" : "Chance : base " + bd.optInt("base") + " + niveau " + bd.optInt("niveau")
                        + " + lien " + bd.optInt("lien") + " + entraînement " + bd.optInt("entraînement")
                        + " + prestige " + bd.optInt("prestige") + " + habitat/temple " + (bd.optInt("habitat") + bd.optInt("temple"))
                        + " + pitié " + bd.optInt("pitié") + " = " + shownChance + "% (plafond " + b.optInt("cap") + "%)",
                        6, y + 24, 3.3f, 0xFFC8E6C9, false);
                JSONObject out = b.optJSONObject("outcomes");
                text(c, out == null ? "" : "Succès " + shownChance + "% • partiel " + out.optInt("partiel")
                        + "% • instable " + out.optInt("instable") + "% • reste " + out.optInt("reste")
                        + "% • Shiny " + b.optInt("shiny_chance") + "% • Forme X/Y/Z " + b.optInt("form_chance") + "%",
                        6, y + 29, 3.4f, 0xFFFFE58A, true);
                text(c, trunc(b.optString("conditions") + " • " + b.optString("next_branches"), 66), 6, y + 34, 3.2f, 0xFFB9F6CA, false);
                final int branch = i; final int dragonId = d.optInt("id"); final String mode = modes[evolutionMode];
                final String confirmText = b.optString("name") + " → " + b.optString("target_name")
                        + "\nSuccès " + shownChance + "% • échec sans perte, pitié +1"
                        + "\nCoût " + b.optInt("cost_gold") + " or + " + b.optInt("cost_food") + " nourriture"
                        + (evolutionMode == 1 ? "\nObjet : Carte Bouclier Leaf" : evolutionMode == 2 ? "\nObjet : Minerai astral" : "");
                button(c, 58, y + 35, 36, 6.5f, b.optBoolean("eligible") ? "✨ Tenter " + shownChance + "%" : "Niv. " + b.optInt("required_level") + " requis",
                        b.optBoolean("eligible") ? 0xFFEF6C00 : 0xFF546E7A,
                        () -> confirmDialog("Confirmer l'évolution ?", confirmText,
                                () -> command("evolution_attempt", extra("dragon_id", dragonId, "branch", branch, "mode", mode), true)));
                y += 45;
            }
            JSONArray history = tree == null ? null : tree.optJSONArray("history");
            if (history != null && history.length() > 0) {
                text(c, "📜 Historique d'évolution", 3, y + 5, 4.6f, Color.WHITE, true); y += 9;
                for (int i = Math.max(0, history.length() - 8); i < history.length(); i++) {
                    text(c, trunc("• " + history.optString(i), 66), 3, y + 4, 3.3f, 0xFFC8E6C9, false); y += 6;
                }
            }
            button(c, 20, y + 2, 60, 9, "Retour aux dragons", 0xFF00897B,
                    () -> { screen = SCR_DRAGONS; scroll = 0; invalidate(); });
            return y + 15;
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
                    float yUnits = y / u();
                    islandPan = screen == SCR_KINGDOM
                            && yUnits >= islandSceneTop - scroll && yUnits <= islandSceneBottom - scroll;
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    if ((screen == SCR_ARCHIPEL || screen == SCR_KINGDOM) && event.getPointerCount() >= 2) {
                        pinchDist = (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
                        dragged = true;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if ((screen == SCR_ARCHIPEL || screen == SCR_KINGDOM) && event.getPointerCount() >= 2 && pinchDist > 0) {
                        float nd = (float) Math.hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1));
                        camZoom = Math.max(0.55f, Math.min(2.6f, camZoom * nd / pinchDist));
                        pinchDist = nd; dragged = true; invalidate(); return true;
                    }
                    float dy = (lastY - y) / u();
                    if (Math.abs(y - downY) > 14 || Math.abs(x - downX) > 14) dragged = true;
                    if (dragged && (screen == SCR_ARCHIPEL || islandPan)) {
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
