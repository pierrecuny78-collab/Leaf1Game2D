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

    private static final int SCR_KINGDOM = 0, SCR_DRAGONS = 1, SCR_BREED = 2,
            SCR_BATTLE = 3, SCR_ADVENTURE = 4, SCR_MORE = 5;
    private static final String[] NAV = {"🏰 Royaume", "🐉 Dragons", "🥚 Élevage",
            "⚔️ Combat", "🗺️ Aventure", "🎁 Plus"};

    private JSONObject state;
    private int screen = SCR_KINGDOM;
    private float scroll = 0;
    private int selectedDragon = -1;
    private int breedA = -1, breedB = -1;
    private int shopElement = 0;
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
            if (r.has("state")) state = r.getJSONObject("state");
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
    private JSONObject speciesOf(String id) {
        JSONArray cat = arr("catalog");
        for (int i = 0; i < cat.length(); i++) {
            JSONObject s = cat.optJSONObject(i);
            if (s != null && id.equals(s.optString("id"))) return s;
        }
        return new JSONObject();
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
            textCenter(c, label, x + w / 2f, y + h / 2f + size * 0.36f, size, Color.WHITE, true);
            buttons.add(new Btn(x * u(), (y - buttonScrollOffset) * u(), w * u(), h * u(), label, color, action));
        }
        private void bar(Canvas c, float x, float y, float w, float h, float ratio, int color) {
            card(c, x, y, w, h, 0x66000000);
            if (ratio > 0) card(c, x, y, Math.max(2, w * Math.min(1, ratio)), h, color);
        }

        /** Procedural original dragon: body, wings, horns, tail vary by seed/stage. */
        private void drawDragon(Canvas c, float cx, float cy, float size, JSONObject species,
                                int stage, boolean flip) {
            int element = species.optInt("element");
            int seed = species.optInt("seed", 1);
            int main = elementColor(element);
            int accent = elementColor2(element);
            float t = calmMode() ? 0 : (System.currentTimeMillis() % 2000) / 2000f;
            float bob = (float) Math.sin(t * Math.PI * 2 + seed) * size * 0.04f;
            float s = size * (stage == 0 ? 0.62f : stage == 1 ? 0.82f : 1f);
            float dir = flip ? -1 : 1;
            c.save();
            c.translate(cx * u(), (cy + bob / u()) * u());
            c.scale(dir, 1);
            float wingFlap = calmMode() ? 0 : (float) Math.sin(t * Math.PI * 4 + seed) * s * 0.12f;
            // Tail
            paint.setColor(main);
            Path tail = new Path();
            tail.moveTo(-s * 0.35f * u(), s * 0.25f * u());
            tail.quadTo(-s * 0.95f * u(), s * 0.35f * u(), -s * 1.05f * u(), -s * 0.05f * u());
            tail.quadTo(-s * 0.7f * u(), s * 0.05f * u(), -s * 0.3f * u(), s * 0.05f * u());
            tail.close();
            c.drawPath(tail, paint);
            // Tail tip (leaf)
            paint.setColor(0xFF66BB6A);
            c.drawCircle(-s * 1.05f * u(), -s * 0.08f * u(), s * 0.13f * u(), paint);
            // Far wing
            paint.setColor(accent);
            paint.setAlpha(190);
            Path wing2 = new Path();
            wing2.moveTo(-s * 0.1f * u(), -s * 0.25f * u());
            wing2.lineTo(-s * 0.85f * u(), (-s * 0.95f - wingFlap) * u());
            wing2.lineTo(-s * 0.45f * u(), -s * 0.35f * u());
            wing2.lineTo(-s * 0.75f * u(), -s * 0.1f * u());
            wing2.close();
            c.drawPath(wing2, paint);
            paint.setAlpha(255);
            // Body
            paint.setColor(main);
            c.drawOval(new RectF(-s * 0.55f * u(), -s * 0.45f * u(), s * 0.55f * u(), s * 0.5f * u()), paint);
            // Belly
            paint.setColor(accent);
            c.drawOval(new RectF(-s * 0.28f * u(), -s * 0.12f * u(), s * 0.38f * u(), s * 0.46f * u()), paint);
            // Spots by seed
            paint.setColor(accent);
            paint.setAlpha(160);
            for (int i = 0; i < 3 + seed % 3; i++) {
                float px = (-0.35f + ((seed * (i + 3)) % 60) / 100f) * s;
                float py = (-0.35f + ((seed * (i + 7)) % 40) / 100f) * s;
                c.drawCircle(px * u(), py * u(), s * 0.07f * u(), paint);
            }
            paint.setAlpha(255);
            // Legs
            paint.setColor(main);
            c.drawRoundRect(new RectF(-s * 0.42f * u(), s * 0.32f * u(), -s * 0.18f * u(), s * 0.62f * u()), s * 0.1f * u(), s * 0.1f * u(), paint);
            c.drawRoundRect(new RectF(s * 0.18f * u(), s * 0.32f * u(), s * 0.42f * u(), s * 0.62f * u()), s * 0.1f * u(), s * 0.1f * u(), paint);
            // Near wing
            paint.setColor(accent);
            Path wing = new Path();
            wing.moveTo(s * 0.05f * u(), -s * 0.3f * u());
            wing.lineTo(-s * 0.55f * u(), (-s * 1.15f - wingFlap) * u());
            wing.lineTo(-s * 0.2f * u(), -s * 0.45f * u());
            wing.lineTo(-s * 0.45f * u(), -s * 0.12f * u());
            wing.close();
            c.drawPath(wing, paint);
            // Head
            paint.setColor(main);
            c.drawCircle(s * 0.52f * u(), -s * 0.48f * u(), s * 0.34f * u(), paint);
            // Snout
            paint.setColor(accent);
            c.drawOval(new RectF(s * 0.62f * u(), -s * 0.52f * u(), s * 1.02f * u(), -s * 0.22f * u()), paint);
            // Horns (grow with stage)
            paint.setColor(0xFFFFF8E1);
            float horn = s * (0.18f + stage * 0.14f);
            Path h1 = new Path();
            h1.moveTo(s * 0.38f * u(), -s * 0.72f * u());
            h1.lineTo((s * 0.38f - horn * 0.5f) * u(), (-s * 0.72f - horn) * u());
            h1.lineTo(s * 0.55f * u(), -s * 0.78f * u());
            h1.close();
            c.drawPath(h1, paint);
            // Ear fin
            paint.setColor(accent);
            Path fin = new Path();
            fin.moveTo(s * 0.28f * u(), -s * 0.55f * u());
            fin.lineTo(s * 0.02f * u(), -s * 0.8f * u());
            fin.lineTo(s * 0.3f * u(), -s * 0.32f * u());
            fin.close();
            c.drawPath(fin, paint);
            // Eye
            paint.setColor(Color.WHITE);
            c.drawCircle(s * 0.58f * u(), -s * 0.55f * u(), s * 0.11f * u(), paint);
            paint.setColor(0xFF263238);
            c.drawCircle(s * 0.61f * u(), -s * 0.55f * u(), s * 0.055f * u(), paint);
            // Nostril + smile
            paint.setColor(0xFF263238);
            c.drawCircle(s * 0.9f * u(), -s * 0.42f * u(), s * 0.03f * u(), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.5f, s * 0.035f * u()));
            c.drawArc(new RectF(s * 0.66f * u(), -s * 0.48f * u(), s * 0.95f * u(), -s * 0.2f * u()),
                    20, 90, false, paint);
            paint.setStyle(Paint.Style.FILL);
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
                case SCR_BREED: y = drawBreed(c, y); break;
                case SCR_BATTLE: y = drawBattle(c, y); break;
                case SCR_ADVENTURE: y = drawAdventure(c, y); break;
                default: y = drawMore(c, y); break;
            }
            contentHeight = y - top;
            buttonScrollOffset = 0;
            c.restore();
            float maxScroll = Math.max(0, contentHeight - (bottom - top) + 4);
            if (scroll > maxScroll) scroll = maxScroll;
            if (scroll < 0) scroll = 0;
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
            text(c, "🪙 " + state.optLong("gold"), 68, 6.5f, 4.2f, 0xFFFFE58A, true);
            text(c, "🍖 " + state.optLong("food") + "   💎 " + state.optLong("gems"),
                    68, 12.5f, 4.2f, Color.WHITE, true);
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
                    "4. Combats en équipe de 3, aventure, arène, quêtes.",
                    "5. Tout est sauvegardé automatiquement sur ton téléphone.",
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
                drawDragon(c, 20 + shown * 20, y + 23, 11, speciesOf(d.optString("species")),
                        d.optInt("stage"), shown % 2 == 1);
                shown++;
            }
            if (shown == 0) textCenter(c, "Range tes dragons dans des habitats !", 50, y + 24, 4, Color.WHITE, false);
            y += 37;
            button(c, 3, y, 45, 10, "🪙 Récolter", 0xFFEF6C00, () -> command("collect", null, true));
            long chestIn = state.optLong("chest_ready_in");
            button(c, 52, y, 45, 10, chestIn <= 0 ? "🎁 Coffre prêt !" : "🎁 Coffre " + fmtTime(chestIn),
                    chestIn <= 0 ? 0xFF8E24AA : 0xFF546E7A, () -> command("chest_open", null, true));
            y += 13;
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
                drawDragon(c, x + 23, y + 13, 10, sp, d.optInt("stage"), false);
                textCenter(c, (d.optBoolean("fav") ? "⭐ " : "") + d.optString("name"),
                        x + 23, y + 24.5f, 4, Color.WHITE, true);
                textCenter(c, elementName(d.optInt("element")) + " • Niv." + d.optInt("level")
                                + " • " + sp.optString("rarity_name"),
                        x + 23, y + 28 - 0.5f, 3.1f, 0xFFC8E6C9, false);
                final int id = d.optInt("id");
                button(c, x, y, 46, 28, "", 0x00000000, () -> { selectedDragon = id; invalidate(); });
                // Re-draw labels above the transparent touch button.
                textCenter(c, (d.optBoolean("fav") ? "⭐ " : "") + d.optString("name"),
                        x + 23, y + 24.5f, 4, Color.WHITE, true);
                if (i == list.size() - 1) y += 30;
            }
            if (list.isEmpty()) { textCenter(c, "Aucun dragon trouvé", 50, y + 8, 4.5f, Color.WHITE, false); y += 14; }
            y += 3;
            JSONObject d = dragonById(selectedDragon);
            if (d != null) {
                JSONObject sp = speciesOf(d.optString("species"));
                card(c, 3, y, 94, 46, 0xFF1B4D3E);
                drawDragon(c, 20, y + 17, 13, sp, d.optInt("stage"), false);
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
                bar(c, 36, y + 33, 56, 3, d.optInt("xp_next") == 0 ? 0
                        : d.optInt("xp") / (float) d.optInt("xp_next"), 0xFF69F0AE);
                final int id = d.optInt("id");
                float by = y + 39;
                button(c, 4, by, 22, 8, "🍖 " + d.optInt("feed_cost"), 0xFFEF6C00,
                        () -> command("feed", extra("dragon_id", id), true));
                button(c, 27.5f, by, 22, 8, d.optInt("stage") >= 2 ? "Adulte" : "✨ Évoluer", 0xFF8E24AA,
                        () -> command("evolve", extra("dragon_id", id), true));
                button(c, 51, by, 22, 8, "✏️ Nom", 0xFF00897B,
                        () -> textDialog("Nouveau nom", d.optString("name"),
                                v -> command("rename", extra("dragon_id", id, "name", v), true)));
                button(c, 74.5f, by, 22, 8, d.optBoolean("fav") ? "⭐ Favori" : "☆ Favori", 0xFFAD1457,
                        () -> command("favorite", extra("dragon_id", id), true));
                y += 49;
                button(c, 3, y, 30, 9, "🏠 Habitat élément", 0xFF43A047,
                        () -> command("house", extra("dragon_id", id, "element", d.optInt("element")), true));
                button(c, 35, y, 30, 9, "🧭 Expédition", 0xFF3949AB, () -> {
                    screen = SCR_MORE; scroll = 0; invalidate();
                });
                button(c, 67, y, 30, 9, "🕊️ Libérer", 0xFF546E7A,
                        () -> confirmDialog("Libérer " + d.optString("name") + " ?",
                                "Il repartira en liberté contre de l'or. Irréversible.",
                                () -> command("release", extra("dragon_id", id), true)));
                y += 12;
            }
            return y;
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
                if (a != null) drawDragon(c, 22, y + 14, 10, speciesOf(a.optString("species")), a.optInt("stage"), false);
                textCenter(c, "💞", 50, y + 15, 7, Color.WHITE, true);
                if (b != null) drawDragon(c, 78, y + 14, 10, speciesOf(b.optString("species")), b.optInt("stage"), true);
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
                    drawDragon(c, x + 14, y + 11, 8, speciesOf(d.optString("species")), d.optInt("stage"), false);
                    text(c, d.optString("name"), x + 25, y + 9, 4, Color.WHITE, true);
                    text(c, elementName(d.optInt("element")) + " Niv." + d.optInt("level"),
                            x + 25, y + 15, 3.4f, 0xFFC8E6C9, false);
                    final int id = d.optInt("id");
                    button(c, x, y, 46, 24, "", 0x00000000, () -> {
                        if (breedA == id) breedA = -1;
                        else if (breedB == id) breedB = -1;
                        else if (breedA < 0) breedA = id;
                        else if (breedB < 0) breedB = id;
                        else breedA = id;
                        invalidate();
                    });
                    text(c, d.optString("name"), x + 25, y + 9, 4, Color.WHITE, true);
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
                    drawDragon(c, 20 + i * 30, y + 12, 11, speciesOf(d.optString("species")), d.optInt("stage"), false);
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
                y += 16;
                textCenter(c, "Chaque élément bat les deux suivants du cercle :", 50, y + 4, 3.7f, 0xFFB9F6CA, false);
                textCenter(c, "Feu→Eau→Nature→Terre→Foudre→Glace→Lumière→Ombre→Métal→Esprit→Feu",
                        50, y + 9.5f, 3.3f, 0xFFFFE58A, false);
                return y + 14;
            }
            // Active or finished battle.
            text(c, "⚔️ " + battle.optString("mode") + " — tour " + battle.optInt("turn"),
                    3, y + 5, 5, Color.WHITE, true);
            y += 8;
            JSONArray enemy = battle.optJSONArray("enemy");
            JSONArray player = battle.optJSONArray("player");
            if (enemy != null) {
                for (int i = 0; i < enemy.length(); i++) {
                    JSONObject f = enemy.optJSONObject(i);
                    if (f == null) continue;
                    float cx = enemy.length() == 1 ? 50 : 20 + i * 30;
                    drawDragon(c, cx, y + 13, enemy.length() == 1 ? 15 : 11,
                            speciesOf(f.optString("species")), f.optInt("stage"), true);
                    textCenter(c, f.optString("name") + " Niv." + f.optInt("level"), cx, y + 25, 3.6f, Color.WHITE, true);
                    bar(c, cx - 13, y + 26.5f, 26, 3,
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
                    drawDragon(c, cx, y + 13, 11, speciesOf(f.optString("species")), f.optInt("stage"), false);
                    textCenter(c, f.optString("name") + " Niv." + f.optInt("level"), cx, y + 25, 3.6f, Color.WHITE, true);
                    bar(c, cx - 13, y + 26.5f, 26, 3,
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
                button(c, 15, y, 70, 11, "Retour", 0xFF43A047,
                        () -> command("battle_flee", null, false));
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

        private float drawMore(Canvas c, float y) {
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
            textCenter(c, "LeafDragons 1.0.0 — C++ natif, aucun achat réel, aucune pub.",
                    50, y + 4, 3.4f, 0xFF81C784, false);
            return y + 9;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX(), y = event.getY();
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downY = lastY = y;
                    dragged = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dy = (lastY - y) / u();
                    if (Math.abs(y - downY) > 14) dragged = true;
                    if (dragged) {
                        scroll += dy;
                        if (scroll < 0) scroll = 0;
                        invalidate();
                    }
                    lastY = y;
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
            }
            return super.onTouchEvent(event);
        }
    }
}
