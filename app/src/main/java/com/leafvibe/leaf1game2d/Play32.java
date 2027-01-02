package com.leafvibe.leaf1game2d;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Play32 — Leaf of Legend 32.0 : tous les jeux de Pierre en boucles jouables
 * visibles (placement, timing, choix, fusion, récolte, déplacement), reliées
 * à la progression du moteur via play32_result. Aucun bouton de probabilité :
 * le score vient de ce que le joueur fait à l'écran. Mécaniques inspirées
 * des familles de jeux envoyées par Pierre ; aucun asset, nom ni musique
 * copié, adversaires et dresseurs simulés hors ligne.
 *
 * Coordonnées de design : 100 x 64 unités paysage. MainActivity passe la
 * largeur et la hauteur utile (hors barre de navigation du bas).
 */
public final class Play32 {
    public interface Callback {
        void onResult(String id, int score, boolean win, int wave,
                      String oldId, String oldFeature);
        void onAction(String action); // close/arena/clan/breed/evo/trade/index/raid/kingdom
    }

    public Bitmap[] petSprites, buildingSprites, cardSprites, iconSprites;
    /** 48 : un pet de l'inventaire de Pierre (id/nom/niveau/stade/élément/art/sprite exacts). */
    public static final class OwnedPet48 {
        public final int id, level, stage, element, art;
        public final String name;
        public final Bitmap sprite;
        public OwnedPet48(int id, String name, int level, int stage, int element,
                          int art, Bitmap sprite) {
            this.id = id; this.name = name == null ? "Pet" : name;
            this.level = level; this.stage = stage; this.element = element;
            this.art = art; this.sprite = sprite;
        }
    }
    private OwnedPet48[] ownedPets48 = new OwnedPet48[0];
    /** 48 : équipe mini-jeux choisie d'abord, puis deck/plus forts (MainActivity). */
    public void setOwnedPets48(OwnedPet48[] pets) {
        ownedPets48 = pets == null ? new OwnedPet48[0] : pets;
    }
    public int ownedCount48() { return ownedPets48.length; }
    private OwnedPet48 owned48(int slot) {
        return slot >= 0 && slot < ownedPets48.length ? ownedPets48[slot] : null;
    }
    private String ownedLabel48(int slot) {
        OwnedPet48 o = owned48(slot);
        return o == null ? "" : o.name + " Niv." + o.level;
    }
    public Bitmap bgAnime, bgBattle; // 34 fonds peints IA anime
    public Bitmap[] decor50; // 50 décor IA détouré (bas d'écran mini-jeux)
    private Callback cb;
    public void setCallback(Callback c) { cb = c; }

    // id, nom, catégorie, description, old_id (modes14), old_feature (31)
    private static final String[][] GAMES = {
        {"td32","🏹 Tower Defense cartes","Défense","Place tes tours sur le chemin, vagues visibles, sorts manuels, boss.","td",""},
        {"arene32","🃏 Arène cartes","Défense","Voies, ponts, élixir, couronnes, trophées, coffres et ligues.","",""},
        {"campagne32","⭐ Campagne idle","Combat","Tes pets attaquent, tu déclenches compétences et ultimes par stage.","donjon_idle",""},
        {"boss32","👹 Boss en vagues","Combat","Boss énorme, vagues d'ajouts, compétences, dégâts classés.","","world_boss31"},
        {"capture32","🎯 Monde capture","Monde","Approche le pet sauvage, affaiblis-le, capture au timing.","capture",""},
        {"village_social32","🏡 Village social","Monde","Visite les maisons, likes, livre d'or, cadeaux et demandes.","",""},
        {"village_vivant32","🏙️ Village vivant","Monde","Métiers, collecte, bonheur et demandes des habitants.","",""},
        {"mmo32","🌍 Monde MMO simulé","Monde","Déplacement, quête PNJ, portail, monture et chat simulé.","mmo",""},
        {"guilde32","🛡️ Guilde & guerre","Combat","Carte des bases, scout, contribution et attaque de clan.","clans",""},
        {"cuisine32","🍳 Cuisine royale","Mini-jeux","Reproduis la recette dans l'ordre, avant la fin du minuteur.","","cooking31"},
        {"mine32","⛏️ Mine de cristal","Mini-jeux","Creuse la grille : cristaux, fragments et pièges cachés.","","mining31"},
        {"labyrinthe32","🌀 Labyrinthe du trésor","Mini-jeux","Déplace-toi case par case, clés, pièges et coffre final.","","maze31"},
        {"expedition32","🗺️ Expédition","Mini-jeux","Choisis ta route sur la carte, événements et provisions.","","expedition31"},
        {"roguelike32","🎲 Donjon roguelike","Combat","3 salles au choix par étage, reliques empilables, boss final.","roguelike","roguelike31"},
        {"peche32","🎣 Pêche au timing","Mini-jeux","Lance au bon moment dans la zone dorée, collection de poissons.","peche",""},
        {"quiz32","🌍 Quiz du monde","Mini-jeux","Questions, série de bonnes réponses et record.","quiz",""},
        {"alchimie32","⚗️ Alchimie merge","Création","Fusionne deux ingrédients identiques, découvre les recettes.","alchimie",""},
        {"agriculture32","🌾 Agriculture & ferme","Création","Plante, arrose, récolte : la nourriture nourrit tes pets.","",""},
        {"clicker32","👆 Clicker monstres","Mini-jeux","Tape le monstre, combo, améliorations et boss minute.","clicker",""},
        {"memoire32","🃏 Mémoire de cartes","Mini-jeux","Retrouve les paires de pets en un minimum de coups.","minijeux",""},
        {"portes32","🚪 Portes-énigmes","Mini-jeux","Indices, portes en série, trésor ou piège derrière chacune.","",""},
        {"rythme32","🎵 Rythme Leaf","Mini-jeux","Touche les notes quand elles traversent la ligne dorée.","",""},
        {"geo32","🧭 Géo-quiz carte","Mini-jeux","Touche le bon continent sur la carte du monde.","",""},
        {"course32","🐾 Course de pets","Mini-jeux","Change de couloir, évite les obstacles, ramasse les étoiles.","",""},
        {"deck32","🃏 Duel de deck","Combat","Main de cartes, énergie, combos contre le héros rival.","cartes",""},
        {"autobattler32","♟️ Auto-battler pets","Combat","Draft tes pets, place avant/arrière, bataille automatique.","factions",""},
        {"survie32","🌙 Survie de base","Défense","Collecte le jour, défends la base la nuit contre les vagues.","survie",""},
        {"construction32","🧱 Construction & déco","Création","Pose bâtiments et décors sur la grille, variété récompensée.","construction",""},
        {"histoire32","📖 Histoire à choix","Monde","Décisions de règne : bonheur, trésor, armée, conséquences.","histoire",""},
        {"tycoon32","🛍️ Boutique tycoon","Création","Sers les clients dans l'ordre, files d'attente et upgrades.","",""},
    };
    private static final String[] CATS = {"Tous","Défense","Combat","Monde","Mini-jeux","Création"};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random();
    private float u = 10f, ux = 10f, ox = 0f, oy = 0f, vw = 0f, vh = 0f; // 36 pleine largeur/hauteur
    private JSONObject modes32;
    public void setState(JSONObject m) { modes32 = m; }
    // ---- 47.0 : difficulté globale, pause, records, défis du jour, session ----
    private int difficulty47 = 1; // 0 Facile, 1 Normal, 2 Héroïque (session)
    private boolean paused47 = false, help47 = false;
    private int bestAtStart47 = 0, overlayBtnStart47 = Integer.MAX_VALUE;
    private boolean sessionCounted47 = false;
    // session (mémoire seulement, survit aux allers-retours hub/jeu)
    private static int sessPlays47 = 0, sessWins47 = 0, sessScore47 = 0,
            sessRecords47 = 0, sessHeroicWins47 = 0;
    private static final java.util.Set<String> sessGames47 = new java.util.HashSet<>();
    private static final List<String> sessHistory47 = new ArrayList<>();
    /** 47 : difficulté globale du moteur v47. À appeler avant openGame/openHub
     *  (effet immédiat sinon). Réelle partout, via facteurs centraux :
     *  vitesse de jeu (tick) x0,8/x1/x1,25 ; compte à rebours des minuteurs
     *  x0,8/x1/x1,25 en durée ; score final envoyé x0,8/x1/x1,5. */
    public void setDifficulty47(int d) { difficulty47 = Math.max(0, Math.min(2, d)); }
    /** 47 : difficulté courante 0/1/2 (pour resynchroniser le moteur). */
    public int difficulty47() { return difficulty47; }
    private String difficultyName47() { return difficulty47 == 0 ? "Facile" : difficulty47 == 2 ? "Héroïque" : "Normal"; }
    private float speedFactor47() { return difficulty47 == 0 ? 0.80f : difficulty47 == 2 ? 1.25f : 1f; }
    private float timerFactor47() { return difficulty47 == 0 ? 1.25f : difficulty47 == 2 ? 0.80f : 1f; }
    private float scoreFactor47() { return difficulty47 == 0 ? 0.80f : difficulty47 == 2 ? 1.50f : 1f; }
    private int finalScore47() { return Math.max(0, Math.round(score * scoreFactor47())); }
    private boolean recordBeaten47() { return bestAtStart47 > 0 && finalScore47() > bestAtStart47; }
    private void countSession47(boolean win) {
        if (sessionCounted47) return;
        sessionCounted47 = true;
        sessPlays47++; if (win) sessWins47++;
        if (win && difficulty47 == 2) sessHeroicWins47++;
        sessScore47 += finalScore47();
        sessGames47.add(screen);
        if (recordBeaten47()) sessRecords47++;
        sessHistory47.add(0, (win ? "🏆 " : "💫 ") + meta(screen)[1] + " — " + finalScore47()
                + " pts (" + difficultyName47() + ")" + (recordBeaten47() ? " 🏅 record !" : ""));
        while (sessHistory47.size() > 6) sessHistory47.remove(sessHistory47.size() - 1);
    }

    private String screen = "hub"; // hub ou id du jeu
    private int hubCat = 0, hubPage = 0;
    private String msg = "";
    private long msgUntil = 0;

    // État commun de partie
    private int score = 0;
    private boolean finished = false, won = false, resultSent = false;
    private float timer = 0f, elapsed = 0f;
    private long lastTick = 0L;
    private int stage = 1, wave = 1, hp = 100, maxHp = 100, energy = 0, gold = 0;
    private final int[] grid = new int[96];
    private final int[] grid2 = new int[96];
    private int sel = -1, sel2 = -1, count = 0, count2 = 0, streak = 0;
    private float fx = 50f, fy = 34f, tx = 50f, ty = 34f, phase = 0f;
    private final List<float[]> ents = new ArrayList<>();   // x,y,hp,max,kind,cool,extra
    private final List<float[]> projs = new ArrayList<>();  // x,y,cibleIdx,degats,kind
    private final List<String> log = new ArrayList<>();
    private float[] cd = new float[6];
    private final float[] ftimers = new float[96];
    private float energyF = 0f, dmgAcc = 0f;

    private static final class Btn {
        RectF r; String label; int color; Runnable act; boolean draw = true;
        Btn(float x, float y, float w, float h, String l, int c, Runnable a) {
            r = new RectF(x, y, x + w, y + h); label = l; color = c; act = a;
        }
    }
    private final List<Btn> btns = new ArrayList<>();

    public boolean inGame() { return !"hub".equals(screen); }
    public String currentId() { return screen; }

    public void openHub() { screen = "hub"; finished = false; paused47 = false; help47 = false; }
    public void openGame(String id, long now) {
        if ("arene32".equals(id)) { if (cb != null) cb.onAction("arena"); return; }
        screen = id; reset(now);
    }

    private void reset(long now) {
        score = 0; finished = false; won = false; resultSent = false;
        timer = 0f; elapsed = 0f; lastTick = now;
        stage = 1; wave = 1; hp = maxHp = 100; energy = 0; gold = 0;
        sel = -1; sel2 = -1; count = 0; count2 = 0; streak = 0;
        fx = 20f; fy = 34f; tx = fx; ty = fy; phase = 0f;
        ents.clear(); projs.clear(); log.clear();
        java.util.Arrays.fill(grid, 0); java.util.Arrays.fill(grid2, 0);
        java.util.Arrays.fill(cd, 0f); java.util.Arrays.fill(ftimers, 0f);
        energyF = 0f; dmgAcc = 0f;
        msg = ""; paused47 = false; help47 = false; sessionCounted47 = false;
        JSONObject pr47 = progress(screen);
        bestAtStart47 = pr47 == null ? 0 : pr47.optInt("best");
        initGame();
    }

    private String[] meta(String id) {
        for (String[] g : GAMES) if (g[0].equals(id)) return g;
        return GAMES[0];
    }
    private JSONObject progress(String id) {
        if (modes32 == null) return null;
        JSONArray gs = modes32.optJSONArray("games");
        if (gs != null) for (int i = 0; i < gs.length(); i++) {
            JSONObject g = gs.optJSONObject(i);
            if (g != null && id.equals(g.optString("id"))) return g;
        }
        return null;
    }
    private void say(String s) { msg = s; msgUntil = System.currentTimeMillis() + 3200; }
    private void addLog(String s) { log.add(0, s); while (log.size() > 4) log.remove(log.size() - 1); }

    private void finish(boolean win) {
        if (finished) return;
        finished = true; won = win; paused47 = false;
        countSession47(win);
        if (!resultSent && cb != null) {
            resultSent = true;
            String[] m = meta(screen);
            cb.onResult(screen, finalScore47(), win, wave, m[4], m[5]); // 47 score x difficulté
        }
    }
    private void quitToHub() {
        if (!finished && finalScore47() >= 100 && !resultSent && cb != null) {
            resultSent = true;
            countSession47(false);
            String[] m = meta(screen);
            cb.onResult(screen, finalScore47(), false, wave, m[4], m[5]);
        }
        screen = "hub"; finished = false; paused47 = false; help47 = false;
    }

