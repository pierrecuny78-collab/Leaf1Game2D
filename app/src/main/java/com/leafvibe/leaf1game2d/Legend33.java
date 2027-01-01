package com.leafvibe.leaf1game2d;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Legend33 — La Légende Vivante, cadeau 2027.
 * Arbre géant interactif : 12 mois, branches nourries par les vraies actions,
 * constellation mémoire, gardien Sylvaris, quêtes personnalisées, faille
 * hebdomadaire combinant les modes, choix permanents, journal, titres et
 * boss final annuel au timing. Sprites détourés existants, aucun asset
 * nouveau, aucun effet permanent autour des pets.
 * Coordonnées de design : 100 x 64 unités paysage.
 */
public final class Legend33 {
    public interface Callback {
        void onCommand(String op, JSONObject extra);
        void onAction(String action);
    }

    public Bitmap[] petSprites, buildingSprites, cardSprites, iconSprites;
    public Bitmap bgAnime; // 34 fond arbre peint IA anime
    private Callback cb;
    private JSONObject legend;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float u = 10f, ux = 10f, ox = 0f, oy = 0f, vw = 0f, vh = 0f; // 36 pleine largeur/hauteur
    private int tab = 0; // 0 Arbre 1 Gardien 2 Quêtes 3 Faille 4 Boss 5 Journal
    private int selectedMonth = 0;
    private int confirmChoice = -1, confirmOption = -1;
    private long bossStart = System.currentTimeMillis();

    private static final String[] TABS = {"🌳 Arbre", "🌿 Gardien", "📜 Quêtes",
            "🌌 Faille", "👹 Boss 2027", "📖 Journal"};
    private static final int[] SEASON_COLORS = {0xFF7DD3FC, 0xFF7DD3FC, 0xFF4ADE80,
            0xFF4ADE80, 0xFFF9A8D4, 0xFFFDE68A, 0xFF38BDF8, 0xFFF59E0B,
            0xFFFB923C, 0xFFA78BFA, 0xFFD97706, 0xFF93C5FD};

    private static final class Btn {
        RectF r; Runnable act;
        Btn(float x, float y, float w, float h, Runnable a) {
            r = new RectF(x, y, x + w, y + h); act = a;
        }
    }
    private final java.util.List<Btn> btns = new java.util.ArrayList<>();

    public void setCallback(Callback c) { cb = c; }
    public void setState(JSONObject l) {
        legend = l;
        if (l != null && selectedMonth == 0) selectedMonth = Math.max(1, l.optInt("month", 1));
    }
    public void open() { tab = 0; confirmChoice = -1; bossStart = System.currentTimeMillis(); }

