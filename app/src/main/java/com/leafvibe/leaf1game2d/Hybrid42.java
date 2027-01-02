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
 * Hybrid42 — Sanctuaire des Tribus 42.0.
 * GDD hybride original : capture-amitié + invocation, tribus/synergies,
 * combat escouade 6 + énergie partagée + main de 3 cartes en vue fixe,
 * sanctuaire où les pets travaillent, expédition radar.
 * Assets IA originaux anime42, aucun asset copié, aucun achat réel.
 */
public final class Hybrid42 {
    public interface Callback { void onCommand(String op, JSONObject extra); }

    private Callback cb;
    private JSONObject modes;
    private Context ctx;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private float u = 10f, dw = 100f;
    private int tab = 0;
    private int hero = 0;
    private long timingStart = System.currentTimeMillis();
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>() {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 28;
        }
    };
    private static final String[] TABS = {"💞 Amitié", "🐉 Tribus", "🃏 Combat",
            "🏰 Sanctuaire", "📡 Radar"};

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
    public void open() { tab = 0; timingStart = System.currentTimeMillis(); }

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
    private Bitmap heroArt(int i) { return load("anime42/hero" + Math.floorMod(i, 6) + ".webp", 640); }
    private Bitmap chibi(int i) { return load("anime42/chibi" + Math.floorMod(i, 6) + ".webp", 512); }
    private Bitmap cardArt(int i) { return load("anime42/card" + Math.floorMod(i, 10) + ".webp", 384); }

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
    private void cover(Canvas c, Bitmap b, float x, float y, float w, float h) {
        if (b == null) return;
        float sc = Math.max(w / b.getWidth(), h / b.getHeight());
        float bw = b.getWidth() * sc, bh = b.getHeight() * sc;
        c.save(); c.clipRect(X(x), Y(y), X(x + w), Y(y + h));
        c.drawBitmap(b, null, new RectF(X(x + w / 2 - bw / 2), Y(y + h / 2 - bh / 2),
                X(x + w / 2 + bw / 2), Y(y + h / 2 + bh / 2)), p);
        c.restore();
    }
    private void bar(Canvas c, float x, float y, float w, float h, float frac, int color) {
        panel(c, x, y, w, h, 0xCC0A0618);
        p.setColor(color);
        float fw = Math.max(0f, Math.min(1f, frac)) * (w - 0.6f);
        if (fw > 0) c.drawRoundRect(new RectF(X(x + 0.3f), Y(y + 0.3f),
                X(x + 0.3f + fw), Y(y + h - 0.3f)), 0.5f * u, 0.5f * u, p);
    }
    private void cmd(String op, JSONObject extra) { if (cb != null) cb.onCommand(op, extra); }
    private JSONObject extra(String k, Object v) {
        JSONObject j = new JSONObject();
        try { j.put(k, v); } catch (Exception ignored) {}
        return j;
    }
    private JSONObject extra2(String k1, Object v1, String k2, Object v2) {
        JSONObject j = extra(k1, v1);
        try { j.put(k2, v2); } catch (Exception ignored) {}
        return j;
    }

    public void draw(Canvas c, float widthPx, float heightPx, long now) {
        btns.clear();
        u = heightPx / 64f; dw = widthPx / u;
        if (dw < 100f) { u = widthPx / 100f; dw = 100f; }
        cover(c, load("anime42/sanctuary.webp", 1600), 0, 0, dw, 64f);
        p.setColor(0x4D05030D); c.drawRect(0, 0, widthPx, heightPx, p);
        text(c, "🏰 SANCTUAIRE DES TRIBUS 42", 2, 5.4f, 4.2f,
                Color.WHITE, Paint.Align.LEFT, true);
        text(c, fit("Grimoire-Radar Leaf • 5 piliers • aucun achat réel • coop simulée hors ligne",
                        dw - 4, 2.7f),
                2, 9.2f, 2.7f, 0xFFFFE58A, Paint.Align.LEFT, true);
        float tabW = (dw - 3f) / 5f;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            btn(c, 1.5f + i * tabW, 10.4f, tabW - 0.8f, 5.4f, TABS[i],
                    tab == i ? 0xE6AD1457 : 0xCC1B1035, () -> tab = t);
        }
        if (modes == null) {
            text(c, "Le sanctuaire se prépare…", dw / 2, 36, 4f, Color.WHITE,
                    Paint.Align.CENTER, true);
            return;
        }
        switch (tab) {
            case 0: drawFriend(c, now); break;
            case 1: drawTribes(c); break;
            case 2: drawCombat(c, now); break;
            case 3: drawSanctuary(c); break;
            default: drawRadar(c); break;
        }
        JSONArray journal = modes.optJSONArray("journal");
        if (journal != null && journal.length() > 0) {
            panel(c, 1.5f, 60.6f, dw - 3f, 3f, 0xCC0A0618);
            text(c, fit("📖 " + journal.optString(journal.length() - 1), dw - 6f, 2.2f),
                    dw / 2, 62.7f, 2.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        }
    }

    private void drawFriend(Canvas c, long now) {
        JSONObject radar = modes.optJSONObject("radar");
        String name = radar == null ? "" : radar.optString("name");
        panel(c, 1.5f, 17f, dw * 0.58f, 42.6f, 0xD9120A2E);
        sprite(c, chibi(hero), dw * 0.16f, 34f, 30f);
        float tx = dw * 0.31f, tw = dw * 0.27f;
        text(c, "Capture-amitié", tx, 21.5f, 3.6f, Color.WHITE, Paint.Align.LEFT, true);
        if (name.isEmpty()) {
            text(c, fit("Aucun esprit au radar : scanne d'abord.", tw, 2.6f),
                    tx, 26f, 2.6f, 0xFFE7E5FF, Paint.Align.LEFT, false);
        } else {
            text(c, fit(name + " Niv." + radar.optInt("level"), tw, 3f),
                    tx, 25.5f, 3f, 0xFF67E8F9, Paint.Align.LEFT, true);
            text(c, fit(radar.optString("element") + " • tribu " + radar.optString("tribe")
                            + " • chance " + radar.optInt("chance_pct") + "%", tw, 2.5f),
                    tx, 29.5f, 2.5f, 0xFFE7E5FF, Paint.Align.LEFT, false);
            bar(c, tx, 31.5f, tw, 3.2f, radar.optInt("friend") / 100f, 0xFFEC407A);
            text(c, "Amitié " + radar.optInt("friend") + "/100", tx, 37.5f, 2.5f,
                    0xFFFFE58A, Paint.Align.LEFT, true);
        }
        float bw = (tw - 1.2f) / 2f;
        btn(c, tx, 40f, bw, 6f, "📡 Scanner", 0xE63949AB,
                () -> cmd("hybrid42_radar", extra("action", "scan")));
        btn(c, tx + bw + 1.2f, 40f, bw, 6f, "🍖 Offrir 20", 0xE6EF6C00,
                () -> cmd("hybrid42_friend", extra("action", "offer")));
        btn(c, tx, 47.2f, bw, 6f, "🎵 Mini-jeu", 0xE60891B2, () -> {
            float ph = ((System.currentTimeMillis() - timingStart) % 2400) / 2400f;
            float mk = ph < 0.5f ? ph * 2f : 2f - ph * 2f;
            int q = Math.max(0, Math.min(100, (int) Math.round(100 - Math.abs(mk - 0.5f) * 200)));
            cmd("hybrid42_friend", extra2("action", "minigame", "quality", q));
            timingStart = System.currentTimeMillis();
        });
        btn(c, tx + bw + 1.2f, 47.2f, bw, 6f, "✨ Capturer", 0xE6AD1457,
                () -> cmd("hybrid42_friend", extra("action", "capture")));
        text(c, fit("Touche Mini-jeu quand le pet est au centre !", tw, 2.3f),
                tx, 56.5f, 2.3f, 0xFFA7F3D0, Paint.Align.LEFT, true);

        float px = dw * 0.615f, pw = dw - px - 1.5f;
        panel(c, px, 17f, pw, 42.6f, 0xD9120A2E);
        cover(c, heroArt(hero), px + 1f, 18f, pw - 2f, 24f);
        JSONArray heroes = modes.optJSONArray("heroes");
        JSONObject h = heroes == null ? null : heroes.optJSONObject(hero);
        if (h != null) {
            text(c, fit(h.optString("name") + " • " + h.optString("role"), pw - 3, 3f),
                    px + 1.5f, 45.5f, 3f, Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(h.optString("stages"), pw - 3, 2.3f),
                    px + 1.5f, 49f, 2.3f, 0xFFE7E5FF, Paint.Align.LEFT, false);
        }
        text(c, fit(modes.optString("rates"), pw - 3, 2.1f),
                px + 1.5f, 52.5f, 2.1f, 0xFFFFE58A, Paint.Align.LEFT, true);
        float bw2 = (pw - 3.6f) / 3f;
        btn(c, px + 1.2f, 54f, bw2, 5f, "◀ Héros", 0xCC475569,
                () -> hero = Math.floorMod(hero - 1, 6));
        btn(c, px + 1.2f + bw2 + 0.6f, 54f, bw2, 5f, "🌀 x1 • 12💎", 0xE68E24AA,
                () -> cmd("hybrid42_summon", extra("count", 1)));
        btn(c, px + 1.2f + 2 * (bw2 + 0.6f), 54f, bw2, 5f, "🌀 x10 • 100💎", 0xE6AD1457,
                () -> cmd("hybrid42_summon", extra("count", 10)));
        text(c, "Pitié " + modes.optInt("pity") + "/" + modes.optInt("pity_max", 10),
                px + pw - 1.5f, 21f, 2.5f, 0xFFFFE58A, Paint.Align.RIGHT, true);
    }

    private void drawTribes(Canvas c) {
        JSONObject syn = modes.optJSONObject("synergy");
        JSONArray members = syn == null ? null : syn.optJSONArray("members");
        text(c, fit("Escouade de 6 pets possédés • synergies +" + (syn == null ? 0 : syn.optInt("bonus_pct"))
                        + "% • puissance " + (syn == null ? 0 : syn.optInt("effective_power")),
                        dw - 4, 3f),
                2, 19.5f, 3f, Color.WHITE, Paint.Align.LEFT, true);
        float cw = (dw - 3f - 5 * 1.2f) / 6f;
        for (int i = 0; i < 6; i++) {
            float x = 1.5f + i * (cw + 1.2f);
            panel(c, x, 21f, cw, 27f, 0xD9120A2E);
            JSONObject m = members == null ? null : members.optJSONObject(i);
            if (m == null) {
                text(c, "— vide —", x + cw / 2, 35f, 2.6f, 0xFFB0BEC5,
                        Paint.Align.CENTER, true);
            } else {
                sprite(c, chibi(m.optInt("visual_index", i)), x + cw / 2, 31f, 17f);
                text(c, fit(m.optString("name"), cw - 1.5f, 2.6f), x + cw / 2, 41.5f,
                        2.6f, Color.WHITE, Paint.Align.CENTER, true);
                text(c, fit(m.optString("tribe") + " • " + m.optString("element"), cw - 1.5f, 2.2f),
                        x + cw / 2, 45f, 2.2f, 0xFF67E8F9, Paint.Align.CENTER, true);
            }
        }
        StringBuilder sb = new StringBuilder();
        JSONArray links = syn == null ? null : syn.optJSONArray("links");
        if (links != null) for (int i = 0; i < links.length(); i++) {
            JSONObject l = links.optJSONObject(i);
            if (l != null) sb.append(l.optString("label")).append("   ");
        }
        JSONArray reactions = syn == null ? null : syn.optJSONArray("reactions");
        if (reactions != null) for (int i = 0; i < reactions.length(); i++) {
            JSONObject r = reactions.optJSONObject(i);
            if (r != null) sb.append("⚗️ ").append(r.optString("name")).append(" +8%   ");
        }
        if (sb.length() == 0) sb.append("Mets 2 pets de la même tribu côte à côte pour un Lien de Tribu.");
        panel(c, 1.5f, 49.5f, dw - 3f, 4.5f, 0xCC0A0618);
        text(c, fit(sb.toString(), dw - 6f, 2.5f), dw / 2, 52.6f, 2.5f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        btn(c, dw * 0.3f, 55f, dw * 0.4f, 5f, "🐉 Escouade auto (tes pets)", 0xE6AD1457,
                () -> cmd("hybrid42_squad_auto", new JSONObject()));
    }

    private void drawCombat(Canvas c, long now) {
        JSONObject battle = modes.optJSONObject("battle");
        boolean active = battle != null && battle.optBoolean("active");
        JSONObject syn = modes.optJSONObject("synergy");
        JSONArray members = syn == null ? null : syn.optJSONArray("members");
        // Vue fixe : escouade + ennemi + énergie + cartes visibles ensemble.
        for (int i = 0; i < 6; i++) {
            float x = 3f + (i % 3) * 13f, y = i < 3 ? 24f : 38f;
            JSONObject m = members == null ? null : members.optJSONObject(i);
            float bob = (float) Math.sin(now / 420.0 + i) * 0.7f;
            sprite(c, chibi(m == null ? i : m.optInt("visual_index", i)), x + 6f, y + bob, 15f);
            if (m != null) text(c, fit(m.optString("name"), 12.5f, 2f), x + 6f, y + 8.6f,
                    2f, Color.WHITE, Paint.Align.CENTER, true);
        }
        sprite(c, heroArt(hero), dw - 17f, 32f, 34f);
        text(c, "Bastion corrompu", dw - 17f, 19.5f, 3f, 0xFFFF8A80,
                Paint.Align.CENTER, true);
        if (active) {
            int hp = battle.optInt("enemy_hp"), max = Math.max(1, battle.optInt("enemy_max"));
            bar(c, dw - 34f, 44f, 32f, 3.4f, hp / (float) max, 0xFFEF5350);
            text(c, hp + "/" + max + " PV • tour " + battle.optInt("turn"),
                    dw - 18f, 50.5f, 2.5f, Color.WHITE, Paint.Align.CENTER, true);
            bar(c, 2f, 47.5f, 38f, 3.4f, battle.optInt("energy") / 100f, 0xFFAB47BC);
            text(c, "Énergie " + battle.optInt("energy") + "/100 • bouclier "
                            + battle.optInt("shield") + " • ultime ennemi "
                            + battle.optInt("enemy_ult") + "/100",
                    2f, 53.5f, 2.4f, 0xFFFFE58A, Paint.Align.LEFT, true);
            btn(c, 42f, 47f, 16f, 5.5f, "⚔️ Attaque", 0xE63949AB,
                    () -> cmd("hybrid42_battle", extra("action", "attack")));
            btn(c, 59f, 47f, 16f, 5.5f, "🌟 Ultime 50", 0xE6AD1457,
                    () -> cmd("hybrid42_battle", extra("action", "ult")));
            btn(c, dw - 14f, 47f, 12.5f, 5.5f, "🏳️ Fuir", 0xCC475569,
                    () -> cmd("hybrid42_battle", extra("action", "flee")));
            JSONArray hand = battle.optJSONArray("hand");
            JSONArray cards = modes.optJSONArray("cards");
            float cw = (dw - 3f - 2 * 1.2f) / 3f;
            for (int i = 0; i < 3; i++) {
                int ci = hand == null ? i : hand.optInt(i, i);
                JSONObject card = cards == null ? null : cards.optJSONObject(ci);
                float x = 1.5f + i * (cw + 1.2f);
                panel(c, x, 54f, cw, 6.2f, ci >= 5 ? 0xE64A148C : 0xE61B5E20);
                sprite(c, cardArt(ci), x + 4f, 57.1f, 5.6f);
                text(c, fit((card == null ? "Carte" : card.optString("name"))
                                + " • " + (card == null ? 0 : card.optInt("energy")) + "⚡",
                                cw - 9f, 2.5f),
                        x + 7.5f, 58f, 2.5f, Color.WHITE, Paint.Align.LEFT, true);
                final int idx = i;
                hot(x, 54f, cw, 6.2f,
                        () -> cmd("hybrid42_battle", extra2("action", "card", "index", idx)));
            }
        } else {
            text(c, fit("Escouade automatique, ultimes manuels, 3 cartes Magie/Piège.",
                            dw - 4, 2.8f),
                    2f, 50f, 2.8f, 0xFFE7E5FF, Paint.Align.LEFT, false);
            btn(c, dw * 0.32f, 52f, dw * 0.36f, 6f, "⚔️ Lancer le combat hybride",
                    0xE6AD1457, () -> cmd("hybrid42_battle_start", new JSONObject()));
        }
    }

    private void drawSanctuary(Canvas c) {
        text(c, fit("Tes pets travaillent : bonus sanctuaire +"
                        + modes.optInt("sanctuary_bonus_pct") + "% • défense renforcée",
                        dw - 4, 3f),
                2, 19.5f, 3f, Color.WHITE, Paint.Align.LEFT, true);
        JSONArray assign = modes.optJSONArray("assign");
        float cw = (dw - 3f - 2 * 1.2f) / 3f;
        for (int i = 0; i < 6; i++) {
            JSONObject a = assign == null ? null : assign.optJSONObject(i);
            float x = 1.5f + (i % 3) * (cw + 1.2f), y = 21.5f + (i / 3) * 19f;
            panel(c, x, y, cw, 17.5f, 0xD9120A2E);
            sprite(c, chibi(i), x + cw * 0.22f, y + 8f, 14f);
            float tx = x + cw * 0.42f, tw = cw * 0.56f;
            text(c, fit(a == null ? "Bâtiment" : a.optString("name"), tw, 2.8f),
                    tx, y + 4.5f, 2.8f, Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(a == null ? "" : a.optString("dragon_name"), tw, 2.5f),
                    tx, y + 8.5f, 2.5f, 0xFF67E8F9, Paint.Align.LEFT, true);
            final String id = a == null ? "forge" : a.optString("id");
            btn(c, tx, y + 11f, tw - 1f, 5f, "🐉 Assigner un pet", 0xE63949AB,
                    () -> cmd("hybrid42_assign", extra("building", id)));
        }
        text(c, fit("Seuls les bâtiments que tu places apparaissent dans ton royaume.",
                        dw - 4, 2.5f),
                2, 59.5f, 2.5f, 0xFFA7F3D0, Paint.Align.LEFT, true);
    }

    private void drawRadar(Canvas c) {
        JSONObject radar = modes.optJSONObject("radar");
        panel(c, 1.5f, 17f, dw * 0.58f, 42.6f, 0xD9120A2E);
        sprite(c, chibi(3), dw * 0.16f, 34f, 30f);
        float tx = dw * 0.31f, tw = dw * 0.27f;
        text(c, "Expédition radar", tx, 21.5f, 3.6f, Color.WHITE, Paint.Align.LEFT, true);
        String name = radar == null ? "" : radar.optString("name");
        text(c, fit(name.isEmpty() ? "Esprits invisibles, sceaux anciens, boss géants."
                        : name + " caché • amitié " + radar.optInt("friend") + "/100"
                        + " • chance " + radar.optInt("chance_pct") + "%", tw, 2.6f),
                tx, 26.5f, 2.6f, 0xFFE7E5FF, Paint.Align.LEFT, false);
        btn(c, tx, 32f, tw, 6f, "📡 Scanner la zone", 0xE63949AB,
                () -> cmd("hybrid42_radar", extra("action", "scan")));
        btn(c, tx, 39.2f, tw, 6f, "🔏 Résoudre le sceau", 0xE60891B2,
                () -> cmd("hybrid42_radar", extra("action", "seal")));
        btn(c, tx, 46.4f, tw, 6f, "👹 Boss coop simulé", 0xE6AD1457,
                () -> cmd("hybrid42_radar", extra("action", "boss")));
        float px = dw * 0.615f, pw = dw - px - 1.5f;
        panel(c, px, 17f, pw, 42.6f, 0xD9120A2E);
        cover(c, heroArt(hero), px + 1f, 18f, pw - 2f, 30f);
        JSONArray heroes = modes.optJSONArray("heroes");
        JSONObject h = heroes == null ? null : heroes.optJSONObject(hero);
        if (h != null) {
            text(c, fit(h.optString("name") + " — " + h.optString("ult"), pw - 3, 2.8f),
                    px + 1.5f, 51.5f, 2.8f, Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(h.optString("building"), pw - 3, 2.4f),
                    px + 1.5f, 55f, 2.4f, 0xFFA7F3D0, Paint.Align.LEFT, false);
        }
        btn(c, px + 1.2f, 56.5f, pw - 2.4f, 2.8f, "▶ Héros suivant", 0xCC475569,
                () -> hero = Math.floorMod(hero + 1, 6));
    }

    public boolean touch(float xPx, float yPx, float widthPx, float heightPx, long now) {
        u = heightPx / 64f; dw = widthPx / u;
        if (dw < 100f) { u = widthPx / 100f; dw = 100f; }
        float x = xPx / u, y = yPx / u;
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) { b.act.run(); return true; }
        }
        return true;
    }
}
