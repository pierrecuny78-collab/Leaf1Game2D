package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * War36 — Guerre 36.0 : mécaniques profondes manquantes vs Castle Clash,
 * Clash of Lords 1/2, Clash of Clans, Clash Royale, Monster Legends,
 * Dragon City et Pokémon, en version originale simulée hors ligne.
 * 48 systèmes jouables (choix éclairé + timing), 6 onglets, effets moteur
 * réels (puissance, défense, butin, progression). Pleine largeur réelle :
 * la largeur de design s'étend avec l'écran, rien sous la navigation.
 * Assets : titans IA anime 35 détourés, aucun asset copié.
 */
public final class War36 {
    public interface Callback { void onCommand(String op, JSONObject extra); }

    private Callback cb;
    private JSONObject modes;
    private Context ctx;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private float u = 10f, dw = 100f;
    private int tab = 0;
    private String selectedId = "";
    private int selectedChoice = -1;
    private long timingStart = System.currentTimeMillis();
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 24;
        }
    };

    private static final String[] TABS = {"⚔️ Guerre", "🦸 Héros", "🏰 Base",
            "🤝 Guilde", "🗺️ Campagne", "🐲 Collection"};
    private static final String[] CATS = {"Guerre", "Héros", "Base",
            "Guilde", "Campagne", "Collection"};

    private static final class Btn {
        RectF r; Runnable act;
        Btn(float x, float y, float w, float h, Runnable a) {
            r = new RectF(x, y, x + w, y + h); act = a;
        }
    }
    private final List<Btn> btns = new ArrayList<>();

    public void setContext(Context c) { ctx = c; }
    public void setCallback(Callback c) { cb = c; }
    public void setState(JSONObject m) { modes = m; }
    public void open() {
        tab = 0; selectedId = ""; selectedChoice = -1;
        timingStart = System.currentTimeMillis();
    }

    private Bitmap load(String path, int maxDim) {
        Bitmap b = cache.get(path);
        if (b != null || ctx == null) return b;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = ctx.getAssets().open(path)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim)
                sample *= 2;
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inSampleSize = sample;
            try (InputStream in = ctx.getAssets().open(path)) {
                b = BitmapFactory.decodeStream(in, null, opt);
            }
        } catch (Throwable ignored) { b = null; }
        if (b != null) cache.put(path, b);
        return b;
    }
    private Bitmap titan(int i) {
        return load("anime35/pets/pet" + String.format("%02d", Math.floorMod(i, 64)) + ".webp", 512);
    }
    private Bitmap bg(String n) { return load("anime35/bg/" + n + ".webp", 1280); }

    private float X(float x) { return x * u; }
    private float Y(float y) { return y * u; }
    private void panel(Canvas c, float x, float y, float w, float h, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.1f * u, 1.1f * u, p);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFFFFD54F); p.setStrokeWidth(0.14f * u);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.1f * u, 1.1f * u, p);
        p.setStyle(Paint.Style.FILL);
    }
    private void text(Canvas c, String s, float x, float y, float size, int color,
                      Paint.Align align, boolean bold) {
        p.setColor(color); p.setTextSize(size * u); p.setTextAlign(align);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setShadowLayer(size * u * 0.12f, 0f, size * u * 0.06f, 0xAA000000);
        c.drawText(s == null ? "" : s, X(x), Y(y), p);
        p.clearShadowLayer();
    }
    private String fit(String s, float maxW, float size) {
        p.setTextSize(size * u);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        if (s == null) return "";
        if (p.measureText(s) <= maxW * u) return s;
        String out = s;
        while (out.length() > 2 && p.measureText(out + "…") > maxW * u)
            out = out.substring(0, out.length() - 1);
        return out + "…";
    }
    private void btn(Canvas c, float x, float y, float w, float h, String label,
                     int color, Runnable act) {
        btns.add(new Btn(x, y, w, h, act));
        panel(c, x, y, w, h, color);
        float size = Math.max(2.2f, Math.min(3f, h * 0.42f));
        text(c, fit(label, w - 1.2f, size), x + w / 2, y + h / 2 + size * 0.36f,
                size, Color.WHITE, Paint.Align.CENTER, true);
    }
    private void hot(float x, float y, float w, float h, Runnable act) {
        btns.add(new Btn(x, y, w, h, act));
    }
    private void sprite(Canvas c, Bitmap b, float cx, float cy, float size) {
        if (b == null) return;
        float sc = Math.min(size / Math.max(1, b.getWidth()), size / Math.max(1, b.getHeight()));
        float w = b.getWidth() * sc, h = b.getHeight() * sc;
        c.drawBitmap(b, null, new RectF(X(cx - w / 2), Y(cy - h / 2),
                X(cx + w / 2), Y(cy + h / 2)), p);
    }
    private String costLabel(JSONObject e) {
        int food = e.optInt("food_cost"), gold = e.optInt("gold_cost");
        if (food <= 0 && gold <= 0) return "Gratuit";
        StringBuilder sb = new StringBuilder();
        if (food > 0) sb.append("🍖 ").append(food);
        if (gold > 0) { if (sb.length() > 0) sb.append(" • "); sb.append("🪙 ").append(gold); }
        return sb.toString();
    }
    private JSONObject entry(String id) {
        JSONArray a = modes == null ? null : modes.optJSONArray("entries");
        if (a == null) return null;
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            if (e != null && id.equals(e.optString("id"))) return e;
        }
        return null;
    }

    public void draw(Canvas c, float widthPx, float heightPx, long now) {
        btns.clear();
        u = heightPx / 64f;
        dw = widthPx / u;
        if (dw < 100f) { u = widthPx / 100f; dw = 100f; }
        Bitmap b = bg(tab == 2 || tab == 3 ? "kingdom" : "battle");
        if (b != null) {
            float sc = Math.max(dw / b.getWidth(), 64f / b.getHeight());
            float w = b.getWidth() * sc, h = b.getHeight() * sc;
            c.drawBitmap(b, null, new RectF(X(dw / 2 - w / 2), Y(32 - h / 2),
                    X(dw / 2 + w / 2), Y(32 + h / 2)), p);
        }
        p.setColor(0x5905030D);
        c.drawRect(0, 0, widthPx, heightPx, p);
        text(c, "⚔️ GUERRE 36 — le royaume qui répond", 2, 5.6f, 4.2f,
                Color.WHITE, Paint.Align.LEFT, true);
        int plays = modes == null ? 0 : modes.optInt("plays");
        int wins = modes == null ? 0 : modes.optInt("wins");
        int power = modes == null ? 0 : modes.optInt("war_power");
        text(c, fit("48 systèmes • " + plays + " actions • " + wins
                        + " réussites • puissance guerre +" + power
                        + " (défense et raid réels, dresseurs simulés hors ligne)",
                        dw - 4, 2.7f),
                2, 9.4f, 2.7f, 0xFFFFE58A, Paint.Align.LEFT, true);
        float tabW = (dw - 3f) / 6f;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            btn(c, 1.5f + i * tabW, 10.6f, tabW - 0.8f, 5.4f, TABS[i],
                    tab == i ? 0xE6AD1457 : 0xCC1B1035,
                    () -> { tab = t; selectedId = ""; selectedChoice = -1; });
        }
        JSONObject sel = selectedId.isEmpty() ? null : entry(selectedId);
        if (sel != null) drawDetail(c, sel, now);
        else drawGrid(c);
    }

    private void drawGrid(Canvas c) {
        JSONArray a = modes == null ? null : modes.optJSONArray("entries");
        if (a == null) {
            text(c, "La guerre se prépare…", dw / 2, 36, 4f, Color.WHITE,
                    Paint.Align.CENTER, true);
            return;
        }
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            if (e != null && CATS[tab].equals(e.optString("cat"))) list.add(e);
        }
        int cols = 4;
        float gap = 1.2f, x0 = 1.5f, y0 = 17f;
        float cw = (dw - 3f - gap * (cols - 1)) / cols;
        float ch = 20.5f;
        for (int i = 0; i < list.size() && i < 8; i++) {
            JSONObject e = list.get(i);
            float x = x0 + (i % cols) * (cw + gap);
            float y = y0 + (i / cols) * (ch + 1.2f);
            panel(c, x, y, cw, ch, 0xD9120A2E);
            sprite(c, titan(e.optInt("sprite", i * 7)), x + cw * 0.24f, y + 9.5f, 16f);
            float tx = x + cw * 0.46f, tw = cw * 0.52f;
            text(c, fit(e.optString("name"), tw, 2.9f), tx, y + 4.6f, 2.9f,
                    Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(e.optString("desc"), tw, 2.2f), tx, y + 8.4f, 2.2f,
                    0xFFE7E5FF, Paint.Align.LEFT, false);
            text(c, fit(e.optString("status"), tw, 2.2f), tx, y + 12f, 2.2f,
                    0xFFFFE58A, Paint.Align.LEFT, true);
            String cost = costLabel(e);
            text(c, fit(cost + " • " + e.optInt("today") + "/" + e.optInt("today_max", 3)
                            + " aujourd'hui", tw, 2.3f),
                    tx, y + 15.8f, 2.3f, 0xFFA7F3D0, Paint.Align.LEFT, true);
            text(c, "▶ Jouer", x + cw - 1.5f, y + 19.2f, 2.5f,
                    0xFF67E8F9, Paint.Align.RIGHT, true);
            final String id = e.optString("id");
            hot(x, y, cw, ch, () -> {
                selectedId = id; selectedChoice = -1;
                timingStart = System.currentTimeMillis();
            });
        }
        JSONArray journal = modes.optJSONArray("journal");
        if (journal != null && journal.length() > 0) {
            panel(c, 1.5f, 60.6f, dw - 3f, 3f, 0xCC0A0618);
            text(c, fit("📖 " + journal.optString(journal.length() - 1), dw - 6f, 2.2f),
                    dw / 2, 62.7f, 2.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        }
    }

    private void drawDetail(Canvas c, JSONObject e, long now) {
        panel(c, 1.5f, 17f, dw - 3f, 46.6f, 0xE6120A2E);
        sprite(c, titan(e.optInt("sprite", 0)), dw * 0.16f, 39f, 38f);
        float tx = dw * 0.32f, tw = dw * 0.65f;
        text(c, fit(e.optString("name"), tw, 4.2f), tx, 22.5f, 4.2f,
                Color.WHITE, Paint.Align.LEFT, true);
        text(c, fit(e.optString("desc"), tw, 2.8f), tx, 26.8f, 2.8f,
                0xFFE7E5FF, Paint.Align.LEFT, false);
        text(c, fit("💡 " + e.optString("clue"), tw, 2.8f), tx, 30.6f, 2.8f,
                0xFFFFE58A, Paint.Align.LEFT, true);
        text(c, fit(e.optString("status") + " • " + costLabel(e),
                        tw, 2.6f),
                tx, 34.2f, 2.6f, 0xFFA7F3D0, Paint.Align.LEFT, true);
        JSONArray opts = e.optJSONArray("options");
        float ow = (tw - 2.4f) / 3f;
        for (int i = 0; i < 3; i++) {
            final int choice = i;
            String label = opts == null ? "Choix " + (i + 1) : opts.optString(i);
            btn(c, tx + i * (ow + 1.2f), 36f, ow, 6.4f, label,
                    selectedChoice == i ? 0xE6AD1457 : 0xCC3949AB,
                    () -> selectedChoice = choice);
        }
        float bx = tx, bw = tw, by = 44.6f;
        panel(c, bx, by, bw, 4.6f, 0xCC0A0618);
        p.setColor(0xFFFFD54F);
        c.drawRect(X(bx + bw * 0.42f), Y(by), X(bx + bw * 0.58f), Y(by + 4.6f), p);
        float phase = ((now - timingStart) % 2400) / 2400f;
        float marker = phase < 0.5f ? phase * 2f : 2f - phase * 2f;
        sprite(c, titan(20), bx + marker * bw, by + 2.3f, 7f);
        text(c, "Touche VALIDER quand le titan est dans la zone dorée !",
                tx + tw / 2, 52.8f, 2.7f, Color.WHITE, Paint.Align.CENTER, true);
        btn(c, tx, 54.6f, tw * 0.38f, 6.6f, "◀ Retour", 0xCC475569,
                () -> { selectedId = ""; selectedChoice = -1; });
        final String id = e.optString("id");
        btn(c, tx + tw * 0.44f, 54.6f, tw * 0.56f, 6.6f,
                selectedChoice < 0 ? "Choisis d'abord" : "⚔️ VALIDER",
                selectedChoice < 0 ? 0xCC475569 : 0xE6AD1457, () -> {
                    if (selectedChoice < 0 || cb == null) return;
                    float ph = ((System.currentTimeMillis() - timingStart) % 2400) / 2400f;
                    float mk = ph < 0.5f ? ph * 2f : 2f - ph * 2f;
                    int quality = Math.max(0, Math.min(100,
                            (int) Math.round(100 - Math.abs(mk - 0.5f) * 200)));
                    JSONObject extra = new JSONObject();
                    try {
                        extra.put("id", id);
                        extra.put("choice", selectedChoice);
                        extra.put("quality", quality);
                    } catch (Exception ignored) {}
                    cb.onCommand("feature36", extra);
                    timingStart = System.currentTimeMillis();
                });
    }

    public boolean touch(float xPx, float yPx, float widthPx, float heightPx, long now) {
        u = heightPx / 64f;
        dw = widthPx / u;
        if (dw < 100f) { u = widthPx / 100f; dw = 100f; }
        float x = xPx / u, y = yPx / u;
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) { b.act.run(); return true; }
        }
        return true;
    }
}
