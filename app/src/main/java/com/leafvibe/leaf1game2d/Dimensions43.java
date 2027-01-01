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
 * Dimensions43 — Leaf of Legend 43.0.
 * Menu 2D jouable (dans MainActivity), Royaume 3D, raid losange,
 * monde MMO 4D (couches de temps, échos, portails — simulé hors ligne),
 * monde sauvage 5D (dimensions/biomes, radar), hub Combat au style
 * différent avec jeux nommés 1 VS 1 … 6 VS 6, élevage/œufs/index/
 * inventaire/équipes rassemblés, personnalisation des pets originale.
 * Assets IA originaux anime43, aucun asset copié, aucun achat réel.
 * Toutes les images de pets/cartes sont dessinées en "contain" :
 * ratio natif préservé, jamais étirées.
 */
public final class Dimensions43 {
    public interface Callback { void onAction(String action); }

    private Callback cb;
    private JSONObject modes;      // modes43
    private JSONArray dragons;     // pets possédés
    private Context ctx;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private float u = 10f, dw = 100f;
    private int tab = 0;           // 44: 0 MMO 4D, 1 Sauvage 5D, 2 Combat, 3 Élevage, 4 Style
    private int petIdx = 0;
    private int aura = 1, accessory = 1, palette = 1, trail = 1;
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 16;
        }
    };
    private static final String[] TABS = {"🕰️ MMO 4D", "🌌 Sauvage 5D",
            "⚔️ Combat & jeux", "🥚 Élevage & équipes", "🎨 Style du pet"};

    private static final class Btn {
        RectF r; Runnable act;
        Btn(float x, float y, float w, float h, Runnable a) {
            r = new RectF(x, y, x + w, y + h); act = a;
        }
    }
    private final List<Btn> btns = new ArrayList<>();

    public void setContext(Context c) { ctx = c; }
    public void setCallback(Callback c) { cb = c; }
    public void setState(JSONObject m, JSONArray owned) { modes = m; dragons = owned; }
    public void open(int t) { tab = Math.max(0, Math.min(4, t)); }
    public void setChosenPet44(int id) { chosenPet44 = id; }
    private int chosenPet44 = -1;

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
        p.setTextSize(size * u); p.setTypeface(Typeface.DEFAULT_BOLD);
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
    /** Fond plein cadre : cover = recadre sans jamais déformer. */
    private void cover(Canvas c, Bitmap b, float x, float y, float w, float h) {
        if (b == null) return;
        float sc = Math.max(w / b.getWidth(), h / b.getHeight());
        float bw = b.getWidth() * sc, bh = b.getHeight() * sc;
        c.save(); c.clipRect(X(x), Y(y), X(x + w), Y(y + h));
        c.drawBitmap(b, null, new RectF(X(x + w / 2 - bw / 2), Y(y + h / 2 - bh / 2),
                X(x + w / 2 + bw / 2), Y(y + h / 2 + bh / 2)), p);
        c.restore();
    }
    private void act(String a) { if (cb != null) cb.onAction(a); }

    public boolean touch(float px, float py) {
        float x = px / u, y = py / u;
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) { b.act.run(); return true; }
        }
        return false;
    }

    public void draw(Canvas c, float widthPx, float heightPx, long now) {
        btns.clear();
        u = heightPx / 64f; dw = widthPx / u;
        if (dw < 100f) { u = widthPx / 100f; dw = 100f; }
        String bg = tab == 0 ? "anime43/mmo4d.webp"
                : tab == 1 ? "anime43/wild5d.webp"
                : tab == 2 ? "anime43/combat.webp" : "anime43/menu2d.webp";
        cover(c, load(bg, 1600), 0, 0, dw, 64f);
        p.setColor(0x5905030D); c.drawRect(0, 0, widthPx, heightPx, p);
        text(c, tab == 0 ? "🕰️ MONDE MMO 4D — couches de temps"
                : tab == 1 ? "🌌 MONDE SAUVAGE 5D — dimensions"
                : "🌌 DIMENSIONS — menu 2D • royaume 3D • MMO 4D • sauvage 5D",
                2, 5.4f, 4.2f, Color.WHITE, Paint.Align.LEFT, true);
        btn(c, dw - 24, 1.2f, 22, 6.4f, "↩️ Menu 2D", 0xE6312E81, () -> act("route:menu"));
        float tw = (dw - 4f) / 5f;
        for (int i = 0; i < 5; i++) {
            final int t = i;
            btn(c, 2 + i * tw, 7, tw - 1, 7, TABS[i],
                    tab == i ? 0xE6AD1457 : 0xCC17082E, () -> tab = t);
        }
        if (tab == 0) drawMmo4d(c);
        else if (tab == 1) drawWild5d(c);
        else if (tab == 2) drawCombat(c);
        else if (tab == 3) drawElevage(c);
        else drawStyle(c);
    }

    private void drawMmo4d(Canvas c) { drawWorld44(c, true); }
    private void drawWild5d(Canvas c) { drawWorld44(c, false); }
    private void drawWorld44(Canvas c, boolean mmo) {
        // --- MMO 4D : couches de temps ---
        float w2 = dw - 4f;
        if (mmo) {
        panel(c, 2, 15.5f, w2, 46, 0xB317082E);
        cover(c, load("anime43/mmo4d.webp", 1200), 3, 16.5f, w2 - 2, 15);
        text(c, "🕰️ MONDE MMO 4D", 4, 35, 3.8f, 0xFFFFE58A, Paint.Align.LEFT, true);
        text(c, fit("4 couches de temps, échos et portails.", w2 - 3, 2.8f),
                4, 38.6f, 2.8f, Color.WHITE, Paint.Align.LEFT, false);
        text(c, fit("Dresseurs/guilde visibles, simulés hors ligne.", w2 - 3, 2.8f),
                4, 42, 2.8f, 0xFF67E8F9, Paint.Align.LEFT, false);
        JSONArray layers = modes == null ? null : modes.optJSONArray("layers");
        int activeLayer = modes == null ? 1 : modes.optInt("layer", 1);
        for (int i = 0; i < 4; i++) {
            final int li = i;
            String name = layers != null && layers.optJSONObject(i) != null
                    ? layers.optJSONObject(i).optString("name") : "Couche " + (i + 1);
            btn(c, 3 + (i % 2) * (w2 / 2f), 43.5f + (i / 2) * 6.4f, w2 / 2f - 1.4f, 5.8f,
                    (i == activeLayer ? "● " : "○ ") + name,
                    i == activeLayer ? 0xE67C3AED : 0xCC312E81,
                    () -> act("dim43_layer:" + li));
        }
        btn(c, 3, 56.8f, w2 / 2f - 1.4f, 6.4f, "✨ Récolter un écho", 0xE6B45309,
                () -> act("dim43_echo"));
        btn(c, 3 + w2 / 2f, 56.8f, w2 / 2f - 1.4f, 6.4f, "🌀 Portail temporel", 0xE60891B2,
                () -> act("dim43_portal"));
        }
        if (mmo) {
            btn(c, 3, 63.6f - 0f, w2 / 2f - 1.4f, 0.1f, "", 0x00000000, () -> {});
            btn(c, dw / 2f + 1, 56.8f, w2 / 2f - 4f, 6.4f, "👀 Adversaires & progression",
                    0xE61565C0, () -> act("route:adversaires"));
            return;
        }
        // --- Sauvage 5D : dimensions / biomes ---
        float x2 = 2;
        panel(c, x2, 15.5f, w2, 46, 0xB317082E);
        cover(c, load("anime43/wild5d.webp", 1200), x2 + 1, 16.5f, w2 - 2, 15);
        text(c, "🌌 MONDE SAUVAGE 5D", x2 + 2, 35, 3.8f, 0xFFFFE58A, Paint.Align.LEFT, true);
        text(c, fit("5 dimensions, radar d'esprits cachés.", w2 - 3, 2.8f),
                x2 + 2, 38.6f, 2.8f, Color.WHITE, Paint.Align.LEFT, false);
        text(c, fit("Capture-amitié et sceaux, aucun pet perdu.", w2 - 3, 2.8f),
                x2 + 2, 42, 2.8f, 0xFF67E8F9, Paint.Align.LEFT, false);
        JSONArray biomes = modes == null ? null : modes.optJSONArray("biomes");
        int activeBiome = modes == null ? 0 : modes.optInt("biome", 0);
        for (int i = 0; i < 5; i++) {
            final int bi = i;
            String name = biomes != null && biomes.optJSONObject(i) != null
                    ? biomes.optJSONObject(i).optString("name") : "Dimension " + (i + 1);
            float bw = (w2 - 4f) / 3f;
            btn(c, x2 + 1 + (i % 3) * (bw + 0.7f), 43.5f + (i / 3) * 6.4f, bw, 5.8f,
                    (i == activeBiome ? "● " : "○ ") + name,
                    i == activeBiome ? 0xE6065F46 : 0xCC312E81,
                    () -> act("dim43_biome:" + bi));
        }
        btn(c, x2 + 1, 56.8f, w2 / 2f - 1.4f, 6.4f, "📡 Radar 5D", 0xE6AD1457,
                () -> act("dim43_radar"));
        btn(c, x2 + 1 + w2 / 2f, 56.8f, w2 / 2f - 1.4f, 6.4f, "🎯 Capture sauvage", 0xE6EF6C00,
                () -> act("game:capture"));
    }

    private void drawCombat(Canvas c) {
        text(c, "Style arène-fête : tous les jeux sont ici, noms clairs, aucun doublon.",
                2, 18.4f, 3.1f, 0xFFFFE58A, Paint.Align.LEFT, true);
        JSONArray games = modes == null ? null : modes.optJSONArray("games");
        int n = games == null ? 0 : games.length();
        float gw = (dw - 7f) / 4f;
        for (int i = 0; i < n; i++) {
            JSONObject g = games.optJSONObject(i); if (g == null) continue;
            final String id = g.optString("id");
            float x = 2 + (i % 4) * (gw + 1f), y = 20 + (i / 4) * 13.6f;
            panel(c, x, y, gw, 12.6f, 0xCC17082E);
            text(c, fit(g.optString("name"), gw - 2, 3.4f), x + gw / 2, y + 4.4f,
                    3.4f, Color.WHITE, Paint.Align.CENTER, true);
            text(c, fit(g.optString("desc"), gw - 2, 2.45f), x + gw / 2, y + 7.6f,
                    2.45f, 0xFFD8B4FE, Paint.Align.CENTER, false);
            text(c, g.optInt("played") + " joué(s) • " + g.optInt("wins") + " gagné(s)",
                    x + gw / 2, y + 10.6f, 2.5f, 0xFF67E8F9, Paint.Align.CENTER, false);
            btns.add(new Btn(x, y, gw, 12.6f, () -> act("game:" + id)));
        }
        btn(c, 2, 61 - 4.4f, (dw - 6f) / 3f, 6.2f, "🎮 Tous les jeux jouables", 0xE67C3AED,
                () -> act("route:jeux"));
        btn(c, 3 + (dw - 6f) / 3f, 61 - 4.4f, (dw - 6f) / 3f, 6.2f, "🎨 Atelier Anime", 0xE6AD1457,
                () -> act("route:atelier"));
        btn(c, 4 + 2 * (dw - 6f) / 3f, 61 - 4.4f, (dw - 6f) / 3f, 6.2f, "🛡️ Guerre 36", 0xE60891B2,
                () -> act("route:guerre"));
    }

    private void drawElevage(Canvas c) {
        text(c, "Chaque style de jeu a son entrée, tout est rassemblé ici.",
                2, 18.4f, 3.1f, 0xFFFFE58A, Paint.Align.LEFT, true);
        String[][] entries = {
            {"🥚 Œufs & Index", "Nurserie : œufs, éclosions, index des 2 000 lignées.", "route:oeufs"},
            {"💞 Élevage & amitié", "Couples, bébés, capture-amitié et sceaux.", "route:elevage"},
            {"🍖 Nourrir & évoluer", "Nourrir → niveau → évolution immédiate au seuil.", "route:nourrir"},
            {"🎒 Inventaire", "Pets, objets, cartes et fragments au même endroit.", "route:inventaire"},
            {"👥 Équipes", "Équipe 3, escouade 6, deck raid = tes pets choisis.", "route:equipes"},
            {"🔁 Trade & titres", "Échanges simulés, titres attrayants à valeur d'échange.", "route:trade"},
        };
        float gw = (dw - 6f) / 3f;
        for (int i = 0; i < entries.length; i++) {
            final String route = entries[i][2];
            float x = 2 + (i % 3) * (gw + 1f), y = 20 + (i / 3) * 16f;
            panel(c, x, y, gw, 15, 0xCC17082E);
            text(c, fit(entries[i][0], gw - 2, 3.5f), x + gw / 2, y + 5.2f,
                    3.5f, Color.WHITE, Paint.Align.CENTER, true);
            text(c, fit(entries[i][1], gw - 2, 2.55f), x + gw / 2, y + 9.4f,
                    2.55f, 0xFFD8B4FE, Paint.Align.CENTER, false);
            btns.add(new Btn(x, y, gw, 15, () -> act(route)));
        }
        btn(c, 2, 53, (dw - 6f) / 2f, 7, "✨ Invocation (Summon Showcase)", 0xE6B45309,
                () -> act("route:summon"));
        btn(c, 4 + (dw - 6f) / 2f, 53, (dw - 6f) / 2f, 7, "🌿 Sanctuaire des Tribus", 0xE6065F46,
                () -> act("route:sanctuaire"));
    }

    private JSONObject pet() {
        if (dragons == null || dragons.length() == 0) return null;
        if (chosenPet44 > 0) for (int i = 0; i < dragons.length(); i++) {
            JSONObject d = dragons.optJSONObject(i);
            if (d != null && d.optInt("id") == chosenPet44) { petIdx = i; return d; }
        }
        petIdx = Math.floorMod(petIdx, dragons.length());
        return dragons.optJSONObject(petIdx);
    }
    private String opt(JSONArray a, int i, String fallback) {
        if (a == null || a.length() == 0) return fallback;
        return a.optString(Math.floorMod(i, a.length()), fallback);
    }

    private void drawStyle(Canvas c) {
        JSONObject d = pet();
        text(c, "Personnalisation Leaf originale : aura, accessoire, palette, traînée.",
                2, 18.4f, 3.1f, 0xFFFFE58A, Paint.Align.LEFT, true);
        panel(c, 2, 20, dw - 4, 13, 0xCC17082E);
        btn(c, 3, 22.5f, 16, 8, "🐉 Choisir pet", 0xE63949AB, () -> act("route:pickstyle"));
        btn(c, dw - 19, 22.5f, 16, 8, "↩️ Menu 2D", 0xE6312E81, () -> act("route:menu"));
        if (d == null) {
            text(c, "Aucun pet possédé pour l'instant.", dw / 2, 27.5f, 3.6f,
                    Color.WHITE, Paint.Align.CENTER, true);
            return;
        }
        text(c, fit(d.optString("name") + " • Niv." + d.optInt("level")
                        + " • forme " + (d.optInt("stage") + 1) + "/9", dw - 30, 4f),
                dw / 2, 26.4f, 4f, Color.WHITE, Paint.Align.CENTER, true);
        String current = "";
        JSONArray styles = modes == null ? null : modes.optJSONArray("styles");
        if (styles != null) for (int i = 0; i < styles.length(); i++) {
            JSONObject s = styles.optJSONObject(i);
            if (s != null && String.valueOf(d.optInt("id")).equals(s.optString("dragon_id")))
                current = s.optString("style");
        }
        text(c, fit(current.isEmpty() ? "Style actuel : naturel" : "Style actuel : " + current,
                        dw - 30, 3f),
                dw / 2, 30.6f, 3f, 0xFF67E8F9, Paint.Align.CENTER, false);
        JSONArray auras = modes == null ? null : modes.optJSONArray("auras");
        JSONArray accs = modes == null ? null : modes.optJSONArray("accessories");
        JSONArray pals = modes == null ? null : modes.optJSONArray("palettes");
        JSONArray trails = modes == null ? null : modes.optJSONArray("trails");
        String[][] rows = {
            {"✨ Aura", opt(auras, aura, "Soleil")},
            {"🧣 Accessoire", opt(accs, accessory, "Écharpe")},
            {"🎨 Palette", opt(pals, palette, "Pastel")},
            {"🌠 Traînée", opt(trails, trail, "Étoiles")},
        };
        float rw = (dw - 7f) / 4f;
        for (int i = 0; i < 4; i++) {
            final int ri = i;
            float x = 2 + i * (rw + 1f);
            panel(c, x, 35, rw, 15, 0xCC17082E);
            text(c, rows[i][0], x + rw / 2, 39.6f, 3.3f, Color.WHITE,
                    Paint.Align.CENTER, true);
            text(c, fit(rows[i][1], rw - 2, 3.2f), x + rw / 2, 43.8f, 3.2f,
                    0xFFFFE58A, Paint.Align.CENTER, true);
            btn(c, x + 1.5f, 45.2f, rw - 3, 4.2f, "🔁 Changer", 0xE67C3AED, () -> {
                if (ri == 0) aura++; else if (ri == 1) accessory++;
                else if (ri == 2) palette++; else trail++;
            });
        }
        final int did = d.optInt("id");
        final String style = "Aura " + rows[0][1] + " • " + rows[1][1]
                + " • Palette " + rows[2][1] + " • Traînée " + rows[3][1];
        btn(c, dw / 2 - 24, 52, 48, 8, "✅ Appliquer ce style à " + d.optString("name"),
                0xE6065F46, () -> act("style:" + did + ":" + style));
    }
}