    private float X(float x) { return ox + x * ux; }
    private float Y(float y) { return oy + y * u; }
    private void rr(Canvas c, float x, float y, float w, float h, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.1f * u, 1.1f * u, p);
    }
    private void circle(Canvas c, float x, float y, float r, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawCircle(X(x), Y(y), r * u, p);
    }
    private void line(Canvas c, float x1, float y1, float x2, float y2, int color, float wdt) {
        p.setStyle(Paint.Style.STROKE); p.setColor(color); p.setStrokeWidth(wdt * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(X(x1), Y(y1), X(x2), Y(y2), p);
    }
    private void text(Canvas c, String s, float x, float y, float size, int color,
                      Paint.Align align, boolean bold) {
        p.setStyle(Paint.Style.FILL); p.setColor(color); p.setTextSize(size * u);
        p.setTextAlign(align);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        p.setShadowLayer(size * u * 0.1f, 0f, size * u * 0.05f, 0x66000000);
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
        rr(c, x, y, w, h, color);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFF0B0618); p.setStrokeWidth(0.2f * u);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.1f * u, 1.1f * u, p);
        float size = Math.min(3f, h * 0.42f);
        text(c, fit(label, w - 1.2f, size), x + w / 2, y + h / 2 + size * 0.36f,
                size, Color.WHITE, Paint.Align.CENTER, true);
    }
    private void hot(float x, float y, float w, float h, Runnable act) {
        btns.add(new Btn(x, y, w, h, act));
    }
    private Bitmap sprite(Bitmap[] arr, int idx) {
        return arr == null || arr.length == 0 ? null : arr[Math.floorMod(idx, arr.length)];
    }
    private void drawSprite(Canvas c, Bitmap b, float cx, float cy, float size, boolean flip) {
        if (b == null) {
            text(c, "🐉", cx, cy + size * 0.3f, size * 0.7f, 0xFFFFD54F,
                    Paint.Align.CENTER, true);
            return;
        }
        float sc = Math.min(size / Math.max(1, b.getWidth()), size / Math.max(1, b.getHeight()));
        float dw = b.getWidth() * sc, dh = b.getHeight() * sc;
        c.save();
        if (flip) { c.translate(X(cx), 0); c.scale(-1, 1); c.translate(-X(cx), 0); }
        c.drawBitmap(b, null, new RectF(X(cx) - dw / 2 * u, Y(cy) - dh / 2 * u,
                X(cx) + dw / 2 * u, Y(cy) + dh / 2 * u), p);
        c.restore();
    }
    private JSONObject extra(Object... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put(String.valueOf(kv[i]), kv[i + 1]);
        } catch (Exception ignored) {}
        return o;
    }
    private void command(String op, JSONObject e) { if (cb != null) cb.onCommand(op, e); }
    private void action(String a) { if (cb != null) cb.onAction(a); }

    public void draw(Canvas c, float widthPx, float heightPx, long now) {
        btns.clear();
        u = heightPx / 64f; ux = widthPx / 100f; vw = widthPx; vh = heightPx; ox = 0f; oy = 0f; // 36
        // Ciel de saison sobre, sans effet permanent.
        int month = legend == null ? 1 : Math.max(1, Math.min(12, legend.optInt("month", 1)));
        if (bgAnime != null) { float sc = Math.max(vw / bgAnime.getWidth(), vh / bgAnime.getHeight());
            float dw = bgAnime.getWidth() * sc, dh = bgAnime.getHeight() * sc;
            c.drawBitmap(bgAnime, null, new RectF((vw - dw) / 2f, (vh - dh) / 2f, (vw + dw) / 2f, (vh + dh) / 2f), p); }
        rr(c, 0, 0, 100, 64, 0x8C0A0618);
        if (iconSprites != null) drawSprite(c, sprite(iconSprites, 15), 88, 7, 11, false);
        else circle(c, 88, 7, 5.5f, SEASON_COLORS[month - 1]);
        text(c, "🌳 LA LÉGENDE VIVANTE — cadeau 2027", 2, 6, 4.4f, Color.WHITE,
                Paint.Align.LEFT, true);
        if (legend == null) {
            text(c, "L'arbre se réveille…", 50, 34, 4f, Color.WHITE, Paint.Align.CENTER, true);
            return;
        }
        text(c, fit(legend.optString("month_name") + " • " + legend.optString("season")
                        + " • 🌿 " + legend.optInt("sap") + " sève • niveau " + legend.optInt("level")
                        + " • série " + legend.optInt("streak") + " j", 62, 2.8f),
                2, 10.2f, 2.8f, 0xFFFFE58A, Paint.Align.LEFT, true);
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            btn(c, 64 + (i % 3) * 11.8f, 1.2f + (i / 3) * 5.2f, 11.2f, 5f, TABS[i],
                    tab == i ? 0xFFAD1457 : 0xCC241B4D,
                    () -> { tab = t; confirmChoice = -1; bossStart = System.currentTimeMillis(); });
        }
        switch (tab) {
            case 1: drawGuardian(c, now); break;
            case 2: drawQuests(c); break;
            case 3: drawRift(c); break;
            case 4: drawBoss(c, now); break;
            case 5: drawJournal(c); break;
            default: drawTree(c, now); break;
        }
    }

    private void drawTree(Canvas c, long now) {
        JSONArray months = legend.optJSONArray("months");
        JSONArray branches = legend.optJSONArray("branches");
        JSONObject guardian = legend.optJSONObject("guardian");
        // Tronc et branches structurelles de l'arbre géant.
        // 34.0 arbre-maison IA anime détouré au centre, branches par-dessus.
        drawSprite(c, sprite(buildingSprites, 15), 50, 38, 42, false);
        Path trunk = new Path();
        trunk.moveTo(X(46), Y(62)); trunk.lineTo(X(48.4f), Y(34));
        trunk.lineTo(X(51.6f), Y(34)); trunk.lineTo(X(54), Y(62)); trunk.close();
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF5D4037); c.drawPath(trunk, p);
        float[][] ends = {{18, 20}, {30, 14}, {42, 12}, {58, 12}, {70, 14}, {82, 20},
                {24, 30}, {76, 30}};
        for (int i = 0; i < ends.length; i++) {
            JSONObject b = branches == null ? null : branches.optJSONObject(i);
            int actions = b == null ? 0 : b.optInt("actions");
            int color = actions > 0 ? 0xFF2E7D32 : 0xFF4E342E;
            line(c, 50, 36, ends[i][0], ends[i][1], color, 0.7f + Math.min(1.4f, actions / 40f));
            if (b != null) drawSprite(c, sprite(petSprites, b.optInt("sprite", i * 3)), ends[i][0], ends[i][1], 11, false);
            else circle(c, ends[i][0], ends[i][1], 4.6f, 0x994E342E);
            if (b != null) {
                text(c, String.valueOf(actions), ends[i][0], ends[i][1] + 3.4f, 2.4f,
                        0xFFFFE58A, Paint.Align.CENTER, true);
                final String branchId = b.optString("id");
                hot(ends[i][0] - 5, ends[i][1] - 5, 10, 10, () -> action(branchId));
            }
        }
        // Canopée : 12 fruits des mois, touchables.
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * (0.08 + 0.84 * i / 11.0);
            float fx = 50f + (float) Math.cos(a) * 38f;
            float fy = 27f - (float) Math.sin(a) * 15f;
            JSONObject m = months == null ? null : months.optJSONObject(i);
            boolean claimed = m != null && m.optBoolean("claimed");
            boolean ready = m != null && m.optBoolean("ready");
            boolean unlocked = m != null && m.optBoolean("unlocked");
            int color = claimed ? 0xFFFFD54F : ready ? 0xFFEF4444
                    : unlocked ? SEASON_COLORS[i] : 0xFF475569;
            if (iconSprites != null) drawSprite(c, sprite(iconSprites, claimed ? 15 : ready ? 0 : 7),
                    fx, fy, selectedMonth == i + 1 ? 8.5f : 7f, false);
            else circle(c, fx, fy, selectedMonth == i + 1 ? 3.4f : 2.8f, color);
            text(c, claimed ? "★" : ready ? "🍎" : String.valueOf(i + 1), fx, fy + 4.6f,
                    2.5f, Color.WHITE, Paint.Align.CENTER, true);
            final int mm = i + 1;
            hot(fx - 3.6f, fy - 3.6f, 7.2f, 7.2f, () -> selectedMonth = mm);
        }
        // Gardien aux racines, sprite détouré sans effet autour.
        if (guardian != null)
            drawSprite(c, sprite(petSprites, guardian.optInt("sprite")), 38, 52, 17, false);
        drawSprite(c, sprite(buildingSprites, 9), 63, 54, 15, false);
        // Détail du mois choisi + cueillette réelle.
        JSONObject m = months == null ? null : months.optJSONObject(selectedMonth - 1);
        rr(c, 2, 45, 30, 17, 0xE60A0618);
        if (m != null) {
            text(c, fit(m.optString("name") + " • " + m.optString("season"), 28, 3.1f),
                    3.5f, 49.5f, 3.1f, Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(m.optString("fruit"), 28, 3f), 3.5f, 53.2f, 3f,
                    0xFFFFE58A, Paint.Align.LEFT, true);
            text(c, fit(m.optString("desc"), 28, 2.45f), 3.5f, 56.4f, 2.45f,
                    0xFFD8B4FE, Paint.Align.LEFT, false);
            text(c, "Sève du mois : " + m.optInt("sap") + "/" + m.optInt("goal"),
                    3.5f, 59.6f, 2.6f, Color.WHITE, Paint.Align.LEFT, true);
            final int mm = selectedMonth;
            btn(c, 20, 56.8f, 10.5f, 5f, m.optBoolean("claimed") ? "★ Cueilli" : "🍎 Cueillir",
                    m.optBoolean("ready") ? 0xFFB91C1C : 0xFF37474F,
                    () -> command("legend_claim_fruit", extra("month", mm)));
        }
        // Branches : niveau et actions, toucher lance le vrai mode.
        rr(c, 68, 38, 30, 24, 0xE60A0618);
        text(c, "Branches nourries par tes actions", 83, 41.6f, 2.7f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        if (branches != null) for (int i = 0; i < Math.min(8, branches.length()); i++) {
            JSONObject b = branches.optJSONObject(i);
            if (b == null) continue;
            float y = 43 + i * 2.35f;
            text(c, fit(b.optString("icon") + " " + b.optString("name"), 19, 2.35f),
                    69.5f, y + 1.7f, 2.35f, Color.WHITE, Paint.Align.LEFT, false);
            text(c, "niv." + b.optInt("level") + " • " + b.optInt("actions"), 96.5f, y + 1.7f,
                    2.35f, 0xFF67E8F9, Paint.Align.RIGHT, true);
            final String branchId = b.optString("id");
            hot(68, y, 30, 2.3f, () -> action(branchId));
        }
        text(c, "Touche une branche pour jouer le vrai mode qui la nourrit",
                50, 63.2f, 2.45f, 0xFFD8B4FE, Paint.Align.CENTER, false);
    }

    private void drawGuardian(Canvas c, long now) {
        JSONObject g = legend.optJSONObject("guardian");
        JSONArray branches = legend.optJSONArray("branches");
        JSONArray choices = legend.optJSONArray("choices");
        rr(c, 2, 12, 38, 50, 0xE60A0618);
        if (g != null) {
            float bob = (float) Math.sin(now / 700.0) * 0.7f;
            drawSprite(c, sprite(petSprites, g.optInt("sprite")), 21, 30 + bob, 30, false);
            text(c, fit(g.optString("name"), 36, 3.4f), 21, 47, 3.4f, Color.WHITE,
                    Paint.Align.CENTER, true);
            text(c, fit(g.optString("stage_name") + " • style " + g.optString("style_name"), 36, 2.8f),
                    21, 50.6f, 2.8f, 0xFFFFE58A, Paint.Align.CENTER, true);
            text(c, "Lien " + g.optInt("bond") + " • évolution " + g.optInt("progress_value")
                            + "/" + g.optInt("bond_next"),
                    21, 54, 2.7f, 0xFF67E8F9, Paint.Align.CENTER, true);
            btn(c, 3, 56, 11.5f, 5, "🍖 Nourrir", 0xFF2E7D32,
                    () -> command("legend_guardian_care", extra("action", "feed")));
            btn(c, 15.2f, 56, 11.5f, 5, "🎾 Jouer", 0xFF1565C0,
                    () -> command("legend_guardian_care", extra("action", "play")));
            btn(c, 27.4f, 56, 11.5f, 5, "⚔️ Entraîner", 0xFFB91C1C,
                    () -> command("legend_guardian_care", extra("action", "train")));
        }
        // Style du joueur : barres des 8 branches.
        rr(c, 42, 12, 26, 50, 0xE60A0618);
        text(c, "Ton style de joueur", 55, 16, 3.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        int max = 1;
        if (branches != null) for (int i = 0; i < branches.length(); i++) {
            JSONObject b = branches.optJSONObject(i);
            if (b != null) max = Math.max(max, b.optInt("actions"));
        }
        if (branches != null) for (int i = 0; i < Math.min(8, branches.length()); i++) {
            JSONObject b = branches.optJSONObject(i);
            if (b == null) continue;
            float y = 19 + i * 5.2f;
            text(c, fit(b.optString("icon") + " " + b.optString("name"), 24, 2.5f),
                    43.5f, y + 2, 2.5f, Color.WHITE, Paint.Align.LEFT, false);
            rr(c, 43.5f, y + 2.7f, 23, 1.5f, 0xFF334155);
            rr(c, 43.5f, y + 2.7f, 23f * b.optInt("actions") / max, 1.5f, 0xFF4ADE80);
        }
        // Choix permanents : deux touches (sélection puis confirmation).
        rr(c, 70, 12, 28, 50, 0xE60A0618);
        text(c, "Choix permanents", 84, 16, 3.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        if (choices != null) for (int i = 0; i < Math.min(4, choices.length()); i++) {
            JSONObject ch = choices.optJSONObject(i);
            if (ch == null) continue;
            float y = 18 + i * 11f;
            text(c, fit(ch.optString("name"), 26, 2.7f), 71.5f, y + 2.4f, 2.7f,
                    Color.WHITE, Paint.Align.LEFT, true);
            JSONArray opts = ch.optJSONArray("options");
            int selected = ch.optInt("selected", -1);
            for (int o = 0; o < 3; o++) {
                final int ci = i, oo = o;
                String label = opts == null ? "" : opts.optString(o);
                int color = selected == o ? 0xFF2E7D32
                        : confirmChoice == i && confirmOption == o ? 0xFFB91C1C : 0xCC241B4D;
                btn(c, 71.5f + o * 8.4f, y + 3.2f, 8f, 5.2f,
                        (selected == o ? "★ " : confirmChoice == i && confirmOption == o
                                ? "Confirmer ? " : "") + label,
                        color, () -> {
                            if (selected >= 0) return;
                            if (confirmChoice == ci && confirmOption == oo) {
                                command("legend_choice", extra("id", ch.optString("id"),
                                        "option", oo));
                                confirmChoice = -1;
                            } else { confirmChoice = ci; confirmOption = oo; }
                        });
            }
        }
    }

    private void drawQuests(Canvas c) {
        JSONArray quests = legend.optJSONArray("quests");
        text(c, "Quêtes personnalisées de la semaine — selon ton vrai style",
                50, 15.5f, 3.6f, Color.WHITE, Paint.Align.CENTER, true);
        if (quests == null) return;
        for (int i = 0; i < Math.min(6, quests.length()); i++) {
            JSONObject q = quests.optJSONObject(i);
            if (q == null) continue;
            float x = 3 + (i % 3) * 32.3f, y = 18 + (i / 3) * 22f;
            rr(c, x, y, 30.5f, 20, 0xE60A0618);
            drawSprite(c, sprite(petSprites, i * 5 + 3), x + 6, y + 6, 10, false);
            text(c, fit(q.optString("name"), 20, 3f), x + 12, y + 4.6f, 3f,
                    Color.WHITE, Paint.Align.LEFT, true);
            text(c, fit(q.optString("desc"), 28.5f, 2.45f), x + 1.5f, y + 11, 2.45f,
                    0xFFD8B4FE, Paint.Align.LEFT, false);
            rr(c, x + 1.5f, y + 12.4f, 27.5f, 1.8f, 0xFF334155);
            float ratio = q.optInt("goal") <= 0 ? 1f
                    : Math.min(1f, (float) q.optInt("progress") / q.optInt("goal"));
            rr(c, x + 1.5f, y + 12.4f, 27.5f * ratio, 1.8f, 0xFF4ADE80);
            text(c, q.optInt("progress") + "/" + q.optInt("goal"), x + 15.25f, y + 13.9f,
                    2.7f, 0xFFFFE58A, Paint.Align.CENTER, true);
            final String launch = q.optString("launch");
            btn(c, x + 1.5f, y + 14.8f, 13.5f, 5f, "▶ Jouer", 0xFF1565C0,
                    () -> action(launch));
            btn(c, x + 15.8f, y + 14.8f, 13.2f, 5f,
                    q.optBoolean("claimed") ? "★ Fait" : "🎁 Réclamer",
                    q.optBoolean("ready") ? 0xFFB91C1C : 0xFF37474F,
                    () -> command("legend_quest_claim", extra("id", q.optString("id"))));
        }
    }

    private void drawRift(Canvas c) {
        JSONObject rift = legend.optJSONObject("rift");
        text(c, "🌌 Faille hebdomadaire — 5 vrais modes à enchaîner",
                50, 15.5f, 3.8f, Color.WHITE, Paint.Align.CENTER, true);
        if (rift == null) return;
        JSONArray steps = rift.optJSONArray("steps");
        for (int i = 0; i < 5; i++) {
            JSONObject st = steps == null ? null : steps.optJSONObject(i);
            float x = 4 + i * 19.2f;
            boolean done = st != null && st.optBoolean("done");
            boolean current = st != null && st.optBoolean("current");
            rr(c, x, 20, 17.5f, 28, done ? 0xE614532D : current ? 0xE65B1A3A : 0xE60A0618);
            drawSprite(c, sprite(cardSprites, i * 3 + 4), x + 8.75f, 29, 13, false);
            text(c, done ? "★ Étape faite" : current ? "▶ Étape actuelle" : "Étape " + (i + 1),
                    x + 8.75f, 38, 2.8f, 0xFFFFE58A, Paint.Align.CENTER, true);
            text(c, fit(st == null ? "" : st.optString("name"), 16.5f, 2.6f),
                    x + 8.75f, 41.6f, 2.6f, Color.WHITE, Paint.Align.CENTER, true);
            if (current && st != null) {
                final String branch = st.optString("branch");
                btn(c, x + 1.5f, 42.8f, 14.5f, 5f, "▶ Jouer ce mode", 0xFFAD1457,
                        () -> action(branch));
            }
            if (i < 4) text(c, "➜", x + 18.4f, 35, 4f, 0xFFFFD54F,
                    Paint.Align.CENTER, true);
        }
        text(c, "Progression " + rift.optInt("progress") + "/5 • failles traversées : "
                        + rift.optInt("wins"),
                50, 53, 3.2f, Color.WHITE, Paint.Align.CENTER, true);
        btn(c, 35, 55.5f, 30, 6,
                rift.optBoolean("claimed") ? "★ Récompense récupérée" : "🎁 Récompense de faille",
                rift.optBoolean("ready") ? 0xFFB91C1C : 0xFF37474F,
                () -> command("legend_rift_claim", extra()));
    }

    private void drawBoss(Canvas c, long now) {
        JSONObject boss = legend.optJSONObject("boss");
        if (boss == null) return;
        drawSprite(c, sprite(petSprites, 4), 28, 34, 42, false);
        drawSprite(c, sprite(petSprites,
                legend.optJSONObject("guardian") == null ? 8
                        : legend.optJSONObject("guardian").optInt("sprite")), 58, 46, 20, true);
        rr(c, 52, 14, 46, 24, 0xE60A0618);
        text(c, fit("👹 " + boss.optString("name"), 44, 4f), 75, 19.5f, 4f,
                Color.WHITE, Paint.Align.CENTER, true);
        text(c, fit(boss.optString("desc"), 44, 2.5f), 75, 23.4f, 2.5f,
                0xFFD8B4FE, Paint.Align.CENTER, false);
        rr(c, 54, 25, 42, 3, 0xFF334155);
        float ratio = boss.optInt("max_hp") <= 0 ? 0
                : (float) boss.optInt("hp") / boss.optInt("max_hp");
        rr(c, 54, 25, 42 * ratio, 3, 0xFFEF4444);
        text(c, "PV " + boss.optInt("hp") + " / " + boss.optInt("max_hp")
                        + " • dégâts " + boss.optInt("damage"),
                75, 31.4f, 2.8f, 0xFFFFE58A, Paint.Align.CENTER, true);
        text(c, "Sceaux brisés : " + boss.optInt("seals") + "/" + boss.optInt("seals_total")
                        + " • attaques restantes aujourd'hui : " + boss.optInt("attempts_left"),
                75, 35.2f, 2.8f, Color.WHITE, Paint.Align.CENTER, true);
        // Jauge de timing réelle : toucher quand le curseur est dans la zone dorée.
        float phase = ((now - bossStart) % 2400) / 2400f;
        float cursor = phase < 0.5f ? phase * 2f : 2f - phase * 2f;
        rr(c, 52, 42, 46, 5, 0xFF1E293B);
        rr(c, 52 + 46 * 0.42f, 42, 46 * 0.16f, 5, 0xFFFFD54F);
        line(c, 52 + 46 * cursor, 41.4f, 52 + 46 * cursor, 47.6f, Color.WHITE, 0.45f);
        text(c, "Touche ATTAQUER dans la zone dorée", 75, 51, 2.8f, 0xFF67E8F9,
                Paint.Align.CENTER, true);
        btn(c, 58, 53, 34, 7, "⚔️ ATTAQUER AU TIMING", 0xFFB91C1C, () -> {
            float ph = ((System.currentTimeMillis() - bossStart) % 2400) / 2400f;
            float cur = ph < 0.5f ? ph * 2f : 2f - ph * 2f;
            int quality = Math.max(0, 100 - (int) (Math.abs(cur - 0.5f) * 220f));
            command("legend_boss_attack", extra("quality", quality));
            bossStart = System.currentTimeMillis();
        });
    }

    private void drawJournal(Canvas c) {
        JSONArray journal = legend.optJSONArray("journal");
        JSONArray titles = legend.optJSONArray("titles");
        JSONArray stars = legend.optJSONArray("constellation");
        rr(c, 2, 12, 48, 50, 0xE60A0618);
        text(c, "📖 Journal de souvenirs", 26, 16.5f, 3.6f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        if (journal == null || journal.length() == 0)
            text(c, "Tes premières vraies actions écriront ici la légende.",
                    26, 24, 2.8f, Color.WHITE, Paint.Align.CENTER, false);
        else for (int i = 0; i < Math.min(12, journal.length()); i++)
            text(c, fit("• " + journal.optString(i), 45, 2.55f), 4, 21 + i * 3.4f, 2.55f,
                    Color.WHITE, Paint.Align.LEFT, false);
        rr(c, 52, 12, 46, 22, 0xE60A0618);
        text(c, "👑 Titres de la Légende", 75, 16.5f, 3.6f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        if (titles == null || titles.length() == 0)
            text(c, "Aucun titre pour l'instant : joue, l'arbre s'en souviendra.",
                    75, 22, 2.7f, Color.WHITE, Paint.Align.CENTER, false);
        else for (int i = 0; i < Math.min(8, titles.length()); i++)
            text(c, fit("★ " + titles.optString(i), 43, 2.7f), 54, 20.5f + i * 1.9f, 2.7f,
                    Color.WHITE, Paint.Align.LEFT, true);
        rr(c, 52, 36, 46, 26, 0xE60A0618);
        text(c, "⭐ Constellation mémoire", 75, 40.5f, 3.6f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        text(c, "Touche une étoile prête pour la récompense", 75, 44, 2.6f,
                0xFFD8B4FE, Paint.Align.CENTER, false);
        if (stars != null) for (int i = 0; i < Math.min(40, stars.length()); i++) {
            JSONObject st = stars.optJSONObject(i);
            if (st == null) continue;
            float x = 56 + (i % 10) * 4.1f, y = 48 + (i / 10) * 3.6f;
            int color = st.optBoolean("claimed") ? 0xFFFFD54F
                    : st.optBoolean("ready") ? 0xFFEF4444 : 0xFF475569;
            text(c, "★", x, y, 3.2f, color, Paint.Align.CENTER, true);
            final String branch = st.optString("branch");
            final int tier = st.optInt("tier");
            hot(x - 2, y - 2.6f, 4, 3.6f,
                    () -> command("legend_star_claim", extra("branch", branch, "tier", tier)));
        }
    }

    public boolean touch(float px, float py, float widthPx, float heightPx, long now) {
        u = heightPx / 64f; ux = widthPx / 100f; vw = widthPx; vh = heightPx; ox = 0f; oy = 0f;
        float x = px / ux, y = py / u;
        for (int i = btns.size() - 1; i >= 0; i--) {
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) { b.act.run(); return true; }
        }
        return false;
    }
}