    // ------------------------------------------------------------ dessin util
    private float X(float x) { return ox + x * ux; } // 36: positions étalées pleine largeur, sprites non déformés
    private float Y(float y) { return oy + y * u; }
    private void rr(Canvas c, float x, float y, float w, float h, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.2f * u, 1.2f * u, p);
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
        Btn b = new Btn(x, y, w, h, label, color, act); btns.add(b);
        rr(c, x, y, w, h, color);
        p.setStyle(Paint.Style.STROKE); p.setColor(0xFF0B0618); p.setStrokeWidth(0.22f * u);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), 1.2f * u, 1.2f * u, p);
        float size = Math.min(3.1f, h * 0.42f);
        text(c, fit(label, w - 1.5f, size), x + w / 2, y + h / 2 + size * 0.36f,
                size, Color.WHITE, Paint.Align.CENTER, true);
    }
    private void hot(float x, float y, float w, float h, Runnable act) {
        Btn b = new Btn(x, y, w, h, "", 0, act); b.draw = false; btns.add(b);
    }
    private Bitmap sprite(Bitmap[] arr, int idx) {
        return arr == null || arr.length == 0 ? null : arr[Math.floorMod(idx, arr.length)];
    }
    private void drawSprite(Canvas c, Bitmap b, float cx, float cy, float size, boolean flip) {
        if (b == null) { text(c, "🐉", cx, cy + size * 0.3f, size * 0.7f,
                0xFFFFD54F, Paint.Align.CENTER, true); return; }
        float sc = Math.min(size / Math.max(1, b.getWidth()), size / Math.max(1, b.getHeight()));
        float dw = b.getWidth() * sc, dh = b.getHeight() * sc;
        RectF dst = new RectF(X(cx) - dw / 2 * u, Y(cy) - dh / 2 * u, X(cx) + dw / 2 * u, Y(cy) + dh / 2 * u);
        p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setAlpha(255);
        if (flip) { c.save(); c.scale(-1, 1, X(cx), Y(cy)); c.drawBitmap(b, null, dst, p); c.restore(); }
        else c.drawBitmap(b, null, dst, p);
    }
    // 47 ombre de contact au sol sous chaque sprite (pet/bâtiment touche le sol)
    private void contactShadow47(Canvas c, float cx, float cy, float size, float widthMul) {
        p.setStyle(Paint.Style.FILL); p.setColor(0x44000000);
        float gy = cy + size * 0.44f;
        c.drawOval(new RectF(X(cx - size * widthMul), Y(gy - size * 0.09f),
                X(cx + size * widthMul), Y(gy + size * 0.09f)), p);
        p.setColor(0x33000000);
        c.drawOval(new RectF(X(cx - size * widthMul * 0.62f), Y(gy - size * 0.055f),
                X(cx + size * widthMul * 0.62f), Y(gy + size * 0.055f)), p);
    }
    private void pet(Canvas c, int idx, float cx, float cy, float size, boolean flip) {
        contactShadow47(c, cx, cy, size, 0.40f);
        drawSprite(c, sprite(petSprites, idx), cx, cy, size, flip);
    }
    /** 48 : TON pet d'inventaire (sprite + nom). Slot sans pet possédé =
     *  emplacement libre 🥚, jamais un pet inventé présenté comme le tien. */
    private void myPet48(Canvas c, int slot, float cx, float cy, float size,
                         boolean flip, boolean label) {
        OwnedPet48 o = owned48(slot);
        if (o == null) {
            contactShadow47(c, cx, cy, size, 0.40f);
            text(c, "🥚", cx, cy + size * 0.32f, size * 0.72f,
                    0xFFFFD54F, Paint.Align.CENTER, true);
            if (label) text(c, fit("Emplacement libre", size * 1.9f, 2.3f), cx,
                    cy + size * 0.72f, 2.3f, 0xFFD8B4FE, Paint.Align.CENTER, true);
            return;
        }
        contactShadow47(c, cx, cy, size, 0.40f);
        if (o.sprite != null) drawSprite(c, o.sprite, cx, cy, size, flip);
        else drawSprite(c, sprite(petSprites, o.art), cx, cy, size, flip);
        if (label) text(c, fit(o.name + " Niv." + o.level, size * 2.1f, 2.4f), cx,
                cy + size * 0.72f, 2.4f, Color.WHITE, Paint.Align.CENTER, true);
    }
    /** 48 avatar principal : ton 1er pet ; repli générique dit clairement si
     *  l'inventaire est vide (aucun pet possédé inventé). */
    private void myAvatar48(Canvas c, float cx, float cy, float size, boolean flip) {
        if (ownedPets48.length > 0) { myPet48(c, 0, cx, cy, size, flip, true); return; }
        pet(c, 6, cx, cy, size, flip);
        text(c, fit("Aucun pet possédé : ouvre un œuf !", size * 2.6f, 2.3f), cx,
                cy + size * 0.72f, 2.3f, 0xFFFFE58A, Paint.Align.CENTER, true);
    }
    /** 48 compagnon visible dans les jeux sans pet du joueur à l'écran. */
    private void drawCompanion48(Canvas c) {
        if (ownedPets48.length == 0) return;
        rr(c, 84, 14.6f, 14.5f, 11.5f, 0xCC17082E);
        myPet48(c, 0, 91.2f, 19.4f, 7.5f, false, false);
        text(c, fit(ownedPets48[0].name, 13.5f, 2.2f), 91.2f, 25.2f, 2.2f,
                0xFFFFE58A, Paint.Align.CENTER, true);
    }
    private void building(Canvas c, int idx, float cx, float cy, float size) {
        contactShadow47(c, cx, cy, size, 0.48f);
        drawSprite(c, sprite(buildingSprites, idx), cx, cy, size, false);
    }
    private void cardImg(Canvas c, int idx, float cx, float cy, float size) {
        contactShadow47(c, cx, cy, size, 0.36f);
        drawSprite(c, sprite(cardSprites, idx), cx, cy, size, false);
    }
    private void bar(Canvas c, float x, float y, float w, float h, float frac, int color) {
        rr(c, x, y, w, h, 0xCC101826);
        rr(c, x + 0.2f, y + 0.2f, Math.max(0f, (w - 0.4f) * Math.max(0f, Math.min(1f, frac))),
                h - 0.4f, color);
    }

    // ------------------------------------------------------------ entrée
    public void draw(Canvas c, float w, float h, long now) {
        u = h / 64f; ux = w / 100f; vw = w; vh = h; ox = 0f; oy = 0f; // 36: toute la zone au-dessus nav
        btns.clear();
        tick(now);
        // 34.0 fond peint IA anime + voile lisible, aucun fond plat.
        Bitmap bg34 = ("hub".equals(screen) || bgBattle == null) ? bgAnime : bgBattle;
        if (bg34 != null) { float sc = Math.max(vw / bg34.getWidth(), vh / bg34.getHeight());
            float dw = bg34.getWidth() * sc, dh = bg34.getHeight() * sc;
            c.drawBitmap(bg34, null, new RectF((vw - dw) / 2f, (vh - dh) / 2f, (vw + dw) / 2f, (vh + dh) / 2f), p); }
        rr(c, 0, 0, 100, 64, 0x99140A2E);
        // 47 fond cohérent : horizon + bande de sol commune à tous les jeux
        rr(c, 0, 50, 100, 14, 0x33140A2E);
        line(c, 0, 50, 100, 50, 0x4467E8F9, 0.18f);
        // 50 décor IA détouré le long du sol (repli cercles si absent).
        if (decor50 != null && decor50.length > 0) {
            int[] order50 = {0, 7, 2, 12, 1, 9, 3};
            for (int i = 0; i < 7; i++) {
                Bitmap db = decor50[order50[i] % decor50.length];
                if (db == null) continue;
                float dh = 11f, dw = dh * 256f / 320f;
                float cx = 6 + i * 15f;
                p.setShader(null); p.setAlpha(235); p.setColorFilter(null);
                c.drawBitmap(db, null, new RectF(X(cx - dw / 2f), Y(63f - dh),
                        X(cx + dw / 2f), Y(63f)), p);
                p.setAlpha(255);
            }
        } else {
            for (int i = 0; i < 7; i++)
                circle(c, 6 + i * 15f, 55 + (i % 3) * 3f, 2.6f, 0x18FFFFFF);
        }
        overlayBtnStart47 = Integer.MAX_VALUE;
        if ("hub".equals(screen)) drawHub(c, now);
        else {
            drawGameHeader(c);
            drawGame(c, now);
            if (finished) drawFinish(c);
        }
        if (help47) drawHelp47(c);
        else if (paused47 && !"hub".equals(screen) && !finished) drawPause47(c);
        if (System.currentTimeMillis() < msgUntil && !msg.isEmpty()) {
            rr(c, 12, 56.5f, 76, 6.5f, 0xEE263238);
            text(c, fit(msg, 73, 3.0f), 50, 60.8f, 3.0f, 0xFFFFE58A,
                    Paint.Align.CENTER, true);
        }
    }

    public boolean touch(float px, float py, float w, float h, long now) {
        u = h / 64f; ux = w / 100f; vw = w; vh = h; ox = 0f; oy = 0f;
        float x = px / ux, y = py / u;
        lastTouchX = x; lastTouchY = y;
        for (int i = btns.size() - 1; i >= 0; i--) {
            if ((paused47 || help47) && i < overlayBtnStart47) continue; // 47 overlay modal
            Btn b = btns.get(i);
            if (b.r.contains(x, y)) { if (b.act != null) b.act.run(); return true; }
        }
        return true; // écran plein : ne pas laisser passer au scroll
    }

    private void drawHub(Canvas c, long now) {
        JSONObject arena = modes32 == null ? null : modes32.optJSONObject("arena");
        text(c, fit("🎮 JEUX — tous tes jeux, jouables au doigt", 74, 4.4f), 3, 5.8f, 4.4f,
                Color.WHITE, Paint.Align.LEFT, true);
        String sub = modes32 == null ? "Chargement de ta progression…"
                : modes32.optInt("total") + " jeux • " + modes32.optInt("total_plays")
                + " parties • " + modes32.optInt("total_wins") + " victoires"
                + (arena == null ? "" : " • 🃏 Arène " + arena.optString("league")
                + " " + arena.optInt("trophies") + "🏆 • coffre "
                + arena.optInt("chest_progress") + "/10 couronnes");
        text(c, fit(sub, 82, 2.9f), 3, 9.6f, 2.9f, 0xFF67E8F9, Paint.Align.LEFT, false);
        // 48 ton équipe de mini-jeux, visible dès le hub.
        String team48 = ownedPets48.length == 0
                ? "🐉 Aucun pet possédé pour l'instant : ouvre un œuf, il jouera ici !"
                : "🐉 Tes pets dans les jeux : " + ownedLabel48(0)
                + (ownedPets48.length > 1 ? " • " + ownedLabel48(1) : "")
                + (ownedPets48.length > 2 ? " • " + ownedLabel48(2) : "")
                + "  (🐉 Mes pets pour changer)";
        text(c, fit(team48, 94, 2.5f), 3, 12.7f, 2.5f, 0xFFFFE58A,
                Paint.Align.LEFT, true);
        btn(c, 79, 1.5f, 8, 7, "?", 0xFF00897B, () -> help47 = true);
        btn(c, 88, 1.5f, 10, 7, "✕ Fermer", 0xFF37474F,
                () -> { if (cb != null) cb.onAction("close"); });
        for (int i = 0; i < CATS.length; i++) {
            final int ci = i;
            btn(c, 3 + i * 11.2f, 14.0f, 10.6f, 5.0f, CATS[i],
                    hubCat == i ? 0xFFAD1457 : 0xFF263238,
                    () -> { hubCat = ci; hubPage = 0; });
        }
        // 47 difficulté globale du hub (réelle : vitesse, minuteurs, score)
        String[] diffs47 = {"Facile", "Normal", "Héroïque"};
        for (int i = 0; i < 3; i++) {
            final int di = i;
            btn(c, 71 + i * 9.2f, 14.0f, 8.8f, 5.0f, diffs47[i],
                    difficulty47 == i ? 0xFFFB8C00 : 0xFF263238,
                    () -> { difficulty47 = di;
                            say("Difficulté " + difficultyName47() + " : vitesse x"
                                    + speedFactor47() + ", score x" + scoreFactor47()); });
        }
        List<String[]> list = new ArrayList<>();
        for (String[] g : GAMES) if (hubCat == 0 || CATS[hubCat].equals(g[2])) list.add(g);
        int perPage = 8, pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        hubPage = Math.max(0, Math.min(pages - 1, hubPage));
        for (int i = 0; i < perPage; i++) {
            int idx = hubPage * perPage + i;
            if (idx >= list.size()) break;
            String[] g = list.get(idx);
            float x = 3 + (i % 4) * 24f, y = 19.8f + (i / 4) * 14.6f;
            rr(c, x, y, 22.5f, 13.8f, 0xFF1E1B4B);
            int gi = java.util.Arrays.asList(GAMES).indexOf(g);
            if (gi % 3 == 0) myPet48(c, gi / 3, x + 5.5f, y + 6, 9, false, false);
            else if (gi % 3 == 1) building(c, gi, x + 5.5f, y + 6, 9);
            else cardImg(c, gi, x + 5.5f, y + 6, 9);
            text(c, fit(g[1], 15.5f, 3.0f), x + 10.5f, y + 4.2f, 3.0f,
                    Color.WHITE, Paint.Align.LEFT, true);
            JSONObject pr = progress(g[0]);
            int best47 = pr == null ? 0 : pr.optInt("best");
            // 47 record personnel en avant, médaille si déjà un record
            text(c, fit(best47 > 0 ? "🏅 Record " + best47 : "🏅 Aucun record", 15.5f, 2.7f),
                    x + 10.5f, y + 7.8f, 2.7f, 0xFFFFD54F, Paint.Align.LEFT, true);
            String prog = pr == null ? "Jamais joué"
                    : pr.optInt("plays") + " parties • " + pr.optInt("wins") + " victoires";
            text(c, fit(prog, 11f, 2.3f), x + 1.2f, y + 12.6f, 2.3f,
                    0xFF86EFAC, Paint.Align.LEFT, false);
            text(c, fit(g[3], 20.5f, 2.2f), x + 1.2f, y + 10.4f, 2.2f,
                    0xFFD8B4FE, Paint.Align.LEFT, false);
            final String id = g[0];
            btn(c, x + 12.5f, y + 9.2f, 9, 4.8f, "▶ Jouer", 0xFF2E7D32,
                    () -> openGame(id, System.currentTimeMillis()));
        }
        drawChallenges47(c);
        btn(c, 3, 56.5f, 12, 6.5f, "◀ Préc.", 0xFF263238,
                () -> hubPage = Math.max(0, hubPage - 1));
        text(c, "Page " + (hubPage + 1) + "/" + pages, 21, 60.8f, 2.9f,
                Color.WHITE, Paint.Align.CENTER, true);
        btn(c, 27, 56.5f, 12, 6.5f, "Suiv. ▶", 0xFF263238,
                () -> hubPage = Math.min(pages - 1, hubPage + 1));
        String[][] shortcuts = {{"💞 Élevage","breed"},{"🌿 Évolutions","evo"},
                {"🛍️ Boutique","boutique"},{"🥚 Index","index"},{"🏰 Raid 3D","raid"},
                {"🐉 Mes pets","team48"}};
        for (int i = 0; i < shortcuts.length; i++) {
            final String act = shortcuts[i][1];
            btn(c, 41 + i * 9.7f, 56.5f, 9.2f, 6.5f, shortcuts[i][0], 0xFF4A148C,
                    () -> { if (cb != null) cb.onAction(act); });
        }
    }

    private void drawGameHeader(Canvas c) {
        String[] m = meta(screen);
        btn(c, 2, 1.5f, 13, 7, "◀ Jeux", 0xFF263238, this::quitToHub);
        text(c, fit(m[1], 42, 4.2f), 17, 6.8f, 4.2f, Color.WHITE,
                Paint.Align.LEFT, true);
        rr(c, 59, 1.5f, 23, 7, 0xCC0B0618);
        String scoreLine47 = "⭐ " + finalScore47()
                + (difficulty47 != 1 ? " (x" + scoreFactor47() + ")" : "")
                + (timer > 0 ? " • ⏱ " + (int) Math.ceil(timer) + "s" : "")
                + (recordBeaten47() ? " 🏅" : bestAtStart47 > 0 ? " /🏅" + bestAtStart47 : "");
        text(c, fit(scoreLine47, 21.5f, 3.0f), 70.5f, 6.4f, 3.0f,
                recordBeaten47() ? 0xFF86EFAC : 0xFFFFD54F, Paint.Align.CENTER, true);
        // 47 pause/reprendre + tutoriel dans l'en-tête de jeu
        btn(c, 83.5f, 1.5f, 7, 7, paused47 ? "▶" : "⏸",
                paused47 ? 0xFF43A047 : 0xFF37474F, () -> paused47 = !paused47);
        btn(c, 91.5f, 1.5f, 7, 7, "?", 0xFF00897B, () -> help47 = true);
        text(c, fit(m[3] + "  •  " + difficultyName47(), 58, 2.7f), 3, 12.3f, 2.7f, 0xFFD8B4FE,
                Paint.Align.LEFT, false);
        String myTeam48 = ownedPets48.length == 0 ? "🐉 Aucun pet possédé"
                : "🐉 " + ownedLabel48(0)
                + (ownedPets48.length > 1 ? " • " + ownedLabel48(1) : "")
                + (ownedPets48.length > 2 ? " • " + ownedLabel48(2) : "");
        text(c, fit(myTeam48, 37, 2.5f), 98, 12.3f, 2.5f, 0xFFFFE58A,
                Paint.Align.RIGHT, true);
    }
    private void drawPause47(Canvas c) {
        overlayBtnStart47 = btns.size();
        rr(c, 0, 0, 100, 64, 0xAA0B0618);
        rr(c, 28, 18, 44, 28, 0xF217082E);
        text(c, "⏸ PAUSE", 50, 27f, 5.5f, Color.WHITE, Paint.Align.CENTER, true);
        text(c, "Minuteur et ennemis gelés.", 50, 32f, 3.0f, 0xFFD8B4FE,
                Paint.Align.CENTER, false);
        btn(c, 32, 35, 36, 7, "▶ Reprendre", 0xFF2E7D32, () -> paused47 = false);
        btn(c, 32, 43.5f, 17, 6, "? Aide", 0xFF00897B, () -> help47 = true);
        btn(c, 51, 43.5f, 17, 6, "🎮 Jeux", 0xFF6D28D9, this::quitToHub);
    }
    private void drawHelp47(Canvas c) {
        overlayBtnStart47 = btns.size();
        rr(c, 0, 0, 100, 64, 0xCC0B0618);
        rr(c, 12, 8, 76, 48, 0xF217082E);
        boolean hub = "hub".equals(screen);
        String cat = hub ? "" : meta(screen)[2];
        text(c, hub ? "❓ Les jeux Leaf" : "❓ " + meta(screen)[1], 50, 15f, 4.6f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        String[] lines;
        if (hub) lines = new String[]{
            "Choisis une catégorie, puis ▶ Jouer sur un jeu.",
            "Difficulté Facile/Normal/Héroïque : vitesse du jeu,",
            "durée des minuteurs et score final changent vraiment.",
            "🏅 = ton record personnel sur chaque jeu.",
            "Défis du jour : progression de ta session, en bas du hub.",
            "Dans un jeu : ⏸ pause, ? aide, ◀ Jeux pour revenir.",
        };
        else {
            String tip;
            switch (cat) {
                case "Défense": tip = "Place tes défenses, lance les vagues quand tu es prêt, améliore au bon moment.";
                    break;
                case "Combat": tip = "Déclenche compétences et ultimes au bon moment, surveille tes PV et ton énergie.";
                    break;
                case "Monde": tip = "Explore, parle, collecte : touche les endroits et personnages à l'écran.";
                    break;
                case "Création": tip = "Construis/fusionne/récolte : la variété et l'ordre rapportent plus.";
                    break;
                default: tip = "Timing et précision : vise la zone dorée, enchaîne les séries sans faute.";
                    break;
            }
            lines = new String[]{
                meta(screen)[3],
                tip,
                "Score en haut à droite" + (bestAtStart47 > 0
                        ? " • 🏅 ton record : " + bestAtStart47 : " • premier record à poser !"),
                "Difficulté " + difficultyName47() + " : vitesse x" + speedFactor47()
                        + ", minuteurs x" + timerFactor47() + ", score x" + scoreFactor47() + ".",
                "⏸ gèle minuteur et ennemis. ◀ Jeux sauvegarde ton score.",
                "Adversaires simulés hors ligne, aucun pet perdu.",
            };
        }
        for (int i = 0; i < lines.length; i++)
            text(c, fit(lines[i], 70, 3.0f), 50, 21.5f + i * 4.6f, 3.0f,
                    0xFFEDE7F6, Paint.Align.CENTER, false);
        btn(c, 36, 48.5f, 28, 6.5f, "▶ Fermer", 0xFF00897B, () -> help47 = false);
    }
    // 47 défis du jour déterministes par date, progression de session
    private void drawChallenges47(Canvas c) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        long seed = cal.get(java.util.Calendar.YEAR) * 372L
                + cal.get(java.util.Calendar.DAY_OF_YEAR);
        String[][] pool = {
            {"Jouer 3 parties", String.valueOf(Math.min(3, sessPlays47)), "3"},
            {"Gagner 2 parties", String.valueOf(Math.min(2, sessWins47)), "2"},
            {"Marquer 3 000 pts", String.valueOf(Math.min(3000, sessScore47)), "3000"},
            {"3 jeux différents", String.valueOf(Math.min(3, sessGames47.size())), "3"},
            {"Battre 1 record", String.valueOf(Math.min(1, sessRecords47)), "1"},
            {"1 victoire Héroïque", String.valueOf(Math.min(1, sessHeroicWins47)), "1"},
        };
        java.util.Random r = new java.util.Random(seed);
        int[] pick = {-1, -1, -1};
        for (int i = 0; i < 3; i++) {
            int v; boolean dup;
            do { v = r.nextInt(pool.length); dup = false;
                 for (int q : pick) if (q == v) dup = true; } while (dup);
            pick[i] = v;
        }
        rr(c, 3, 49.6f, 94, 6.2f, 0xCC1E1B4B);
        StringBuilder sb = new StringBuilder("📅 Défis du jour (session) :  ");
        for (int i = 0; i < 3; i++) {
            String[] ch = pool[pick[i]];
            boolean done = ch[1].equals(ch[2]);
            sb.append(done ? "✓ " : "• ").append(ch[0]).append(" ")
              .append(ch[1]).append("/").append(ch[2]);
            if (i < 2) sb.append("    ");
        }
        text(c, fit(sb.toString(), 92, 2.8f), 50, 53.8f, 2.8f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        if (!sessHistory47.isEmpty())
            text(c, fit("Derniers : " + String.join("  •  ", sessHistory47), 92, 2.3f),
                    50, 48.9f, 2.3f, 0xFFB9F6CA, Paint.Align.CENTER, false);
    }

    private void drawFinish(Canvas c) {
        rr(c, 24, 16, 52, 37, 0xF217082E);
        myAvatar48(c, 50, 27, 13, false);
        text(c, won ? "🏆 RÉUSSI !" : "💫 TERMINÉ", 50, 35.5f, 5f,
                won ? 0xFFFFE58A : Color.WHITE, Paint.Align.CENTER, true);
        text(c, "Score " + finalScore47() + (difficulty47 != 1
                        ? " (" + difficultyName47() + " x" + scoreFactor47() + ")" : "")
                        + " • récompense ajoutée à ton royaume",
                50, 39.8f, 3.0f, 0xFF86EFAC, Paint.Align.CENTER, false);
        text(c, recordBeaten47() ? "🏅 NOUVEAU RECORD ! (ancien : " + bestAtStart47 + ")"
                        : bestAtStart47 > 0 ? "🏅 Record à battre : " + bestAtStart47
                        : "🏅 Premier record posé !",
                50, 43.2f, 3.0f, 0xFFFFD54F, Paint.Align.CENTER, true);
        btn(c, 27, 44.5f, 21, 7, "🔁 Rejouer", 0xFF2E7D32,
                () -> reset(System.currentTimeMillis()));
        btn(c, 52, 44.5f, 21, 7, "🎮 Jeux", 0xFF6D28D9,
                () -> { screen = "hub"; finished = false; });
    }

    // ------------------------------------------------------------ init/tick
    private void initGame() {
        switch (screen) {
            case "td32": gold = 170; hp = maxHp = 10; wave = 0; sel = 0; break;
            case "campagne32": stage = 1; hp = maxHp = 300; energy = 30; energyF = 30; spawnCampagne(); break;
            case "boss32": timer = 90; hp = maxHp = 400; energy = 40; energyF = 40;
                ents.add(new float[]{72, 32, 6000, 6000, 99, 0, 0}); break;
            case "capture32": fx = 18; fy = 38; tx = fx; ty = fy;
                ents.add(new float[]{70, 30, 100, 100, 5, 0, 0}); energy = 5; break;
            case "village_social32": count = 0; sel = 0; newRequest(); break;
            case "village_vivant32": timer = 75; gold = 0; count = 6;
                for (int i = 0; i < 6; i++) { grid[i] = 1; ftimers[i] = 2 + rng.nextInt(5); } break;
            case "mmo32": fx = 14; fy = 44; tx = fx; ty = fy; count = 0; break;
            case "guilde32": sel = 0; energy = 100; hp = maxHp = 500;
                for (int i = 0; i < 6; i++) grid[i] = 300 + i * 220; break;
            case "cuisine32": stage = 1; newRecipe(); break;
            case "mine32": energy = 20;
                for (int i = 0; i < 24; i++) grid[i] = rng.nextInt(100) < 30 ? 2
                        : rng.nextInt(100) < 18 ? 3 : 1; break;
            case "labyrinthe32": initMaze(); break;
            case "expedition32": stage = 0; hp = maxHp = 100; gold = 30; break;
            case "roguelike32": stage = 1; hp = maxHp = 120; energy = 2; sel = -1; break;
            case "peche32": count = 0; phase = 0; break;
            case "quiz32": count = 0; streak = 0; newQuiz(); break;
            case "alchimie32":
                for (int i = 0; i < 16; i++) grid[i] = rng.nextInt(100) < 55 ? 1 + rng.nextInt(3) : 0;
                break;
            case "agriculture32": gold = 60; sel = 0; break;
            case "clicker32": stage = 1; gold = 0; energy = 1; count = 0; spawnClicker(); break;
            case "memoire32": initMemory(); break;
            case "portes32": stage = 1; hp = maxHp = 3; newDoor(); break;
            case "rythme32": count = 0; streak = 0; timer = 45; break;
            case "geo32": count = 0; streak = 0; newGeo(); break;
            case "course32": fx = 14; fy = 1; hp = maxHp = 3; timer = 0; break;
            case "deck32": hp = maxHp = 60; energy = 3; count = 120; newHand(); break;
            case "autobattler32": stage = 0; newDraft(); break;
            case "survie32": stage = 1; hp = maxHp = 100; gold = 0; phase = 0; break;
            case "construction32": gold = 300; sel = 0; break;
            case "histoire32": stage = 0; grid[0] = 50; grid[1] = 50; grid[2] = 50; break;
            case "tycoon32": gold = 0; count = 0; newCustomers(); break;
            default: break;
        }
    }

    private void tick(long now) {
        if ("hub".equals(screen) || finished || paused47 || help47) { lastTick = now; return; }
        if (lastTick == 0) { lastTick = now; return; }
        float rawDt47 = Math.min(0.05f, Math.max(0f, (now - lastTick) / 1000f));
        lastTick = now;
        if (rawDt47 <= 0) return;
        // 47 difficulté centrale : vitesse de jeu (ents, spawns, cooldowns,
        // avatar, notes, course…) ; minuteurs en durée réelle séparée.
        float dt = rawDt47 * speedFactor47();
        elapsed += dt;
        if (timer > 0) {
            timer -= rawDt47 / timerFactor47();
            if (timer <= 0) { timer = 0; onTimerEnd(); }
        }
        for (int i = 0; i < cd.length; i++) cd[i] = Math.max(0f, cd[i] - dt);
        switch (screen) {
            case "td32": tickTd(dt); break;
            case "campagne32": tickCampagne(dt); break;
            case "boss32": tickBoss(dt); break;
            case "capture32": tickCapture(dt); break;
            case "village_vivant32":
                for (int i = 0; i < 6; i++) ftimers[i] = Math.max(0f, ftimers[i] - dt);
                break;
            case "mmo32": moveAvatar(dt, sel == 1 ? 26f : 15f); break;
            case "guilde32": tickGuilde(dt); break;
            case "agriculture32":
                for (int i = 0; i < 8; i++) if (grid[i] == 1 || grid[i] == 2) {
                    ftimers[i] += dt * (grid[i] == 2 ? 2f : 1f);
                    if (ftimers[i] >= 4f) { grid[i] = 4; ftimers[i] = 0f; }
                }
                break;
            case "rythme32": tickRythme(dt); break;
            case "course32": tickCourse(dt); break;
            case "survie32": tickSurvie(dt); break;
            case "tycoon32": tickTycoon(dt); break;
            case "clicker32":
                if (count2 > 0) { // auto-dégâts achetés
                    ents.get(0)[2] -= count2 * dt * 2;
                    if (ents.get(0)[2] <= 0) killClicker();
                }
                break;
            default: break;
        }
    }
    private void onTimerEnd() {
        switch (screen) {
            case "boss32": finish(false); break;
            case "village_vivant32": finish(gold >= 300); break;
            case "cuisine32": finish(score >= 600); break;
            case "rythme32": finish(score >= 800); break;
            case "clicker32": // boss minute non vaincu : on repart au monstre précédent
                say("⏱ Boss trop fort pour l'instant : améliore tes dégâts !");
                stage = Math.max(1, stage - 1); spawnClicker(); break;
            default: break;
        }
    }
    private void moveAvatar(float dt, float speed) {
        float dx = tx - fx, dy = ty - fy;
        float d = (float) Math.hypot(dx, dy);
        if (d > 0.4f) { float step = Math.min(d, speed * dt); fx += dx / d * step; fy += dy / d * step; }
    }

    private void drawGame(Canvas c, long now) {
        switch (screen) {
            case "td32": drawTd(c); break;
            case "campagne32": drawCampagne(c); break;
            case "boss32": drawBoss(c); break;
            case "capture32": drawCapture(c); break;
            case "village_social32": drawVillageSocial(c); break;
            case "village_vivant32": drawVillageVivant(c); break;
            case "mmo32": drawMmo(c); break;
            case "guilde32": drawGuilde(c); break;
            case "cuisine32": drawCuisine(c); break;
            case "mine32": drawMine(c); break;
            case "labyrinthe32": drawMaze(c); break;
            case "expedition32": drawExpedition(c); break;
            case "roguelike32": drawRoguelike(c); break;
            case "peche32": drawPeche(c, now); break;
            case "quiz32": drawQuiz(c); break;
            case "alchimie32": drawAlchimie(c); break;
            case "agriculture32": drawAgriculture(c); break;
            case "clicker32": drawClicker(c); break;
            case "memoire32": drawMemoire(c); break;
            case "portes32": drawPortes(c); break;
            case "rythme32": drawRythme(c); break;
            case "geo32": drawGeo(c); break;
            case "course32": drawCourse(c); break;
            case "deck32": drawDeck(c); break;
            case "autobattler32": drawAutobattler(c); break;
            case "survie32": drawSurvie(c); break;
            case "construction32": drawConstruction(c); break;
            case "histoire32": drawHistoire(c); break;
            case "tycoon32": drawTycoon(c); break;
            default: text(c, "Jeu en préparation…", 50, 34, 4, Color.WHITE,
                    Paint.Align.CENTER, true); break;
        }
        switch (screen) {
            case "td32": case "village_social32": case "village_vivant32":
            case "guilde32": case "cuisine32": case "mine32": case "quiz32":
            case "alchimie32": case "agriculture32": case "clicker32":
            case "portes32": case "rythme32": case "geo32": case "survie32":
            case "construction32": case "tycoon32":
                drawCompanion48(c); break;
            default: break;
        }
        float ly = 51.5f;
        for (String s : log) {
            text(c, fit("• " + s, 94, 2.5f), 3, ly, 2.5f, 0xFFB9F6CA,
                    Paint.Align.LEFT, false);
            ly += 3.4f;
        }
    }

    // ------------------------------------------------------------ Tower Defense
    private static final float[][] TD_PATH = {{0,32},{28,32},{28,18},{60,18},{60,44},{100,44}};
    private float distToPath(float x, float y) {
        float best = 999f;
        for (int i = 0; i + 1 < TD_PATH.length; i++) {
            float ax = TD_PATH[i][0], ay = TD_PATH[i][1], bx = TD_PATH[i + 1][0], by = TD_PATH[i + 1][1];
            float dx = bx - ax, dy = by - ay;
            float t = Math.max(0f, Math.min(1f, ((x - ax) * dx + (y - ay) * dy)
                    / Math.max(0.01f, dx * dx + dy * dy)));
            best = Math.min(best, (float) Math.hypot(x - (ax + t * dx), y - (ay + t * dy)));
        }
        return best;
    }
    private void tickTd(float dt) {
        // Apparition des vagues
        if (count > 0) {
            phase -= dt;
            if (phase <= 0) {
                phase = 0.9f; count--;
                float hpE = 60 + wave * 45 + (count % 5 == 0 ? wave * 60 : 0);
                ents.add(new float[]{0, 32, hpE, hpE, 10 + (wave + count) % 20, 0, 0});
            }
        }
        // Ennemis le long du chemin (extra = segment, cool = ralenti)
        for (int i = ents.size() - 1; i >= 0; i--) {
            float[] e = ents.get(i);
            if (e[4] < 10) continue; // tours
            int seg = (int) e[6];
            if (seg >= TD_PATH.length - 1) {
                ents.remove(i); hp--; say("💥 Un ennemi a percé ! Vies : " + hp);
                if (hp <= 0) finish(false);
                continue;
            }
            float gx = TD_PATH[seg + 1][0], gy = TD_PATH[seg + 1][1];
            float dx = gx - e[0], dy = gy - e[1], d = (float) Math.hypot(dx, dy);
            float sp = (5.5f + wave * 0.35f) * (e[5] > 0 ? 0.45f : 1f);
            e[5] = Math.max(0f, e[5] - dt);
            if (d < sp * dt) { e[0] = gx; e[1] = gy; e[6] = seg + 1; }
            else { e[0] += dx / d * sp * dt; e[1] += dy / d * sp * dt; }
        }
        // Tours : cible l'ennemi le plus avancé à portée
        for (float[] t : new ArrayList<>(ents)) {
            if (t[4] >= 10) continue;
            t[5] -= dt;
            if (t[5] > 0) continue;
            int kind = (int) t[4]; float range = kind == 0 ? 17 : kind == 1 ? 14 : 15;
            float[] best = null; float bestProg = -1;
            for (float[] e : ents) {
                if (e[4] < 10) continue;
                float d = (float) Math.hypot(e[0] - t[0], e[1] - t[1]);
                float prog = e[6] * 100 - d;
                if (d <= range && prog > bestProg) { bestProg = prog; best = e; }
            }
            if (best != null) {
                t[5] = kind == 0 ? 0.55f : kind == 1 ? 1.2f : 0.8f;
                float dmg = (kind == 0 ? 26 : kind == 1 ? 70 : 12) * (1 + 0.6f * (t[3] - 1));
                projs.add(new float[]{t[0], t[1] - 2, ents.indexOf(best), dmg, kind});
            }
        }
        for (int i = projs.size() - 1; i >= 0; i--) {
            float[] pr = projs.get(i);
            int ti = (int) pr[2];
            if (ti < 0 || ti >= ents.size()) { projs.remove(i); continue; }
            float[] e = ents.get(ti);
            float dx = e[0] - pr[0], dy = e[1] - pr[1], d = (float) Math.hypot(dx, dy);
            if (d < 1.6f) {
                projs.remove(i);
                if (pr[4] == 1) { // canon : dégâts de zone
                    for (float[] o : ents) if (o[4] >= 10
                            && Math.hypot(o[0] - e[0], o[1] - e[1]) < 7) o[2] -= pr[3];
                } else if (pr[4] == 2) { e[2] -= pr[3]; e[5] = 1.6f; }
                else e[2] -= pr[3];
            } else { pr[0] += dx / d * 42 * dt; pr[1] += dy / d * 42 * dt; }
        }
        for (int i = ents.size() - 1; i >= 0; i--) {
            float[] e = ents.get(i);
            if (e[4] >= 10 && e[2] <= 0) {
                ents.remove(i); gold += 9 + wave; score += 40 + wave * 10; count2++;
            }
        }
        boolean anyEnemy = false;
        for (float[] e : ents) if (e[4] >= 10) anyEnemy = true;
        if (wave > 0 && count == 0 && !anyEnemy && !finished) {
            if (wave >= 5) { score += hp * 60; finish(true); }
            else say("✅ Vague " + wave + " repoussée ! Prépare la suivante.");
            wave = -wave; // en attente du bouton vague suivante (valeur absolue = vague finie)
        }
    }
    private void drawTd(Canvas c) {
        rr(c, 2, 14, 96, 36, 0xFF1B4332);
        for (int i = 0; i + 1 < TD_PATH.length; i++)
            line(c, TD_PATH[i][0], TD_PATH[i][1], TD_PATH[i + 1][0], TD_PATH[i + 1][1],
                    0xFFD7B98A, 3.2f);
        building(c, 0, 96, 40, 9);
        text(c, "🏰", 3.5f, 29, 4, Color.WHITE, Paint.Align.CENTER, true);
        for (float[] e : ents) {
            if (e[4] < 10) {
                building(c, (int) e[4] + 2, e[0], e[1], 7.5f);
                text(c, "Niv." + (int) e[3], e[0], e[1] + 5.6f, 2.2f,
                        0xFFFFE58A, Paint.Align.CENTER, true);
            } else {
                pet(c, (int) e[4], e[0], e[1], 6.5f, true);
                bar(c, e[0] - 3, e[1] - 4.6f, 6, 1.1f, e[2] / e[3], 0xFFDC2626);
            }
        }
        for (float[] pr : projs) circle(c, pr[0], pr[1], 0.55f,
                pr[4] == 1 ? 0xFFFF7043 : pr[4] == 2 ? 0xFF4FC3F7 : 0xFFFFD54F);
        int waveShown = Math.abs(wave);
        text(c, "❤️ Vies " + hp + " • 🪙 " + gold + " • Vague " + waveShown + "/5"
                + " • Ennemis restants " + count, 3, 52.5f, 3.1f,
                Color.WHITE, Paint.Align.LEFT, true);
        String[] towers = {"🏹 Archère 50🪙", "💣 Canon zone 90🪙", "❄️ Gel 70🪙"};
        int[] costs = {50, 90, 70};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            btn(c, 3 + i * 24f, 54, 22.5f, 7, towers[i],
                    sel == i ? 0xFFAD1457 : 0xFF263238, () -> sel = k);
        }
        boolean waiting = wave <= 0;
        btn(c, 76, 54, 21, 7, waiting ? "🌊 Vague " + (waveShown + 1) : "🌊 En cours…",
                waiting ? 0xFFB91C1C : 0xFF37474F, () -> {
                    if (wave > 0) return;
                    wave = Math.abs(wave) + 1;
                    count = 5 + wave * 3; phase = 0f;
                    say("🌊 Vague " + wave + " : " + count + " ennemis !");
                });
        hot(2, 14, 96, 36, () -> {
            float x = lastTouchX, y = lastTouchY;
            // Toucher une tour existante : amélioration.
            for (float[] t : ents) if (t[4] < 10
                    && Math.hypot(t[0] - x, t[1] - y) < 4.5f) {
                if (gold >= 45) { gold -= 45; t[3]++; say("⬆️ Tour niveau " + (int) t[3]); }
                else say("Il faut 45🪙 pour améliorer cette tour");
                return;
            }
            int cost = sel == 0 ? 50 : sel == 1 ? 90 : 70;
            if (distToPath(x, y) < 4.2f) { say("Pas sur le chemin : pose la tour à côté"); return; }
            if (gold < cost) { say("Il faut " + cost + "🪙 pour cette tour"); return; }
            gold -= cost;
            ents.add(new float[]{x, y, 1, 1, sel, 0, 0});
            say("🏹 Tour posée ! Touche-la pour l'améliorer (45🪙)");
        });
    }
    private float lastTouchX = -1, lastTouchY = -1;

    // ------------------------------------------------------------ Campagne idle
    private void spawnCampagne() {
        ents.clear();
        int n = stage >= 5 ? 1 : 3;
        for (int i = 0; i < n; i++) {
            float ehp = stage >= 5 ? 2600 : 260 + stage * 190;
            ents.add(new float[]{68 + (i % 2) * 14, 24 + i * 11, ehp, ehp,
                    14 + stage * 3 + i * 5, 0, 0});
        }
    }
    private void tickCampagne(float dt) {
        energyF = Math.min(100f, energyF + dt * 8f); energy = (int) energyF;
        float dps = (55 + stage * 8) * (sel == 1 ? 2f : 1f);
        for (float[] e : ents) e[2] -= dps * dt;
        float enemyDps = 0;
        for (float[] e : ents) if (e[2] > 0) enemyDps += (4 + stage * 2.2f) * (sel == 1 ? 1.6f : 1f);
        dmgAcc += enemyDps * dt;
        if (dmgAcc >= 1f) { hp -= (int) dmgAcc; dmgAcc -= (int) dmgAcc; }
        ents.removeIf(e -> e[2] <= 0);
        if (hp <= 0) { hp = 0; finish(false); return; }
        if (ents.isEmpty()) {
            score += 220 + stage * 60;
            if (stage >= 5) { score += hp; finish(true); }
            else { stage++; hp = Math.min(maxHp, hp + 70); spawnCampagne();
                say("⭐ Stage " + stage + (stage >= 5 ? " : BOSS !" : "")); }
        }
    }
    private void drawCampagne(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1A2E4A);
        for (int i = 0; i < 3; i++)
            myPet48(c, i, 16 + (i % 2) * 9, 24 + i * 10, 11, false, true);
        for (float[] e : ents) {
            pet(c, (int) e[4], e[0], e[1], stage >= 5 ? 20 : 11, true);
            bar(c, e[0] - 6, e[1] - 8, 12, 1.4f, e[2] / e[3], 0xFFDC2626);
        }
        text(c, "Stage " + stage + "/5 • ❤️ Équipe " + hp + "/" + maxHp
                + " • ⚡ Énergie " + energy + "/100", 3, 51.5f, 3.1f,
                Color.WHITE, Paint.Align.LEFT, true);
        btn(c, 3, 54, 22, 7, cd[0] > 0 ? "⚡ Foudre " + (int) Math.ceil(cd[0]) + "s" : "⚡ Foudre",
                0xFF6D28D9, () -> { if (cd[0] > 0) return; cd[0] = 6;
                    for (float[] e : ents) e[2] -= 240; score += 60; say("⚡ Foudre sur tous les ennemis !"); });
        btn(c, 27, 54, 22, 7, cd[1] > 0 ? "💚 Soin " + (int) Math.ceil(cd[1]) + "s" : "💚 Soin équipe",
                0xFF2E7D32, () -> { if (cd[1] > 0) return; cd[1] = 9;
                    hp = Math.min(maxHp, hp + 80); say("💚 Équipe soignée +80"); });
        btn(c, 51, 54, 22, 7, "🔥 Ultime (100⚡)", energy >= 100 ? 0xFFB91C1C : 0xFF37474F,
                () -> { if (energy < 100) { say("Ultime : il faut 100⚡ (tu as " + energy + ")"); return; }
                    energy = 0; energyF = 0; for (float[] e : ents) e[2] -= 750; score += 150;
                    say("🔥 ULTIME ! Énormes dégâts de zone"); });
        btn(c, 75, 54, 22, 7, "⏩ Vitesse x2", sel == 1 ? 0xFFAD1457 : 0xFF263238,
                () -> { sel = sel == 1 ? 0 : 1; say(sel == 1 ? "Vitesse x2 (dégâts doublés, risques aussi)" : "Vitesse normale"); });
    }

    // ------------------------------------------------------------ Boss vagues
    private void tickBoss(float dt) {
        if (ents.isEmpty()) return;
        energyF = Math.min(100f, energyF + dt * 7f); energy = (int) energyF;
        float[] boss = ents.get(0);
        boss[2] -= (70 + count * 4) * dt;
        phase -= dt;
        if (phase <= 0 && boss[2] > 0) {
            phase = 7f; wave++;
            for (int i = 0; i < 2; i++) {
                float ahp = 220 + wave * 60;
                ents.add(new float[]{52 + i * 10, 18 + (wave % 3) * 12, ahp, ahp,
                        20 + wave * 2 + i * 7, 0, 1});
            }
            say("🌊 Vague " + wave + " d'ajouts !");
        }
        float dmg = 0;
        for (int i = 1; i < ents.size(); i++) if (ents.get(i)[2] > 0) dmg += 5 + wave;
        if (boss[2] < boss[3] * 0.3f) dmg += 9; // enrage
        dmgAcc += dmg * dt;
        if (dmgAcc >= 1f) { hp -= (int) dmgAcc; dmgAcc -= (int) dmgAcc; }
        for (int i = ents.size() - 1; i >= 1; i--)
            if (ents.get(i)[2] <= 0) { ents.remove(i); score += 120; }
        if (boss[2] <= 0) { score += 1500 + (int) timer * 8; finish(true); }
        else if (hp <= 0) { hp = 0; finish(false); }
    }
    private void drawBoss(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF2A0A2E);
        for (int i = 0; i < 3; i++) myPet48(c, i, 13 + (i % 2) * 8, 25 + i * 9, 10, false, true);
        if (!ents.isEmpty()) {
            float[] boss = ents.get(0);
            pet(c, 19, boss[0], boss[1], 24, true);
            bar(c, 52, 15.5f, 44, 2.6f, boss[2] / boss[3], 0xFFDC2626);
            text(c, "👹 BOSS " + Math.max(0, (int) boss[2]) + " PV"
                    + (boss[2] < boss[3] * 0.3f ? " • ENRAGÉ !" : ""),
                    74, 20.5f, 3.0f, Color.WHITE, Paint.Align.CENTER, true);
        }
        for (int i = 1; i < ents.size(); i++) {
            float[] e = ents.get(i);
            pet(c, (int) e[4], e[0], e[1], 8, true);
            bar(c, e[0] - 4, e[1] - 5.5f, 8, 1.1f, e[2] / e[3], 0xFFEF6C00);
        }
        text(c, "❤️ Équipe " + hp + "/" + maxHp + " • ⚡ " + energy
                + " • Dégâts classés (simulé) : Toi " + score + " • Lina "
                + (score * 3 / 4) + " • Milo " + (score / 2), 3, 51.5f, 2.9f,
                Color.WHITE, Paint.Align.LEFT, true);
        btn(c, 3, 54, 22, 7, cd[0] > 0 ? "💥 Frappe " + (int) Math.ceil(cd[0]) + "s" : "💥 Frappe boss",
                0xFFB91C1C, () -> { if (cd[0] > 0 || ents.isEmpty()) return; cd[0] = 4;
                    ents.get(0)[2] -= 420; score += 180; say("💥 Frappe directe sur le boss !"); });
        btn(c, 27, 54, 22, 7, cd[1] > 0 ? "🌊 Zone " + (int) Math.ceil(cd[1]) + "s" : "🌊 Zone ajouts",
                0xFF6D28D9, () -> { if (cd[1] > 0) return; cd[1] = 7;
                    for (int i = 1; i < ents.size(); i++) ents.get(i)[2] -= 320;
                    score += 90; say("🌊 Attaque de zone sur les ajouts"); });
        btn(c, 51, 54, 22, 7, cd[2] > 0 ? "💚 Soin " + (int) Math.ceil(cd[2]) + "s" : "💚 Soin",
                0xFF2E7D32, () -> { if (cd[2] > 0) return; cd[2] = 10;
                    hp = Math.min(maxHp, hp + 90); say("💚 Équipe soignée"); });
        btn(c, 75, 54, 22, 7, "🔥 Ultime (100⚡)", energy >= 100 ? 0xFFEF6C00 : 0xFF37474F,
                () -> { if (energy < 100 || ents.isEmpty()) { say("Ultime : 100⚡ requis"); return; }
                    energy = 0; energyF = 0; ents.get(0)[2] -= 1100; score += 400; say("🔥 ULTIME sur le boss !"); });
    }

    // ------------------------------------------------------------ Capture
    private void tickCapture(float dt) {
        moveAvatar(dt, 17f);
        if (!ents.isEmpty()) {
            float[] w = ents.get(0);
            phase += dt;
            w[0] += (float) Math.sin(phase * 0.7f) * dt * 5f;
            w[1] += (float) Math.cos(phase * 0.53f) * dt * 3.5f;
            w[0] = Math.max(45f, Math.min(94f, w[0]));
            w[1] = Math.max(19f, Math.min(45f, w[1]));
        }
        if (sel == 1) { // jauge de capture qui oscille
            count2 = (int) (50 + 50 * Math.sin(elapsed * 3.2f));
        }
    }
    private void drawCapture(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF14532D);
        for (int i = 0; i < 10; i++) text(c, "🌿", 6 + i * 10, 20 + (i % 3) * 11, 4,
                Color.WHITE, Paint.Align.CENTER, false);
        hot(2, 14, 96, 34, () -> { tx = lastTouchX; ty = lastTouchY; });
        myAvatar48(c, fx, fy, 10, tx < fx);
        if (!ents.isEmpty()) {
            float[] w = ents.get(0);
            pet(c, (int) w[4], w[0], w[1], 12, true);
            bar(c, w[0] - 7, w[1] - 8.5f, 14, 1.6f, w[2] / w[3], 0xFF22C55E);
            text(c, "Pet sauvage • " + (int) w[2] + " PV", w[0], w[1] + 9, 2.6f,
                    0xFFFFE58A, Paint.Align.CENTER, true);
            float d = (float) Math.hypot(w[0] - fx, w[1] - fy);
            text(c, d < 16 ? "✅ À portée : affaiblis puis capture !"
                    : "Approche-toi : touche le sol pour te déplacer (" + (int) d + " pas)",
                    50, 51.5f, 3.0f, Color.WHITE, Paint.Align.CENTER, true);
        }
        if (sel == 1) {
            rr(c, 20, 44, 60, 4.5f, 0xFF263238);
            rr(c, 42, 44, 16, 4.5f, 0xFF22C55E);
            rr(c, 47, 44, 6, 4.5f, 0xFFFFD54F);
            circle(c, 20 + count2 * 0.6f, 46.2f, 1.8f, Color.WHITE);
            text(c, "Touche CAPTURER dans la zone dorée !", 50, 43, 2.8f,
                    0xFFFFE58A, Paint.Align.CENTER, true);
        }
        btn(c, 3, 54, 30, 7, "⚔️ Affaiblir (-18 PV)", 0xFFB91C1C, () -> {
            if (ents.isEmpty()) return;
            float[] w = ents.get(0);
            if (Math.hypot(w[0] - fx, w[1] - fy) >= 16) { say("Trop loin : approche-toi d'abord"); return; }
            w[2] -= 18; score += 40;
            if (w[2] <= 0) { say("💫 Trop fort : le pet s'est enfui…"); finish(false); }
            else say("⚔️ Il reste " + (int) w[2] + " PV : capture plus facile !");
        });
        btn(c, 35, 54, 30, 7, sel == 1 ? "🎯 CAPTURER !" : "🔮 Lancer l'orbe (" + energy + ")",
                0xFF6D28D9, () -> {
                    if (ents.isEmpty()) return;
                    float[] w = ents.get(0);
                    if (sel == 0) {
                        if (Math.hypot(w[0] - fx, w[1] - fy) >= 16) { say("Trop loin pour lancer l'orbe"); return; }
                        if (energy <= 0) { finish(false); return; }
                        energy--; sel = 1; say("🎯 Vise la zone dorée !");
                    } else {
                        sel = 0;
                        int timing = Math.abs(count2 - 50);
                        int chance = (int) (95 - w[2] * 0.55f - timing * 0.7f);
                        if (chance >= 55 || (timing <= 6 && w[2] <= 70)) {
                            score += 500 + (100 - (int) w[2]) * 4 + Math.max(0, 200 - timing * 6);
                            say("✨ Capture réussie !");
                            finish(true);
                        } else if (energy <= 0) { say("Plus d'orbes : le pet s'enfuit"); finish(false); }
                        else say("💨 Il se libère ! Affaiblis-le encore (" + energy + " orbes)");
                    }
                });
        btn(c, 67, 54, 30, 7, "🍖 Appâter (calme)", 0xFF2E7D32, () -> {
            if (ents.isEmpty()) return;
            ents.get(0)[2] = Math.min(100, ents.get(0)[2] + 10); score += 25;
            say("🍖 Le pet se calme et s'approche");
            tx = ents.get(0)[0] - 10; ty = ents.get(0)[1];
        });
    }

    // ------------------------------------------------------------ Village social
    private static final String[] SOCIAL_NAMES = {"Lina","Milo","Sana","Theo"};
    private static final String[] SOCIAL_REQ = {"❤️ un like","📖 un mot au livre d'or",
            "🎁 un cadeau","👀 une visite"};
    private void newRequest() { count2 = rng.nextInt(4); sel2 = rng.nextInt(4); }
    private void socialAct(int action) {
        if (action == count2 && sel == sel2) {
            count++; score += 150; say("✅ " + SOCIAL_NAMES[sel] + " est ravie ! Demandes " + count + "/8");
            if (count >= 8) { finish(true); return; }
            newRequest();
        } else {
            score += 30;
            say("Merci ! Mais " + SOCIAL_NAMES[sel2] + " attend " + SOCIAL_REQ[count2]);
        }
    }
    private void drawVillageSocial(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1E3A5F);
        text(c, "📬 Demande : " + SOCIAL_NAMES[sel2] + " veut " + SOCIAL_REQ[count2]
                + " • Réussies " + count + "/8", 50, 18.5f, 3.2f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 4; i++) {
            float x = 6 + i * 24f;
            rr(c, x, 21, 21, 22, sel == i ? 0xFF4A148C : 0xFF17082E);
            building(c, i * 3, x + 10.5f, 30, 13);
            pet(c, i * 8 + 3, x + 10.5f, 39, 8, false);
            text(c, SOCIAL_NAMES[i] + " (simulée)", x + 10.5f, 45.5f, 2.6f,
                    Color.WHITE, Paint.Align.CENTER, true);
            final int idx = i;
            hot(x, 21, 21, 22, () -> sel = idx);
        }
        text(c, "Maison choisie : " + SOCIAL_NAMES[sel], 3, 51.5f, 3.0f,
                Color.WHITE, Paint.Align.LEFT, true);
        String[] acts = {"👀 Visiter","❤️ J'aime","📖 Livre d'or","🎁 Cadeau"};
        for (int i = 0; i < 4; i++) {
            final int a = i;
            btn(c, 3 + i * 24f, 54, 22.5f, 7, acts[i], 0xFF6D28D9, () -> socialAct(a));
        }
    }

    // ------------------------------------------------------------ Village vivant
    private static final String[] JOBS = {"🌾 Ferme","🪓 Forêt","⛏️ Mine","🔨 Atelier","🛍️ Marché","🍳 Cuisine"};
    private void drawVillageVivant(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF23402A);
        text(c, "Collecte " + gold + "/300 ressources • Villageois libres : " + count
                + " • Touche un bâtiment : +1 travailleur, touche quand prêt : collecte",
                50, 18.5f, 2.9f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 6; i++) {
            float x = 5 + (i % 3) * 32f, y = 21 + (i / 3) * 14f;
            boolean ready = ftimers[i] <= 0 && grid[i] > 0;
            rr(c, x, y, 29, 12.5f, ready ? 0xFF2E7D32 : 0xFF17082E);
            building(c, i * 2, x + 6, y + 6, 10);
            text(c, JOBS[i], x + 12, y + 5, 3.0f, Color.WHITE, Paint.Align.LEFT, true);
            text(c, "👥 " + grid[i] + (ready ? " • 🎁 PRÊT !" : " • prêt dans "
                    + Math.max(1, (int) Math.ceil(ftimers[i])) + "s"), x + 12, y + 9.5f, 2.6f,
                    ready ? 0xFFB9F6CA : 0xFFD8B4FE, Paint.Align.LEFT, false);
            final int idx = i;
            hot(x, y, 29, 12.5f, () -> {
                if (ftimers[idx] <= 0 && grid[idx] > 0) {
                    int gain = 18 + grid[idx] * 16;
                    gold += gain; score += gain * 2;
                    ftimers[idx] = 8 - grid[idx] * 1.2f;
                    say("🎁 " + JOBS[idx] + " : +" + gain + " ressources");
                    if (gold >= 300) finish(true);
                } else if (count > 0 && grid[idx] < 3) {
                    grid[idx]++; count--; say("👥 Travailleur assigné à " + JOBS[idx]);
                } else if (grid[idx] > 1) {
                    grid[idx]--; count++; say("👥 Travailleur libéré de " + JOBS[idx]);
                }
            });
        }
        text(c, "Bonheur du village : " + Math.min(100, 45 + gold / 6) + "% • Les métiers produisent plus vite avec plus de travailleurs",
                50, 51.5f, 2.9f, Color.WHITE, Paint.Align.CENTER, false);
        btn(c, 35, 54, 30, 7, "🎉 Fête du village (+bonheur)", 0xFFAD1457, () -> {
            if (cd[0] > 0) { say("Fête déjà en cours"); return; }
            cd[0] = 15; gold += 25; score += 80; say("🎉 Fête ! +25 ressources, tout le monde danse");
            if (gold >= 300) finish(true);
        });
    }

    // ------------------------------------------------------------ MMO simulé
    private static final float[][] MMO_STARS = {{30,24},{55,38},{76,22},{44,46},{86,42}};
    private void drawMmo(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF123524);
        hot(2, 14, 96, 34, () -> { tx = lastTouchX; ty = lastTouchY; });
        building(c, 4, 88, 20, 11);
        text(c, "🌀 Portail", 88, 27.5f, 2.6f, 0xFF67E8F9, Paint.Align.CENTER, true);
        building(c, 1, 12, 20, 10);
        text(c, "Ancienne", 12, 27, 2.6f, Color.WHITE, Paint.Align.CENTER, true);
        for (int i = 0; i < MMO_STARS.length; i++) {
            if ((grid[0] & (1 << i)) != 0) continue;
            text(c, "⭐", MMO_STARS[i][0], MMO_STARS[i][1], 4.5f,
                    0xFFFFD54F, Paint.Align.CENTER, true);
            if (Math.hypot(fx - MMO_STARS[i][0], fy - MMO_STARS[i][1]) < 5) {
                grid[0] |= (1 << i); count++; score += 150;
                say("⭐ Étoile de quête " + count + "/5");
            }
        }
        myAvatar48(c, fx, fy, sel == 1 ? 13 : 10, tx < fx);
        if (sel == 1) text(c, "🐉 monture", fx, fy - 8.5f, 2.6f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        String[] chat = {"Aria (simulée) : on farme le boss ?",
                "Ranger (simulé) : j'arrive au portail !",
                "Système : événement dans 10 min"};
        text(c, "💬 " + chat[Math.floorMod(count2, 3)] + " • Étoiles " + count + "/5",
                3, 51.5f, 3.0f, Color.WHITE, Paint.Align.LEFT, false);
        btn(c, 3, 54, 22, 7, "💬 Parler", 0xFF312E81, () -> {
            count2++; score += 30;
            if (Math.hypot(fx - 12, fy - 20) < 12) say("Ancienne : « Ramasse 5 étoiles puis le portail ! »");
            else say("💬 Chat simulé hors ligne");
        });
        btn(c, 27, 54, 22, 7, sel == 1 ? "🐉 Monture ON" : "🐉 Monture", 0xFFEF6C00,
                () -> { sel = sel == 1 ? 0 : 1; say(sel == 1 ? "🐉 Monture active : plus rapide" : "Monture rangée"); });
        btn(c, 51, 54, 22, 7, "📜 Quête", 0xFFAD1457, () -> {
            tx = MMO_STARS[Math.min(4, count)][0]; ty = MMO_STARS[Math.min(4, count)][1];
            say("📜 Direction la prochaine étoile !");
        });
        btn(c, 75, 54, 22, 7, "🌀 Portail", 0xFF6D28D9, () -> {
            if (count < 5) { say("Portail verrouillé : " + count + "/5 étoiles"); return; }
            if (Math.hypot(fx - 88, fy - 20) > 13) { tx = 88; ty = 22; say("🌀 En route vers le portail…"); }
            else { score += 400; finish(true); }
        });
    }

    // ------------------------------------------------------------ Guilde & guerre
    private void tickGuilde(float dt) {
        if (sel2 != 1) return;
        dmgAcc += dt * (38 + energy / 4f);
        if (dmgAcc >= 1f) { grid[sel] -= (int) dmgAcc; dmgAcc -= (int) dmgAcc; }
        phase += dt * (6 + sel * 2);
        if (phase >= 1f) { hp -= (int) phase; phase -= (int) phase; }
        if (grid[sel] <= 0) {
            sel2 = 0; count++; score += 350 + sel * 120;
            say("⭐ Base " + (sel + 1) + " conquise ! " + count + "/6");
            if (count >= 6) finish(true);
        } else if (hp <= 0) { hp = 0; finish(count >= 3); }
    }
    private void drawGuilde(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF2A1A3E);
        for (int i = 0; i < 6; i++) {
            float x = 6 + (i % 3) * 32f, y = 17 + (i / 3) * 16f;
            rr(c, x, y, 29, 14.5f, grid[i] <= 0 ? 0xFF2E7D32 : sel == i ? 0xFF6A1B4D : 0xFF17082E);
            building(c, i * 2 + 1, x + 7, y + 7, 11);
            text(c, (grid[i] <= 0 ? "★ " : "☆ ") + "Base " + (i + 1), x + 14, y + 6,
                    3.1f, Color.WHITE, Paint.Align.LEFT, true);
            text(c, grid[i] <= 0 ? "Conquise !" : "PV " + grid[i] + " • butin "
                    + (200 + i * 150) + "🪙", x + 14, y + 10.5f, 2.6f,
                    0xFFFFE58A, Paint.Align.LEFT, false);
            final int idx = i;
            hot(x, y, 29, 14.5f, () -> { sel = idx;
                say("🔭 Scout base " + (idx + 1) + " : PV " + Math.max(0, grid[idx])
                        + ", défenses niveau " + (idx + 1) + " (simulé)"); });
        }
        text(c, "❤️ Armée " + hp + "/" + maxHp + " • 🤝 Contribution " + energy
                + " • Bases conquises " + count + "/6", 3, 51.5f, 3.1f,
                Color.WHITE, Paint.Align.LEFT, true);
        btn(c, 3, 54, 30, 7, "🤝 Contribuer (+puissance)", 0xFF2E7D32, () -> {
            energy += 25; score += 40; say("🤝 Contribution de guilde : puissance " + energy);
        });
        btn(c, 35, 54, 30, 7, sel2 == 1 ? "⚔️ Attaque en cours…" : "⚔️ Attaquer la base",
                sel2 == 1 ? 0xFF37474F : 0xFFB91C1C, () -> {
                    if (grid[sel] <= 0) { say("Base déjà conquise : choisis-en une autre"); return; }
                    sel2 = 1; say("⚔️ Tes pets de guilde attaquent la base " + (sel + 1) + " !");
                });
        btn(c, 67, 54, 30, 7, "🏆 Guerre de clan (carte)", 0xFF6D28D9,
                () -> { if (cb != null) cb.onAction("clan"); });
    }

    // ------------------------------------------------------------ Cuisine
    private static final String[] ING = {"🍎 Pomme","🥕 Carotte","🍄 Champignon",
            "🧀 Fromage","🍯 Miel","🌿 Herbe Leaf"};
    private void newRecipe() {
        int len = 3 + stage;
        for (int i = 0; i < len; i++) grid[i] = rng.nextInt(ING.length);
        grid[15] = len; count = 0; timer = 25;
    }
    private void drawCuisine(Canvas c) {
        rr(c, 2, 14, 96, 20, 0xFF3E2723);
        text(c, "Recette " + stage + "/3 — reproduis dans l'ordre :", 50, 19, 3.2f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        int len = grid[15];
        for (int i = 0; i < len; i++) {
            float x = 50 + (i - (len - 1) / 2f) * 15f;
            rr(c, x - 6.5f, 21, 13, 10, i < count ? 0xFF2E7D32 : 0xFF17082E);
            text(c, ING[grid[i]].substring(0, 2), x, 28.5f, 5f,
                    Color.WHITE, Paint.Align.CENTER, false);
        }
        text(c, "Étape " + Math.min(count + 1, len) + "/" + len + " • ⏱ " + (int) Math.ceil(timer) + "s",
                50, 38, 3.0f, Color.WHITE, Paint.Align.CENTER, true);
        for (int i = 0; i < ING.length; i++) {
            final int idx = i;
            btn(c, 3 + (i % 3) * 32f, 40 + (i / 3) * 10f, 30, 8.5f, ING[i], 0xFF6D4C41,
                    () -> {
                        if (grid[count] == idx) {
                            count++; score += 80;
                            if (count >= grid[15]) {
                                score += 250;
                                if (stage >= 3) { finish(true); }
                                else { stage++; newRecipe(); say("🍳 Plat réussi ! Recette " + stage); }
                            }
                        } else {
                            score = Math.max(0, score - 40); count = 0;
                            say("❌ Mauvais ingrédient : on recommence la recette");
                        }
                    });
        }
    }

    // ------------------------------------------------------------ Mine
    private void drawMine(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF263238);
        text(c, "⛏️ Coups de pioche restants : " + energy + " • Cristaux : " + count
                + " • Trouve 6 cristaux, évite les pièges", 50, 18.5f, 3.1f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 24; i++) {
            float x = 14 + (i % 6) * 12.5f, y = 21 + (i / 6) * 6.8f;
            boolean dug = grid2[i] == 1;
            rr(c, x, y, 11, 6, dug ? (grid[i] == 2 ? 0xFF00695C : grid[i] == 3 ? 0xFF7F1D1D : 0xFF37474F)
                    : 0xFF4E342E);
            text(c, dug ? (grid[i] == 2 ? "💎" : grid[i] == 3 ? "💣" : "·") : "🪨",
                    x + 5.5f, y + 4.4f, 3.6f, Color.WHITE, Paint.Align.CENTER, false);
            final int idx = i;
            hot(x, y, 11, 6, () -> {
                if (grid2[idx] == 1 || energy <= 0) return;
                grid2[idx] = 1; energy--;
                if (grid[idx] == 2) { count++; score += 180; say("💎 Cristal ! " + count + "/6"); }
                else if (grid[idx] == 3) { score = Math.max(0, score - 60); energy = Math.max(0, energy - 1);
                    say("💣 Piège ! -1 coup de pioche en plus"); }
                else { score += 20; say("🪨 Rien ici…"); }
                if (count >= 6) finish(true);
                else if (energy <= 0) finish(count >= 4);
            });
        }
        text(c, "Les cristaux brillent parfois près des pièges… à toi de choisir où creuser",
                50, 51.5f, 2.9f, Color.WHITE, Paint.Align.CENTER, false);
    }

    // ------------------------------------------------------------ Labyrinthe
    private static final String[] MAZE = {
        "#############",
        "#S....#.....#",
        "#.##..#..K..#",
        "#..#.....##.#",
        "#..####.....#",
        "#.....#..T..#",
        "#############"};
    private void initMaze() {
        for (int y = 0; y < 7; y++) for (int x = 0; x < 13; x++) {
            char ch = MAZE[y].charAt(x);
            grid[y * 13 + x] = ch == '#' ? 1 : ch == 'K' ? 2 : ch == 'T' ? 3 : 0;
            if (ch == 'S') { fx = x; fy = y; }
        }
        hp = maxHp = 3; count = 0; count2 = 0;
    }
    private void mazeMove(int dx, int dy) {
        int nx = (int) fx + dx, ny = (int) fy + dy;
        if (nx < 0 || ny < 0 || nx >= 13 || ny >= 7) return;
        int cell = grid[ny * 13 + nx];
        if (cell == 1) { say("🧱 Mur !"); return; }
        fx = nx; fy = ny; count2++;
        if (cell == 2) { grid[ny * 13 + nx] = 0; count = 1; score += 200; say("🗝️ Clé du trésor récupérée !"); }
        if ((nx * 7 + ny) % 11 == 5 && cell == 0) {
            hp--; say("🪤 Piège ! Vies : " + hp);
            if (hp <= 0) { finish(false); return; }
        }
        if (cell == 3) {
            if (count == 1) { score += Math.max(200, 900 - count2 * 12); finish(true); }
            else say("🔒 Coffre verrouillé : il faut la clé 🗝️");
        }
    }
    private void drawMaze(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1A237E);
        float cw = 6.4f, chh = 4.4f, oxm = 8.5f, oym = 16f;
        for (int y = 0; y < 7; y++) for (int x = 0; x < 13; x++) {
            int cell = grid[y * 13 + x];
            rr(c, oxm + x * cw, oym + y * chh, cw - 0.4f, chh - 0.4f,
                    cell == 1 ? 0xFF37474F : 0xFF283593);
            if (cell == 2) text(c, "🗝️", oxm + x * cw + cw / 2, oym + y * chh + 3.4f, 3.4f,
                    Color.WHITE, Paint.Align.CENTER, false);
            if (cell == 3) text(c, "🎁", oxm + x * cw + cw / 2, oym + y * chh + 3.4f, 3.4f,
                    Color.WHITE, Paint.Align.CENTER, false);
        }
        myPet48(c, 0, oxm + fx * cw + cw / 2, oym + fy * chh + chh / 2, 6, false, false);
        text(c, "❤️ " + hp + " • 🗝️ " + (count == 1 ? "oui" : "non") + " • Pas : " + count2,
                3, 51.5f, 3.1f, Color.WHITE, Paint.Align.LEFT, true);
        btn(c, 38, 54, 11, 7, "⬅️", 0xFF263238, () -> mazeMove(-1, 0));
        btn(c, 50.5f, 54, 11, 7, "⬆️", 0xFF263238, () -> mazeMove(0, -1));
        btn(c, 63, 54, 11, 7, "⬇️", 0xFF263238, () -> mazeMove(0, 1));
        btn(c, 75.5f, 54, 11, 7, "➡️", 0xFF263238, () -> mazeMove(1, 0));
    }

    // ------------------------------------------------------------ Expédition
    private static final String[][] EXP_NODES = {
        {"🌲 Forêt","🌊 Rivière","⛰️ Montagne"},
        {"🏕️ Camp","🦊 Renard guide","🌉 Pont fragile"},
        {"💎 Grotte","🌋 Volcan","🏝️ Lac secret"},
        {"👹 Troll","🧙 Sage","🐉 Nid de dragon"},
        {"🏰 Ruines","🌌 Portail","🎪 Marché nomade"},
        {"👑 Trésor final","🌟 Étoile Leaf","🏆 Autel ancien"}};
    private void drawExpedition(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF14401F);
        for (int s = 0; s < 6; s++) {
            float x = 8 + s * 15.5f;
            circle(c, x, 31, 2.2f, s < stage ? 0xFF22C55E : s == stage ? 0xFFFFD54F : 0xFF37474F);
            if (s < 5) line(c, x + 2.4f, 31, x + 13.1f, 31, 0xFF86EFAC, 0.5f);
            text(c, "" + (s + 1), x, 32.1f, 2.8f, 0xFF0B0618, Paint.Align.CENTER, true);
        }
        myAvatar48(c, 8 + stage * 15.5f, 24, 9, false);
        text(c, "Étape " + (stage + 1) + "/6 • ❤️ " + hp + " • 🍖 Provisions " + gold
                + " • Choisis ta route :", 50, 42, 3.2f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        if (stage < 6) for (int i = 0; i < 3; i++) {
            final int choice = i;
            btn(c, 3 + i * 32f, 45, 30, 8, EXP_NODES[stage][i], 0xFF2E7D32, () -> {
                int roll = (stage * 3 + choice * 7 + rng.nextInt(3)) % 4;
                if (roll == 0) { gold += 18; score += 140; say("🎁 " + EXP_NODES[stage][choice] + " : +18 provisions"); }
                else if (roll == 1) { hp -= 12; score += 90; say("⚠️ " + EXP_NODES[stage][choice] + " : -12 PV mais tu avances"); }
                else if (roll == 2) { score += 220; say("✨ " + EXP_NODES[stage][choice] + " : découverte rare !"); }
                else { gold -= 8; hp = Math.min(100, hp + 15); score += 110;
                    say("🏕️ " + EXP_NODES[stage][choice] + " : repos, +15 PV, -8 provisions"); }
                stage++;
                if (hp <= 0 || gold < 0) finish(false);
                else if (stage >= 6) { score += hp * 3 + gold * 4; finish(true); }
            });
        }
    }

    // ------------------------------------------------------------ Roguelike
    private void drawRoguelike(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1F1035);
        text(c, "Étage " + stage + "/10 • ❤️ " + hp + "/" + maxHp + " • 🧪 Potions " + energy
                + " • Reliques : " + count, 50, 18.5f, 3.2f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        if (sel == -2) { // draft de relique
            text(c, "✨ Choisis une relique (effet permanent de la partie) :", 50, 24, 3.4f,
                    Color.WHITE, Paint.Align.CENTER, true);
            String[] relics = {"🗡️ Lame +dégâts","🛡️ Égide +PV max","🍀 Trèfle +score"};
            for (int i = 0; i < 3; i++) {
                final int r = i;
                cardImg(c, i * 5 + 2, 19 + i * 31f, 33, 12);
                btn(c, 4 + i * 31f, 41, 29, 8, relics[i], 0xFF6D28D9, () -> {
                    count++;
                    if (r == 0) grid[0] += 25;
                    else if (r == 1) { maxHp += 30; hp += 30; }
                    else score += 300;
                    sel = -1; say("✨ Relique obtenue : " + relics[r]);
                });
            }
            return;
        }
        if (sel == 1) { // combat au tour par tour
            myAvatar48(c, 24, 33, 13, false);
            pet(c, 20 + stage, 74, 33, 15, true);
            bar(c, 62, 22, 24, 2.2f, grid[1] / (float) Math.max(1, grid[2]), 0xFFDC2626);
            text(c, (stage >= 10 ? "👹 BOSS FINAL" : "Monstre") + " PV " + grid[1]
                    + " • Il prépare : " + (grid[3] == 0 ? "⚔️ attaque" : "🔥 gros coup !"),
                    74, 27, 3.0f, Color.WHITE, Paint.Align.CENTER, true);
            btn(c, 3, 54, 22, 7, "⚔️ Attaquer", 0xFFB91C1C, () -> rogueTurn(0));
            btn(c, 27, 54, 22, 7, "🛡️ Défendre", 0xFF312E81, () -> rogueTurn(1));
            btn(c, 51, 54, 22, 7, "🧪 Potion (" + energy + ")", 0xFF2E7D32, () -> rogueTurn(2));
            btn(c, 75, 54, 22, 7, "🏃 Fuir (butin partiel)", 0xFF37474F,
                    () -> finish(score >= 500));
            return;
        }
        String[] rooms = {"⚔️ Combat","🎁 Trésor","🏕️ Repos"};
        String[] desc = {"Gagne score et or, risque des PV","Butin sûr, petit score",
                "Récupère des PV et une potion"};
        for (int i = 0; i < 3; i++) {
            float x = 4 + i * 31.5f;
            rr(c, x, 22, 29, 22, 0xFF17082E);
            cardImg(c, i * 4 + stage, x + 14.5f, 31, 13);
            text(c, fit(desc[i], 27, 2.6f), x + 14.5f, 41.5f, 2.6f,
                    0xFFD8B4FE, Paint.Align.CENTER, false);
            final int room = i;
            btn(c, x + 2, 44.5f, 25, 7, stage >= 10 ? "👹 BOSS" : rooms[i],
                    i == 0 ? 0xFFB91C1C : 0xFF2E7D32, () -> {
                        if (stage >= 10 || room == 0) {
                            grid[2] = stage >= 10 ? 420 : 90 + stage * 45;
                            grid[1] = grid[2]; grid[3] = rng.nextInt(2); sel = 1;
                            say(stage >= 10 ? "👹 BOSS FINAL !" : "⚔️ Combat étage " + stage);
                        } else if (room == 1) {
                            score += 180; gold += 60; rogueNextFloor();
                            say("🎁 Trésor : +60 or");
                        } else {
                            hp = Math.min(maxHp, hp + 35); energy++; score += 60;
                            rogueNextFloor(); say("🏕️ Repos : +35 PV, +1 potion");
                        }
                    });
        }
    }
    private void rogueNextFloor() {
        stage++;
        if (stage == 4 || stage == 7) sel = -2; // reliques aux étages 3 et 6 franchis
        if (stage > 10) finish(true);
    }
    private void rogueTurn(int action) {
        int dmg = 34 + grid[0] + rng.nextInt(18);
        if (action == 0) { grid[1] -= dmg; score += 50; }
        else if (action == 2) {
            if (energy <= 0) { say("Plus de potion !"); return; }
            energy--; hp = Math.min(maxHp, hp + 45); say("🧪 +45 PV");
        }
        if (grid[1] <= 0) {
            score += stage >= 10 ? 1200 : 260; gold += 50 + stage * 15; sel = -1;
            say(stage >= 10 ? "👹 Boss vaincu !" : "✅ Monstre vaincu, étage suivant");
            rogueNextFloor();
            return;
        }
        int enemyDmg = grid[3] == 0 ? 10 + stage * 2 : 22 + stage * 3;
        if (action == 1) enemyDmg /= 3;
        hp -= enemyDmg;
        grid[3] = rng.nextInt(2);
        say(action == 1 ? "🛡️ Coup bloqué : -" + enemyDmg + " PV"
                : "💥 Le monstre riposte : -" + enemyDmg + " PV");
        if (hp <= 0) { hp = 0; finish(false); }
    }

    // ------------------------------------------------------------ Pêche
    private void drawPeche(Canvas c, long now) {
        rr(c, 2, 14, 96, 30, 0xFF0D47A1);
        text(c, "🎣 Lancers " + count + "/8 • Poissons attrapés : " + count2
                + " • Vise la zone dorée", 50, 19, 3.2f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        myAvatar48(c, 24, 33, 13, false);
        text(c, "🌊🌊🌊", 70, 40, 6, Color.WHITE, Paint.Align.CENTER, false);
        int pos = (int) (50 + 50 * Math.sin(now / 620.0));
        rr(c, 15, 45, 70, 5, 0xFF263238);
        rr(c, 38, 45, 24, 5, 0xFF22C55E);
        rr(c, 46, 45, 8, 5, 0xFFFFD54F);
        circle(c, 15 + pos * 0.7f, 47.5f, 2f, Color.WHITE);
        btn(c, 32, 54, 36, 7, "🎣 LANCER !", 0xFF1565C0, () -> {
            int p2 = (int) (50 + 50 * Math.sin(System.currentTimeMillis() / 620.0));
            int timing = Math.abs(p2 - 50);
            count++;
            if (timing <= 6) { int cm = 65 + rng.nextInt(45); count2++; score += cm * 4;
                say("🐠 Poisson doré de " + cm + " cm !"); }
            else if (timing <= 18) { int cm = 25 + rng.nextInt(35); count2++; score += cm * 3;
                say("🐟 Poisson de " + cm + " cm"); }
            else say("💨 Raté : le poisson s'échappe");
            if (count >= 8) finish(count2 >= 5);
        });
    }

    // ------------------------------------------------------------ Quiz
    private static final String[][] QUIZ = {
        {"Capitale du Japon ?","Tokyo","Séoul","Pékin","0"},
        {"Combien font 7 x 8 ?","54","56","64","1"},
        {"Plus grand océan ?","Atlantique","Indien","Pacifique","2"},
        {"Pattes d'une araignée ?","6","8","10","1"},
        {"Planète rouge ?","Vénus","Mars","Jupiter","1"},
        {"Capitale de l'Italie ?","Madrid","Rome","Athènes","1"},
        {"Bleu + jaune = ?","Vert","Violet","Orange","0"},
        {"Animal le plus rapide ?","Lion","Guépard","Cheval","1"},
        {"Combien font 15 + 27 ?","42","32","52","0"},
        {"Organe qui pompe le sang ?","Foie","Poumon","Cœur","2"}};
    private void newQuiz() { sel = rng.nextInt(QUIZ.length); }
    private void drawQuiz(Canvas c) {
        rr(c, 8, 16, 84, 18, 0xFF1A237E);
        text(c, fit(QUIZ[sel][0], 80, 4.4f), 50, 27, 4.4f, Color.WHITE,
                Paint.Align.CENTER, true);
        text(c, "Question " + (count + 1) + "/8 • 🔥 Série " + streak,
                50, 38, 3.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 3; i++) {
            final int choice = i;
            btn(c, 6 + i * 30f, 43, 28, 9, QUIZ[sel][i + 1], 0xFF3949AB, () -> {
                count++;
                if (choice == Integer.parseInt(QUIZ[sel][4])) {
                    streak++; score += 150 + streak * 40; say("✅ Bonne réponse ! Série " + streak);
                } else { streak = 0; say("❌ C'était : " + QUIZ[sel][Integer.parseInt(QUIZ[sel][4]) + 1]); }
                if (count >= 8) finish(score >= 700);
                else newQuiz();
            });
        }
    }

    // ------------------------------------------------------------ Alchimie merge
    private static final String[] ALCH = {"","💧 Eau","🌱 Graine","🔥 Braise",
            "🌿 Plante","🌋 Lave","🌟 Étoile Leaf"};
    private void drawAlchimie(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF263238);
        text(c, "Fusionne deux ingrédients identiques • Objectif : 🌟 Étoile Leaf (niv.6)",
                50, 18.5f, 3.1f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 16; i++) {
            float x = 22 + (i % 4) * 14.5f, y = 21 + (i / 4) * 6.8f;
            rr(c, x, y, 13, 6, sel == i ? 0xFFAD1457 : grid[i] > 0 ? 0xFF4A148C : 0xFF37474F);
            text(c, grid[i] > 0 ? ALCH[grid[i]] : "·", x + 6.5f, y + 4.2f, 2.9f,
                    Color.WHITE, Paint.Align.CENTER, true);
            final int idx = i;
            hot(x, y, 13, 6, () -> {
                if (sel == -1) { if (grid[idx] > 0) sel = idx; return; }
                if (sel == idx) { sel = -1; return; }
                if (grid[idx] == grid[sel] && grid[idx] > 0) {
                    grid[idx]++; grid[sel] = 0; score += grid[idx] * 90;
                    say("⚗️ Fusion : " + ALCH[Math.min(6, grid[idx])] + " !");
                    if (grid[idx] >= 6) { finish(true); return; }
                    // Nouvel ingrédient dans une case libre
                    List<Integer> free = new ArrayList<>();
                    for (int k = 0; k < 16; k++) if (grid[k] == 0) free.add(k);
                    if (!free.isEmpty()) grid[free.get(rng.nextInt(free.size()))] = 1 + rng.nextInt(3);
                    else finish(score >= 600);
                } else if (grid[idx] == 0) {
                    grid[idx] = grid[sel]; grid[sel] = 0;
                } else say("Il faut deux ingrédients identiques pour fusionner");
                sel = -1;
            });
        }
        btn(c, 32, 54, 36, 7, "🧪 Nouvel ingrédient", 0xFF6D28D9, () -> {
            List<Integer> free = new ArrayList<>();
            for (int k = 0; k < 16; k++) if (grid[k] == 0) free.add(k);
            if (free.isEmpty()) { say("Plateau plein ! Fusionne pour libérer"); return; }
            grid[free.get(rng.nextInt(free.size()))] = 1 + rng.nextInt(3);
            score = Math.max(0, score - 15);
        });
    }

    // ------------------------------------------------------------ Agriculture
    private static final String[] CROPS = {"🌾 Blé","🥕 Carotte","🍓 Fraise"};
    private void drawAgriculture(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF2E4A1F);
        text(c, "Récoltes " + count + "/10 • 🪙 " + gold
                + " • Touche une parcelle : planter → arroser → récolter",
                50, 18.5f, 3.1f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 8; i++) {
            float x = 6 + (i % 4) * 23f, y = 21 + (i / 4) * 13.5f;
            rr(c, x, y, 21, 12, grid[i] == 4 ? 0xFF558B2F : 0xFF4E342E);
            String label = grid[i] == 0 ? "Parcelle vide"
                    : grid[i] == 4 ? CROPS[grid2[i] % 3] + " PRÊT !"
                    : (grid[i] == 2 ? "💧 Arrosé, pousse…" : "🌱 Pousse…");
            text(c, label, x + 10.5f, y + 7.5f, 3.0f, Color.WHITE,
                    Paint.Align.CENTER, true);
            final int idx = i;
            hot(x, y, 21, 12, () -> {
                if (grid[idx] == 0) {
                    if (gold < 10) { say("Il faut 10🪙 de graines"); return; }
                    gold -= 10; grid[idx] = 1; grid2[idx] = sel; ftimers[idx] = 0f;
                    say("🌱 " + CROPS[sel] + " planté");
                } else if (grid[idx] == 1) {
                    grid[idx] = 2; say("💧 Arrosé : pousse 2x plus vite");
                } else if (grid[idx] == 4) {
                    grid[idx] = 0; count++; gold += 26; score += 150;
                    say("🧺 Récolte " + count + "/10 : +26🪙 et nourriture pour tes pets");
                    if (count >= 10) finish(true);
                } else say("🌱 Ça pousse… arrose pour aller plus vite");
            });
        }
        for (int i = 0; i < 3; i++) {
            final int crop = i;
            btn(c, 14 + i * 24f, 54, 22, 7, CROPS[i], sel == i ? 0xFFAD1457 : 0xFF263238,
                    () -> sel = crop);
        }
    }

    // ------------------------------------------------------------ Clicker
    private void spawnClicker() {
        ents.clear();
        float mhp = stage % 10 == 0 ? 900 + stage * 120 : 120 + stage * 55;
        ents.add(new float[]{50, 32, mhp, mhp, stage * 3 % 32, 0, 0});
        timer = stage % 10 == 0 ? 20 : 0;
    }
    private void killClicker() {
        int gain = 25 + stage * 6;
        gold += gain; score += 120 + stage * 20;
        say("💥 Monstre " + stage + " vaincu : +" + gain + "🪙");
        stage++;
        if (stage > 20) { finish(true); return; }
        spawnClicker();
    }
    private void drawClicker(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF3A1C4D);
        if (!ents.isEmpty()) {
            float[] m = ents.get(0);
            pet(c, (int) m[4], m[0], m[1], stage % 10 == 0 ? 22 : 16, true);
            bar(c, 32, 16.5f, 36, 2.4f, Math.max(0f, m[2] / m[3]), 0xFFDC2626);
            text(c, (stage % 10 == 0 ? "👹 BOSS " : "Monstre ") + stage + "/20 • PV "
                    + Math.max(0, (int) m[2]) + (timer > 0 ? " • ⏱ " + (int) Math.ceil(timer) + "s" : ""),
                    50, 21.5f, 3.2f, Color.WHITE, Paint.Align.CENTER, true);
            hot(32, 20, 36, 26, () -> {
                m[2] -= energy * 6; streak++; score += 8;
                if (m[2] <= 0) killClicker();
            });
        }
        text(c, "👆 Tape le monstre ! Combo " + streak + " • 🪙 " + gold
                + " • Dégâts/tap " + energy * 6 + " • Auto " + count2,
                50, 51.5f, 3.0f, 0xFFFFE58A, Paint.Align.CENTER, true);
        btn(c, 3, 54, 30, 7, "🗡️ +Dégâts (" + (40 + energy * 25) + "🪙)", 0xFFB91C1C, () -> {
            int cost = 40 + energy * 25;
            if (gold < cost) { say("Il faut " + cost + "🪙"); return; }
            gold -= cost; energy++; say("🗡️ Dégâts par tap : " + energy * 6);
        });
        btn(c, 35, 54, 30, 7, "🤖 Pet auto (" + (60 + count2 * 40) + "🪙)", 0xFF6D28D9, () -> {
            int cost = 60 + count2 * 40;
            if (gold < cost) { say("Il faut " + cost + "🪙"); return; }
            gold -= cost; count2++; say("🤖 Un pet tape tout seul pour toi !");
        });
        btn(c, 67, 54, 30, 7, "⭐ Prestige (score x2)", 0xFFEF6C00, () -> {
            if (stage < 10) { say("Prestige débloqué au monstre 10"); return; }
            score *= 2; stage = 1; energy = Math.max(1, energy / 2);
            spawnClicker(); say("⭐ Prestige ! Score doublé, on repart plus fort");
        });
        if (timer > 0 && elapsed > 0 && stage % 10 == 0 && timer <= 0.01f) { /* géré par onTimerEnd */ }
    }

    // ------------------------------------------------------------ Mémoire
    private void initMemory() {
        List<Integer> pairs = new ArrayList<>();
        for (int i = 0; i < 6; i++) { pairs.add(i); pairs.add(i); }
        Collections.shuffle(pairs, rng);
        for (int i = 0; i < 12; i++) { grid[i] = pairs.get(i); grid2[i] = 0; }
        sel = -1; count = 0; count2 = 0;
    }
    private void drawMemoire(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1A2E4A);
        text(c, "Paires de TES pets " + count2 + "/6 • Coups : " + count
                        + (ownedPets48.length == 0 ? " • aucun pet possédé : sprites génériques"
                        : ownedPets48.length < 6 ? " • tes " + ownedPets48.length + " pets répétés" : ""),
                50, 18.5f, 3.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 12; i++) {
            float x = 16 + (i % 6) * 12f, y = 21 + (i / 6) * 13.5f;
            boolean open = grid2[i] == 1 || sel == i;
            rr(c, x, y, 10.5f, 12, open ? 0xFF4A148C : 0xFF263238);
            if (open) {
                if (ownedPets48.length > 0) {
                    myPet48(c, grid[i] % ownedPets48.length, x + 5.25f, y + 5.2f, 8, false, false);
                    text(c, fit(ownedPets48[grid[i] % ownedPets48.length].name, 10, 2.0f),
                            x + 5.25f, y + 11, 2.0f, 0xFFFFE58A, Paint.Align.CENTER, true);
                } else pet(c, grid[i] * 5 + 2, x + 5.25f, y + 6, 9, false);
            }
            else text(c, "?", x + 5.25f, y + 8, 5f, 0xFFFFD54F,
                    Paint.Align.CENTER, true);
            final int idx = i;
            hot(x, y, 10.5f, 12, () -> {
                if (grid2[idx] == 1 || sel == idx) return;
                if (sel == -1) { sel = idx; return; }
                count++;
                if (grid[sel] == grid[idx]) {
                    grid2[sel] = 1; grid2[idx] = 1; count2++; score += 220;
                    say("✅ Paire trouvée ! " + count2 + "/6");
                    if (count2 >= 6) { score += Math.max(0, 600 - count * 30); finish(true); }
                } else {
                    score = Math.max(0, score - 20);
                    say("❌ Pas la même paire… mémorise !");
                }
                sel = -1;
            });
        }
    }

    // ------------------------------------------------------------ Portes-énigmes
    private void newDoor() {
        sel = rng.nextInt(3); // bonne porte
        count2 = rng.nextInt(3); // type d'indice
    }
    private String doorClue() {
        String[] names = {"gauche","milieu","droite"};
        if (count2 == 0) return "Indice : le trésor n'est PAS à " + names[(sel + 1) % 3]
                + " ni à " + names[(sel + 2) % 3] + "…";
        if (count2 == 1) return "Indice : la porte du trésor est "
                + (sel == 1 ? "au centre" : sel == 0 ? "la première" : "la dernière") + ".";
        return "Indice : compte les feuilles : " + (sel + 1) + " 🍃 = numéro de la porte.";
    }
    private void drawPortes(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF2A1A3E);
        text(c, "Porte " + stage + "/8 • ❤️ " + hp, 50, 18.5f, 3.4f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        text(c, fit(doorClue(), 92, 3.2f), 50, 23.5f, 3.2f, Color.WHITE,
                Paint.Align.CENTER, false);
        String[] labels = {"🚪 Porte 1 🍃","🚪 Porte 2 🍃🍃","🚪 Porte 3 🍃🍃🍃"};
        for (int i = 0; i < 3; i++) {
            float x = 8 + i * 29f;
            rr(c, x, 26, 26, 20, 0xFF4E342E);
            building(c, i * 4 + 1, x + 13, 36, 15);
            final int door = i;
            btn(c, x + 1, 47, 24, 7, labels[i], 0xFF6D4C41, () -> {
                if (door == sel) {
                    score += 200; stage++;
                    say("🎁 Trésor derrière la porte " + (door + 1) + " !");
                    if (stage > 8) finish(true); else newDoor();
                } else {
                    hp--; score = Math.max(0, score - 50);
                    say("💣 Piège ! Vies : " + hp);
                    if (hp <= 0) finish(false); else newDoor();
                }
            });
        }
    }

    // ------------------------------------------------------------ Rythme
    private void tickRythme(float dt) {
        phase -= dt;
        if (phase <= 0 && count < 30) {
            phase = 0.85f; count++;
            ents.add(new float[]{rng.nextInt(4), 15, 1, 1, 0, 0, 0});
        }
        for (int i = ents.size() - 1; i >= 0; i--) {
            float[] n = ents.get(i);
            n[1] += dt * 17f;
            if (n[1] > 50) { ents.remove(i); streak = 0; say("💨 Note manquée"); }
        }
        if (count >= 30 && ents.isEmpty()) finish(score >= 800);
    }
    private void drawRythme(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF12082E);
        String[] lanes = {"🎵","🎶","🎼","🎤"};
        for (int i = 0; i < 4; i++) {
            float x = 18 + i * 17f;
            line(c, x, 15, x, 47, 0xFF37474F, 0.7f);
            circle(c, x, 44, 3.4f, 0xFF263238);
            text(c, lanes[i], x, 45.4f, 3.6f, Color.WHITE, Paint.Align.CENTER, false);
            final int lane = i;
            hot(x - 7.5f, 36, 15, 12, () -> {
                float[] best = null; float bestD = 99;
                for (float[] n : ents) if ((int) n[0] == lane) {
                    float d = Math.abs(n[1] - 44);
                    if (d < bestD) { bestD = d; best = n; }
                }
                if (best != null && bestD < 4.5f) {
                    ents.remove(best); streak++;
                    int gain = bestD < 1.8f ? 120 : 70;
                    score += gain + streak * 5;
                    say(bestD < 1.8f ? "🌟 Parfait ! Combo " + streak : "🎵 Bien ! Combo " + streak);
                } else { streak = 0; say("💨 Trop tôt / trop tard"); }
            });
        }
        line(c, 10, 44, 90, 44, 0xFFFFD54F, 0.6f);
        for (float[] n : ents) {
            float x = 18 + n[0] * 17f;
            circle(c, x, n[1], 2.6f, 0xFFEC407A);
            text(c, "♪", x, n[1] + 1.3f, 3.4f, Color.WHITE, Paint.Align.CENTER, true);
        }
        text(c, "Notes " + count + "/30 • 🔥 Combo " + streak
                + " • Touche le couloir quand la note traverse la ligne dorée",
                50, 51.5f, 2.9f, Color.WHITE, Paint.Align.CENTER, false);
    }

    // ------------------------------------------------------------ Géo-quiz
    private static final String[] CONTINENTS = {"Amérique du Nord","Amérique du Sud",
            "Europe","Afrique","Asie","Océanie"};
    private static final float[][] CONT_POS = {{22,26},{30,40},{50,23},{52,37},{72,26},{84,42}};
    private void newGeo() { sel = rng.nextInt(CONTINENTS.length); }
    private void drawGeo(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF0D3B66);
        text(c, "🧭 Touche : " + CONTINENTS[sel] + " • Question " + (count + 1)
                + "/8 • 🔥 Série " + streak, 50, 18.5f, 3.4f, 0xFFFFE58A,
                Paint.Align.CENTER, true);
        int[] colors = {0xFF43A047,0xFF2E7D32,0xFF5E35B1,0xFFEF6C00,0xFFC62828,0xFF00838F};
        for (int i = 0; i < CONTINENTS.length; i++) {
            float x = CONT_POS[i][0], y = CONT_POS[i][1];
            circle(c, x, y, i == 4 ? 9 : 7, colors[i]);
            circle(c, x + 4, y + 3, 4.5f, colors[i]);
            final int idx = i;
            hot(x - 8, y - 8, 16, 16, () -> {
                count++;
                if (idx == sel) { streak++; score += 180 + streak * 30;
                    say("✅ C'est bien " + CONTINENTS[idx] + " !"); }
                else { streak = 0; say("❌ Là c'est " + CONTINENTS[idx]
                        + ", on cherchait " + CONTINENTS[sel]); }
                if (count >= 8) finish(score >= 800); else newGeo();
            });
        }
        text(c, "Carte simplifiée du monde — les formes sont des repères, pas un atlas",
                50, 51.5f, 2.7f, 0xFFD8B4FE, Paint.Align.CENTER, false);
    }

    // ------------------------------------------------------------ Course de pets
    private void tickCourse(float dt) {
        timer += dt;
        phase -= dt;
        if (phase <= 0) {
            phase = 0.75f;
            ents.add(new float[]{102, rng.nextInt(3), rng.nextInt(100) < 30 ? 2 : 1, 1, 0, 0, 0});
        }
        for (int i = ents.size() - 1; i >= 0; i--) {
            float[] e = ents.get(i);
            e[0] -= dt * (26 + timer * 0.7f);
            if (e[0] < 8) { ents.remove(i); continue; }
            if (Math.abs(e[0] - 16) < 3.5f && (int) e[1] == (int) fy) {
                ents.remove(i);
                if (e[2] == 2) { score += 150; say("⭐ Étoile ramassée !"); }
                else {
                    hp--; streak = 0; say("💥 Obstacle ! Vies : " + hp);
                    if (hp <= 0) { finish(score >= 600); return; }
                }
            }
        }
        score += (int) (dt * 22);
        if (timer >= 40) finish(true);
    }
    private void drawCourse(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1B4332);
        for (int lane = 0; lane < 3; lane++) {
            float y = 22 + lane * 11f;
            line(c, 2, y + 4.5f, 98, y + 4.5f, 0xFF86EFAC, 0.5f);
            final int l = lane;
            hot(2, y - 4, 96, 10, () -> fy = l);
        }
        for (float[] e : ents) {
            float y = 22 + e[1] * 11f;
            text(c, e[2] == 2 ? "⭐" : "🪨", e[0], y + 2.5f, 5f,
                    Color.WHITE, Paint.Align.CENTER, false);
        }
        myAvatar48(c, 16, 22 + fy * 11f, 11, false);
        text(c, "❤️ " + hp + " • Distance " + (int) (timer * 25) + " m / 1000 m"
                + " • Touche un couloir pour y aller", 50, 51.5f, 3.0f,
                Color.WHITE, Paint.Align.CENTER, true);
        btn(c, 30, 54, 18, 7, "⬆️ Couloir", 0xFF263238,
                () -> fy = Math.max(0, fy - 1));
        btn(c, 52, 54, 18, 7, "⬇️ Couloir", 0xFF263238,
                () -> fy = Math.min(2, fy + 1));
    }

    // ------------------------------------------------------------ Duel de deck
    private static final String[] DECK_CARDS = {"⚔️ Frappe 18","🔥 Boule de feu 26",
            "🛡️ Bouclier +16","💚 Soin +14","⚡ Foudre 34","🐉 Dragonnet 22"};
    private static final int[] DECK_COST = {1,2,1,1,3,2};
    private void newHand() {
        for (int i = 0; i < 5; i++) grid[i] = rng.nextInt(DECK_CARDS.length);
        grid2[0] = 0; // bouclier joueur
    }
    private void drawDeck(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF2A1A3E);
        pet(c, 15, 78, 27, 15, true);
        bar(c, 64, 17, 28, 2.2f, count / 120f, 0xFFDC2626);
        text(c, "Héros rival PV " + count + "/120", 78, 22.5f, 3.0f,
                Color.WHITE, Paint.Align.CENTER, true);
        myAvatar48(c, 20, 30, 13, false);
        bar(c, 6, 17, 28, 2.2f, hp / (float) maxHp, 0xFF22C55E);
        text(c, (ownedPets48.length > 0 ? ownedPets48[0].name : "Toi") + " PV " + hp + " • 🛡️ " + grid2[0] + " • ⚡ Énergie " + energy + "/3",
                20, 22.5f, 3.0f, Color.WHITE, Paint.Align.CENTER, true);
        for (int i = 0; i < 5; i++) {
            if (grid[i] < 0) continue;
            float x = 4 + i * 15.5f;
            cardImg(c, grid[i] * 2 + 1, x + 7, 40, 11);
            final int idx = i;
            btn(c, x, 45.5f, 14.5f, 7.5f,
                    DECK_CARDS[grid[i]] + " (" + DECK_COST[grid[i]] + "⚡)",
                    energy >= DECK_COST[grid[i]] ? 0xFF6D28D9 : 0xFF37474F, () -> {
                        int card = grid[idx];
                        if (card < 0 || energy < DECK_COST[card]) {
                            say("Pas assez d'énergie pour cette carte"); return; }
                        energy -= DECK_COST[card]; grid[idx] = -1; score += 60;
                        switch (card) {
                            case 0: count -= 18; break;
                            case 1: count -= 26; break;
                            case 2: grid2[0] += 16; break;
                            case 3: hp = Math.min(maxHp, hp + 14); break;
                            case 4: count -= 34; break;
                            default: count -= 22; break;
                        }
                        say("🃏 " + DECK_CARDS[card]);
                        if (count <= 0) { score += 700; finish(true); }
                    });
        }
        btn(c, 82, 45.5f, 15, 7.5f, "⏭️ Fin du tour", 0xFFB91C1C, () -> {
            int dmg = 9 + rng.nextInt(9);
            int blocked = Math.min(grid2[0], dmg);
            grid2[0] -= blocked; hp -= (dmg - blocked);
            say("💥 Le rival attaque : -" + (dmg - blocked) + " PV"
                    + (blocked > 0 ? " (" + blocked + " bloqués)" : ""));
            if (hp <= 0) { hp = 0; finish(false); return; }
            energy = 3; newHandKeepShield();
        });
    }
    private void newHandKeepShield() {
        int shield = grid2[0];
        newHand();
        grid2[0] = shield;
    }

    // ------------------------------------------------------------ Auto-battler
    private void newDraft() {
        // 48 draft parmi tes pets possédés non encore choisis (slots ownedPets48).
        java.util.List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < ownedPets48.length; i++) {
            boolean taken = false;
            for (int k = 0; k < stage && k < 3; k++) if (grid[k] == i) taken = true;
            if (!taken) pool.add(i);
        }
        Collections.shuffle(pool, rng);
        for (int i = 0; i < 3; i++)
            grid[10 + i] = i < pool.size() ? pool.get(i) : rng.nextInt(32);
    }
    private int autoPower48(int slot) {
        OwnedPet48 o = owned48(slot);
        return o == null ? 40 + slot * 3 : 40 + o.level * 3 + o.stage * 12;
    }
    private void drawAutobattler(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF1A2E4A);
        if (stage < 3) {
            text(c, "Draft " + (stage + 1) + "/3 — choisis parmi TES pets"
                            + (ownedPets48.length == 0 ? " (aucun possédé : génériques)" : "") + " :",
                    50, 19, 3.4f, 0xFFFFE58A, Paint.Align.CENTER, true);
            for (int i = 0; i < 3; i++) {
                float x = 8 + i * 29f;
                rr(c, x, 22, 26, 20, 0xFF17082E);
                if (ownedPets48.length > 0) myPet48(c, grid[10 + i], x + 13, 30, 13, false, true);
                else pet(c, grid[10 + i], x + 13, 31, 14, false);
                text(c, "Puissance " + autoPower48(grid[10 + i]), x + 13, 40.5f, 2.8f,
                        0xFF86EFAC, Paint.Align.CENTER, true);
                final int idx = i;
                btn(c, x + 2, 43, 22, 7, "✅ Choisir", 0xFF2E7D32, () -> {
                    grid[stage] = grid[10 + idx];
                    grid2[stage] = stage == 0 ? 0 : 1; // 0 avant, 1 arrière
                    score += 80; stage++;
                    if (stage < 3) newDraft();
                    else say("♟️ Équipe prête : place avant/arrière puis bataille !");
                });
            }
            return;
        }
        text(c, sel == 1 ? "⚔️ Bataille automatique en cours…"
                : "Touche un pet pour basculer avant/arrière, puis lance la bataille",
                50, 19, 3.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 3; i++) {
            float x = grid2[i] == 0 ? 34 : 16;
            float y = 25 + i * 9f;
            if (ownedPets48.length > 0) myPet48(c, grid[i], x, y, 10, false, true);
            else pet(c, grid[i], x, y, 10, false);
            text(c, grid2[i] == 0 ? "AVANT" : "ARRIÈRE", x, y + 6.5f, 2.4f,
                    Color.WHITE, Paint.Align.CENTER, true);
            final int idx = i;
            hot(x - 7, y - 6, 14, 13, () -> {
                if (sel == 1) return;
                grid2[idx] = grid2[idx] == 0 ? 1 : 0;
                say("Pet " + (idx + 1) + " : " + (grid2[idx] == 0 ? "avant (tanky)" : "arrière (protégé)"));
            });
        }
        for (int i = 0; i < 3; i++) {
            float x = i == 0 ? 66 : 84;
            float y = 25 + i * 9f;
            pet(c, 20 + i * 4, x, y, 10, true);
            bar(c, x - 6, y - 7, 12, 1.3f, Math.max(0f, (grid[20 + i]) / 300f), 0xFFDC2626);
        }
        text(c, "❤️ Ton équipe " + hp + "/100", 3, 51.5f, 3.1f,
                Color.WHITE, Paint.Align.LEFT, true);
        btn(c, 35, 54, 30, 7, sel == 1 ? "⚔️ En bataille…" : "⚔️ Lancer la bataille",
                sel == 1 ? 0xFF37474F : 0xFFB91C1C, () -> {
                    if (sel == 1) return;
                    sel = 1; hp = maxHp = 100;
                    for (int i = 0; i < 3; i++) grid[20 + i] = 240 + i * 50;
                    // Résolution par ticks visuels simplifiée en un calcul animé par score
                    int power = 0;
                    for (int i = 0; i < 3; i++)
                        power += autoPower48(grid[i]) + (grid2[i] == 0 ? 25 : 10);
                    int enemy = 330;
                    boolean win = power + rng.nextInt(60) >= enemy;
                    hp = win ? 35 + rng.nextInt(50) : 0;
                    for (int i = 0; i < 3; i++) grid[20 + i] = win ? 0 : 120;
                    score += win ? 800 : 250;
                    say(win ? "🏆 Ton équipe gagne la bataille automatique !"
                            : "💫 Défaite : essaie un autre draft/placement");
                    finish(win);
                });
    }

    // ------------------------------------------------------------ Survie de base
    private void tickSurvie(float dt) {
        if (sel != 1) return; // nuit
        phase -= dt;
        if (phase <= 0 && count > 0) {
            phase = 1.1f; count--;
            ents.add(new float[]{100, 20 + rng.nextInt(24), 30 + stage * 18, 60, 24 + rng.nextInt(8), 0, 0});
        }
        for (int i = ents.size() - 1; i >= 0; i--) {
            float[] e = ents.get(i);
            e[0] -= dt * 7f;
            if (e[0] < 18) {
                ents.remove(i); hp -= 9;
                say("💥 La base est touchée ! PV " + hp);
                if (hp <= 0) { hp = 0; finish(false); return; }
            }
        }
        if (count == 0 && ents.isEmpty() && sel == 1) {
            score += 350;
            if (stage >= 3) finish(true);
            else { stage++; sel = 0; gold = 0;
                say("☀️ Jour " + stage + " : collecte avant la nuit !"); }
        }
    }
    private void drawSurvie(Canvas c) {
        rr(c, 2, 14, 96, 34, sel == 1 ? 0xFF12082E : 0xFF1B4332);
        building(c, 0, 11, 32, 15);
        text(c, "🏰 Base " + hp + " PV", 11, 42, 2.8f, Color.WHITE,
                Paint.Align.CENTER, true);
        if (sel == 0) {
            text(c, "☀️ Jour " + stage + "/3 — collecte " + gold + "/6 ressources",
                    58, 19, 3.4f, 0xFFFFE58A, Paint.Align.CENTER, true);
            String[] nodes = {"🌲 Bois","🪨 Pierre","🍖 Nourriture","💎 Cristal","🌾 Blé","🔩 Fer"};
            for (int i = 0; i < 6; i++) {
                float x = 30 + (i % 3) * 22f, y = 24 + (i / 3) * 12f;
                rr(c, x, y, 19, 10, grid[i] == 1 ? 0xFF37474F : 0xFF2E7D32);
                text(c, grid[i] == 1 ? "✓ " + nodes[i] : nodes[i], x + 9.5f, y + 6.5f,
                        3.0f, Color.WHITE, Paint.Align.CENTER, true);
                final int idx = i;
                hot(x, y, 19, 10, () -> {
                    if (grid[idx] == 1) return;
                    grid[idx] = 1; gold++; score += 90;
                    say("🎒 " + nodes[idx] + " collecté (" + gold + "/6)");
                });
            }
            btn(c, 35, 54, 30, 7, "🌙 Passer à la nuit", gold >= 4 ? 0xFF312E81 : 0xFF37474F,
                    () -> {
                        if (gold < 4) { say("Collecte au moins 4 ressources avant la nuit"); return; }
                        sel = 1; count = 4 + stage * 3; phase = 0;
                        java.util.Arrays.fill(grid, 0);
                        say("🌙 Nuit " + stage + " : touche les ennemis pour tirer !");
                    });
        } else {
            text(c, "🌙 Nuit " + stage + "/3 — ennemis restants " + (count + ents.size())
                    + " • Touche un ennemi pour tirer", 58, 19, 3.2f, 0xFFFFE58A,
                    Paint.Align.CENTER, true);
            for (float[] e : new ArrayList<>(ents)) {
                pet(c, (int) e[4], e[0], e[1], 9, true);
                bar(c, e[0] - 4.5f, e[1] - 6.5f, 9, 1.2f, e[2] / e[3], 0xFFDC2626);
                hot(e[0] - 6, e[1] - 6, 12, 12, () -> {
                    e[2] -= 34; score += 45;
                    if (e[2] <= 0) { ents.remove(e); score += 80; say("🎯 Ennemi repoussé !"); }
                });
            }
        }
    }

    // ------------------------------------------------------------ Construction & déco
    private static final String[] BUILD_ITEMS = {"🏠 Maison","🌲 Arbre","🗼 Tour",
            "⛲ Fontaine","🥚 Habitat","🌸 Fleurs"};
    private void drawConstruction(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF23402A);
        int placed = 0; boolean[] kinds = new boolean[6];
        for (int i = 0; i < 40; i++) if (grid[i] > 0) { placed++; kinds[grid[i] - 1] = true; }
        int variety = 0; for (boolean k : kinds) if (k) variety++;
        text(c, "🪙 " + gold + " • Posés " + placed + " • Variété " + variety
                + "/6 • Score de village " + (placed * 40 + variety * 120),
                50, 18.5f, 3.1f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 40; i++) {
            float x = 10 + (i % 8) * 10.2f, y = 21 + (i / 8) * 5.6f;
            rr(c, x, y, 9.4f, 5, grid[i] > 0 ? 0xFF1E1B4B : 0xFF2E5A34);
            if (grid[i] > 0) {
                if (grid[i] == 2 || grid[i] == 6)
                    text(c, grid[i] == 2 ? "🌲" : "🌸", x + 4.7f, y + 4, 4f,
                            Color.WHITE, Paint.Align.CENTER, false);
                else building(c, grid[i] * 2, x + 4.7f, y + 2.5f, 6.5f);
            }
            final int idx = i;
            hot(x, y, 9.4f, 5, () -> {
                if (sel == 6) { // retirer
                    if (grid[idx] > 0) { grid[idx] = 0; gold += 10; say("↩️ Retiré (+10🪙)"); }
                    return;
                }
                if (grid[idx] > 0) { say("Case occupée : choisis Retirer pour enlever"); return; }
                if (gold < 25) { say("Il faut 25🪙 par élément"); return; }
                gold -= 25; grid[idx] = sel + 1; score += 40;
                say("🧱 " + BUILD_ITEMS[sel] + " posé !");
            });
        }
        for (int i = 0; i < 6; i++) {
            final int item = i;
            btn(c, 3 + i * 13.6f, 50, 12.8f, 6.5f, BUILD_ITEMS[i],
                    sel == i ? 0xFFAD1457 : 0xFF263238, () -> sel = item);
        }
        btn(c, 85, 50, 13, 6.5f, "↩️ Retirer", sel == 6 ? 0xFFAD1457 : 0xFF263238,
                () -> sel = 6);
        btn(c, 35, 57.5f, 30, 6, "✅ Valider le village", 0xFF2E7D32, () -> {
            int p2 = 0; boolean[] k2 = new boolean[6];
            for (int i = 0; i < 40; i++) if (grid[i] > 0) { p2++; k2[grid[i] - 1] = true; }
            int v2 = 0; for (boolean k : k2) if (k) v2++;
            score = p2 * 40 + v2 * 120;
            finish(p2 >= 10 && v2 >= 4);
        });
    }

    // ------------------------------------------------------------ Histoire à choix
    private static final String[][] STORY = {
        {"Un village demande de l'aide après la tempête.","🏡 Aider le village","💰 Garder le trésor","⚔️ Renforcer l'armée"},
        {"Un dragon sauvage rôde près des fermes.","🤝 L'apprivoiser","🏹 Le chasser","🌾 Protéger les fermes"},
        {"La guilde propose une grande fête.","🎉 Fête pour tous","💎 Fête luxueuse","🛡️ Patrouilles renforcées"},
        {"Un marchand mystérieux offre un œuf rare.","🥚 L'acheter","🔍 Vérifier d'abord","🚫 Refuser"},
        {"La rivière déborde vers le royaume.","🌉 Construire un pont","🏦 Taxe d'urgence","🧱 Digues militaires"},
        {"Des dresseurs rivaux demandent un tournoi.","🏆 Tournoi amical","💰 Paris sur les combats","⚔️ Duel d'honneur"},
        {"Une étoile filante tombe dans la forêt.","🌟 Expédition joyeuse","💎 Récupérer le cristal","🛡️ Garder la forêt"},
        {"Le conseil attend ton grand décret.","👑 Bonheur du peuple","👑 Trésor royal","👑 Armée légendaire"}};
    private void drawHistoire(Canvas c) {
        rr(c, 8, 15, 84, 20, 0xFF2A1A3E);
        myAvatar48(c, 18, 25, 13, false);
        text(c, fit(STORY[Math.min(7, stage)][0], 62, 3.6f), 58, 26, 3.6f,
                Color.WHITE, Paint.Align.CENTER, true);
        text(c, "Décision " + (stage + 1) + "/8 • 😊 Bonheur " + grid[0]
                + " • 💰 Trésor " + grid[1] + " • ⚔️ Armée " + grid[2],
                50, 40, 3.2f, 0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < 3; i++) {
            final int choice = i;
            btn(c, 5 + i * 31f, 44, 29, 9, STORY[Math.min(7, stage)][choice + 1],
                    i == 0 ? 0xFF2E7D32 : i == 1 ? 0xFFEF6C00 : 0xFFB91C1C, () -> {
                        grid[choice] += 18;
                        grid[(choice + 1) % 3] -= 6;
                        score += 130;
                        stage++;
                        if (stage >= 8) {
                            int best = Math.max(grid[0], Math.max(grid[1], grid[2]));
                            score += best * 4;
                            say(best == grid[0] ? "👑 Règne du bonheur !"
                                    : best == grid[1] ? "👑 Règne du trésor !" : "👑 Règne de l'armée !");
                            finish(best >= 70);
                        } else say("📖 Ton choix change le royaume…");
                    });
        }
    }

    // ------------------------------------------------------------ Boutique tycoon
    private static final String[] PRODUCTS = {"🍎 Pomme","🧪 Potion","🥚 Œuf","🗡️ Épée"};
    private void newCustomers() {
        ents.clear();
        for (int i = 0; i < 4; i++)
            ents.add(new float[]{18 + i * 20, 30, 100, 100, rng.nextInt(4), 0, 0});
    }
    private void tickTycoon(float dt) {
        for (float[] cu : ents) cu[2] -= dt * (5.5f - Math.min(2.5f, count2 * 0.5f));
        for (int i = ents.size() - 1; i >= 0; i--) {
            if (ents.get(i)[2] <= 0) {
                ents.remove(i); score = Math.max(0, score - 60);
                say("😠 Un client part sans être servi…");
                ents.add(new float[]{18 + ents.size() * 20, 30, 100, 100, rng.nextInt(4), 0, 0});
            }
        }
        for (int i = 0; i < ents.size(); i++) ents.get(i)[0] = 18 + i * 20;
    }
    private void drawTycoon(Canvas c) {
        rr(c, 2, 14, 96, 34, 0xFF3E2723);
        text(c, "Clients servis " + count + "/15 • 🪙 " + gold
                + " • Sers le premier client de la file !", 50, 18.5f, 3.2f,
                0xFFFFE58A, Paint.Align.CENTER, true);
        for (int i = 0; i < ents.size(); i++) {
            float[] cu = ents.get(i);
            pet(c, 4 + i * 6, cu[0], cu[1], 11, false);
            rr(c, cu[0] - 8, 19.5f, 16, 6, i == 0 ? 0xFFAD1457 : 0xFF263238);
            text(c, PRODUCTS[(int) cu[4]], cu[0], 23.8f, 2.9f, Color.WHITE,
                    Paint.Align.CENTER, true);
            bar(c, cu[0] - 8, 37.5f, 16, 1.6f, cu[2] / 100f,
                    cu[2] > 35 ? 0xFF22C55E : 0xFFDC2626);
        }
        for (int i = 0; i < 4; i++) {
            final int prod = i;
            btn(c, 3 + i * 19.5f, 43, 18.5f, 8, PRODUCTS[i], 0xFF6D4C41, () -> {
                if (ents.isEmpty()) return;
                if ((int) ents.get(0)[4] == prod) {
                    ents.remove(0); count++; int gain = 30 + count2 * 8;
                    gold += gain; score += 130;
                    say("✅ Client servi : +" + gain + "🪙 (" + count + "/15)");
                    ents.add(new float[]{78, 30, 100, 100, rng.nextInt(4), 0, 0});
                    if (count >= 15) finish(true);
                } else say("❌ Ce client veut " + PRODUCTS[(int) ents.get(0)[4]]);
            });
        }
        btn(c, 82, 43, 16, 8, "⬆️ Service (" + (80 + count2 * 60) + "🪙)", 0xFF2E7D32, () -> {
            int cost = 80 + count2 * 60;
            if (gold < cost) { say("Il faut " + cost + "🪙"); return; }
            gold -= cost; count2++;
            say("⬆️ Service plus rapide et plus cher !");
        });
    }
}
