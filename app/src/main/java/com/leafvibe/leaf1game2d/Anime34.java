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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Anime34 — Atelier Anime 34.0.
 * 32 activités jouables au doigt (choix éclairé par un indice + timing),
 * assets IA originaux gacha anime japonais détourés (pets, bâtiments,
 * icônes/effets) et fonds peints. Aucune forme géométrique comme sujet :
 * les seuls tracés restants sont cadres UI, barres et textes lisibles.
 * Coordonnées de design : 100 x 64 unités paysage.
 */
public final class Anime34 {
    public interface Callback { void onCommand(String op, JSONObject extra); }

    private Callback cb;
    private JSONObject modes;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private float u = 10f, ux = 10f, ox = 0f, oy = 0f, vw = 0f, vh = 0f; // 36 pleine largeur/hauteur
    private int tab = 0;
    private String selectedId = "";
    private int selectedChoice = -1;
    private long timingStart = System.currentTimeMillis();
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 64; }
    }; // 36 cache borné
    private Context ctx;

    private static final String[] TABS = {"🏰 Royaume", "🐉 Pets", "⚔️ Combat",
            "🤝 Social", "👑 Collection", "🌍 Monde"};
    private static final String[] CATS = {"Royaume", "Pets", "Combat",
            "Social", "Collection", "Monde"};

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
    public void open() { tab = 0; selectedId = ""; selectedChoice = -1;
        timingStart = System.currentTimeMillis(); }

    public Bitmap bitmap(String group, int index) {
        String prefix = group.equals("pets") ? "pet" : group.equals("buildings") ? "building" : "icon";
        String path = "anime34/" + group + "/" + prefix + String.format("%02d", Math.floorMod(index, 16)) + ".webp";
        return load(path);
    }
    public Bitmap background(String name) { return load("anime34/bg/" + name + ".webp"); }
    private Bitmap load(String path) {
        Bitmap b = cache.get(path);
        if (b != null || ctx == null) return b;
        // 36 décodage échantillonné : fonds ~1280, sprites ~512.
        int maxDim = path.contains("/bg/") ? 1280 : 512;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = ctx.getAssets().open(path)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            try (InputStream in = ctx.getAssets().open(path)) {
                b = BitmapFactory.decodeStream(in, null, opts);
            }
        } catch (Throwable ignored) { b = null; }
        if (b != null) cache.put(path, b);
        return b;
    }

    private float X(float x) { return ox + x * ux; }
    private float Y(float y) { return oy + y * u; }
    private void panel(Canvas c, float x, float y, float w, float h, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.2f * u, 1.2f * u, p);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFFFFD54F); p.setStrokeWidth(0.16f * u);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.2f * u, 1.2f * u, p);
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
        if (s == null) return "";
        if (p.measureText(s) <= maxW * ux) return s;
        String out = s;
        while (out.length() > 2 && p.measureText(out + "…") > maxW * ux)
            out = out.substring(0, out.length() - 1);
        return out + "…";
    }
    private void btn(Canvas c, float x, float y, float w, float h, String label,
                     int color, Runnable act) {
        btns.add(new Btn(x, y, w, h, act));
        panel(c, x, y, w, h, color);
        float size = Math.min(3f, h * 0.42f);
        text(c, fit(label, w - 1.2f, size), x + w / 2, y + h / 2 + size * 0.36f,
                size, Color.WHITE, Paint.Align.CENTER, true);
    }
    private void hot(float x, float y, float w, float h, Runnable act) {
        btns.add(new Btn(x, y, w, h, act));
    }
    private void drawSprite(Canvas c, Bitmap b, float cx, float cy, float size) {
        if (b == null) return;
        float sc = Math.min(size / Math.max(1, b.getWidth()), size / Math.max(1, b.getHeight()));
        float dw = b.getWidth() * sc, dh = b.getHeight() * sc;
        c.drawBitmap(b, null, new RectF(X(cx) - dw / 2 * u, Y(cy) - dh / 2 * u,
                X(cx) + dw / 2 * u, Y(cy) + dh / 2 * u), p);
    }
    private void drawBg(Canvas c, String name) {
        Bitmap b = background(name);
        if (b != null) { // 36 fond cover pleine zone, sans déformation
            float sc = Math.max(vw / b.getWidth(), vh / b.getHeight());
            float dw = b.getWidth() * sc, dh = b.getHeight() * sc;
            c.drawBitmap(b, null, new RectF((vw - dw) / 2f, (vh - dh) / 2f,
                    (vw + dw) / 2f, (vh + dh) / 2f), p);
        }
        p.setColor(0x6605030D);
        c.drawRect(X(0), Y(0), X(100), Y(64), p);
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
    private Bitmap spriteOf(JSONObject e) {
        int kind = e.optInt("sprite_kind", 0);
        return bitmap(kind == 0 ? "pets" : kind == 1 ? "buildings" : "icons",
                e.optInt("sprite", 0));
    }

    public void draw(Canvas c, float widthPx, float heightPx, long now) {
        btns.clear();
        u = heightPx / 64f; ux = widthPx / 100f; vw = widthPx; vh = heightPx; ox = 0f; oy = 0f; // 36
        drawBg(c, tab == 2 ? "battle" : tab == 1 ? "nursery" : "kingdom");
        text(c, "🎨 ATELIER ANIME 34 — tout IA anime", 2, 6, 4.3f, Color.WHITE,
                Paint.Align.LEFT, true);
        int plays = modes == null ? 0 : modes.optInt("plays");
        int wins = modes == null ? 0 : modes.optInt("wins");
        text(c, "32 activités jouables • " + plays + " parties • " + wins + " réussites",
                2, 10.2f, 2.8f, 0xFFFFE58A, Paint.Align.LEFT, true);
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            btn(c, 1.5f + i * 16.2f, 11.5f, 15.4f, 5f, TABS[i],
                    tab == i ? 0xE6AD1457 : 0xCC241B4D,
                    () -> { tab = t; selectedId = ""; selectedChoice = -1; });
        }
        JSONObject sel = selectedId.isEmpty() ? null : entry(selectedId);
        if (sel != null) drawDetail(c, sel, now);
        else drawGrid(c);
    }

    private void drawGrid(Canvas c) {
        JSONArray a = modes == null ? null : modes.optJSONArray("entries");
        if (a == null) {
            text(c, "L'atelier se réveille…", 50, 36, 4f, Color.WHITE, Paint.Align.CENTER, true);
            return;
        }
        int shown = 0;
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            if (e == null || !CATS[tab].equals(e.optString("cat"))) continue;
            int col = shown % 3, row = shown / 3;
            float x = 1.5f + col * 32.8f, y = 17.5f + row * 22f, w = 31.5f, h = 20.5f;
            panel(c, x, y, w, h, 0xD9120A2E);
            drawSprite(c, spriteOf(e), x + 8.5f, y + 9.5f, 17f);
            text(c, fit(e.optString("name"), 19, 3.1f), x + 17.5f, y + 5.5f, 3.1f,
                    Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(e.optString("desc"), 19, 2.35f), x + 17.5f, y + 9.2f, 2.35f,
                    0xFFE7E5FF, Paint.Align.LEFT, false);
            text(c, fit(e.optString("status"), 19, 2.35f), x + 17.5f, y + 13f, 2.35f,
                    0xFFFFE58A, Paint.Align.LEFT, true);
            int cost = e.optInt("food_cost");
            text(c, cost > 0 ? "🍖 " + cost : "Gratuit", x + 17.5f, y + 16.8f, 2.5f,
                    0xFFA7F3D0, Paint.Align.LEFT, true);
            final String id = e.optString("id");
            hot(x, y, w, h, () -> {
                selectedId = id; selectedChoice = -1;
                timingStart = System.currentTimeMillis();
            });
            shown++;
        }
        JSONArray journal = modes.optJSONArray("journal");
        if (journal != null && journal.length() > 0) {
            panel(c, 1.5f, 61.2f, 97, 2.6f, 0xCC0A0618);
            text(c, fit("📖 " + journal.optString(journal.length() - 1), 94, 2.2f),
                    50, 63.1f, 2.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        }
    }

    private void drawDetail(Canvas c, JSONObject e, long now) {
        panel(c, 1.5f, 17.5f, 97, 45.5f, 0xE6120A2E);
        drawSprite(c, spriteOf(e), 17, 38, 34f);
        text(c, fit(e.optString("name"), 58, 4.2f), 36, 23, 4.2f, Color.WHITE,
                Paint.Align.LEFT, true);
        text(c, fit(e.optString("desc"), 60, 2.9f), 36, 27.5f, 2.9f, 0xFFE7E5FF,
                Paint.Align.LEFT, false);
        text(c, fit("💡 " + e.optString("clue"), 60, 2.9f), 36, 31.5f, 2.9f,
                0xFFFFE58A, Paint.Align.LEFT, true);
        text(c, fit(e.optString("status"), 60, 2.7f), 36, 35.2f, 2.7f,
                0xFFA7F3D0, Paint.Align.LEFT, true);
        JSONArray opts = e.optJSONArray("options");
        for (int i = 0; i < 3; i++) {
            final int choice = i;
            String label = opts == null ? "Choix " + (i + 1) : opts.optString(i);
            btn(c, 36 + i * 20.8f, 37f, 19.8f, 6f, label,
                    selectedChoice == i ? 0xE6AD1457 : 0xCC3949AB,
                    () -> selectedChoice = choice);
        }
        // Timing : marqueur qui oscille, zone dorée au centre.
        float bx = 36, bw = 61, by = 46;
        panel(c, bx, by, bw, 4.5f, 0xCC0A0618);
        p.setColor(0xFFFFD54F);
        c.drawRect(X(bx + bw * 0.42f), Y(by), X(bx + bw * 0.58f), Y(by + 4.5f), p);
        float phase = ((now - timingStart) % 2400) / 2400f;
        float marker = phase < 0.5f ? phase * 2f : 2f - phase * 2f;
        drawSprite(c, bitmap("icons", 15), bx + marker * bw, by + 2.25f, 6.5f);
        text(c, "Touche VALIDER quand l'étoile est dans la zone dorée !",
                66.5f, 54.5f, 2.8f, Color.WHITE, Paint.Align.CENTER, true);
        btn(c, 36, 56f, 28, 6f, "◀ Retour", 0xCC475569,
                () -> { selectedId = ""; selectedChoice = -1; });
        final String id = e.optString("id");
        btn(c, 66, 56f, 30, 6f, selectedChoice < 0 ? "Choisis d'abord" : "🌟 VALIDER",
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
                    cb.onCommand("feature34", extra);
                    timingStart = System.currentTimeMillis();
                });
    }

    public boolean touch(float xPx, float yPx, float widthPx, float heightPx, long now) {
        u = heightPx / 64f; ux = widthPx / 100f; vw = widthPx; vh = heightPx; ox = 0f; oy = 0f;
        float x = xPx / ux, y = yPx / u;
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) { b.act.run(); return true; }
        }
        return false;
    }
}
