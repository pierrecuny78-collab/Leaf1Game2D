package com.leafvibe.leaf1game2d;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 25.0 — raid temps réel : cartes déployées dans un royaume ennemi simulé. */
public final class Raid25 {
    private Raid25() {}

    public static final class CardDef {
        public String id, name, kind;
        public int art, cost, level, hp, dps, count;
        public boolean ultimate, spell, siege, hero, flying;
        public String petName = "", glbLineage = "", species = ""; public int petStage = -1, glbStage = 0, petId = -1, visualIndex = 0, element = 2;
        public String skill45 = "Compétence Leaf"; public double skillPower45 = 2.0;
        public int skillKind45 = 0; public float deployDelay45 = 2.5f;
        CardDef(JSONObject j, int fallbackArt) {
            id = j.optString("id", "card" + fallbackArt);
            name = j.optString("name", "Carte Leaf");
            kind = j.optString("kind", "Troupe");
            art = j.optInt("art", fallbackArt);
            cost = Math.max(1, Math.min(9, j.optInt("cost", 3)));
            level = Math.max(1, j.optInt("level", 1));
            hp = Math.max(80, j.optInt("hp", 500));
            dps = Math.max(10, j.optInt("dps", 70));
            count = Math.max(1, Math.min(6, j.optInt("count", 1)));
            ultimate = j.optBoolean("ultimate", art < 2);
            spell = "Sort".equals(kind);
            siege = "Siège".equals(kind);
            hero = "Héros".equals(kind);
            flying = art == 1 || art == 4 || art == 7;
            petName = j.optString("pet_name", ""); glbLineage = j.optString("glb_lineage", ""); species = j.optString("species", ""); petId = j.optInt("pet_id", -1); visualIndex = j.optInt("visual_index", art); element = j.optInt("element", 2); art = visualIndex;
            petStage = j.optInt("pet_stage", -1); glbStage = j.optInt("glb_stage", 0);
            skill45 = j.optString("skill45", "Compétence Leaf");
            skillPower45 = j.optDouble("skill_power45", 2.0);
            skillKind45 = j.optInt("skill_kind45", 0);
            deployDelay45 = (float) j.optDouble("deploy_delay45", 2.5);
            if (petId >= 0) hero = true; // 45 chaque pet équipé a sa compétence
        }
    }

    public static final class Building {
        public int kind; // 0 mairie 1 tour 2 coffre/mine 3 habitat 4 autel 5 labo 6 portail 7 mur 8 ferme 9 grenier 10 laboratoire47
        public String name;
        public float x, z, radius, hp, maxHp, dps, range, cooldown;
        public boolean alive = true, townHall; public int tier = 1;
        Building(int kind, String name, float x, float z, float radius, float hp, float dps, float range) {
            this.kind = kind; this.name = name; this.x = x; this.z = z; this.radius = radius;
            this.hp = this.maxHp = hp; this.dps = dps; this.range = range; this.townHall = kind == 0;
        }
    }

    public static final class Unit {
        public boolean friendly, hero, flying, siege;
        public int cardArt, element, petStage, petId; public String glbLineage = ""; public int glbStage = 0;
        public String name;
        public float x, z, hp, maxHp, dps, speed, range, cooldown, phase, ultimate;
        public float deployDelay45 = 0f, skillCooldown45 = 0f, shield45 = 0f, rage45 = 0f;
        public String skill45 = ""; public double skillPower45 = 2.0; public int skillKind45 = 0;
        public Building targetBuilding;
        public Unit targetUnit;
        public boolean alive = true;
    }

    public static final class Projectile {
        public float x, y, z, tx, ty, tz, speed, damage, radius;
        public boolean friendly, splash;
        public Building building; public Unit unit; public int color;
    }

    public static final class Effect {
        public float x, z, radius, ttl, maxTtl;
        public int art, color;
        Effect(float x, float z, float radius, float ttl, int art, int color) {
            this.x = x; this.z = z; this.radius = radius; this.ttl = this.maxTtl = ttl;
            this.art = art; this.color = color;
        }
    }

    public interface Listener {
        void onRaidFinished(Battle battle);
        void onRaidSound(String name);
    }

    public static final class Battle {
        public JSONObject target;
        public String botId = "lina", targetName = "Royaume ennemi", scope = "world";
        public int biome, seed, deck;
        /** 29.0 disposition des murs du défenseur (0 anneau, 1 couloirs,
         *  2 îlots, 3 spirale) : lue par Raid3DView pour dessiner les
         *  compartiments au sol propres à ce royaume ennemi. */
        public int layout;
        public final List<CardDef> allCards = new ArrayList<>();
        public final List<CardDef> hand = new ArrayList<>();
        public final List<CardDef> queue = new ArrayList<>();
        public final List<Building> buildings = new ArrayList<>();
        public final List<Unit> units = new ArrayList<>();
        public final List<Projectile> projectiles = new ArrayList<>();
        public final List<Effect> effects = new ArrayList<>();
        public final List<String> replay = new ArrayList<>();
        public float mana = 5f, elapsed = 0f, duration = 180f, speedMul = 1f;
        // 47 difficulté/modificateurs (moteur modes47, défauts sûrs).
        public int difficulty47 = 2;
        public boolean modToursFortes47, modPetsRapides47, modNuit47, modElixir47;
        public int selected = 0, deployed = 0, initialBuildings = 1;
        public boolean started = false, finished = false, paused = false, resultSent = false;
        public String message = "Choisis une carte puis touche le périmètre cyan autour de la base pour déployer.";
        private float defenderTimer = 8f;
        private final Random rng;
        private final Listener listener;

        public Battle(JSONObject state, JSONObject target, String scope, Listener listener) {
            this.target = target == null ? new JSONObject() : target;
            this.scope = scope == null ? "world" : scope;
            this.listener = listener;
            botId = this.target.optString("bot_id", "lina");
            targetName = this.target.optString("name", "Royaume ennemi");
            biome = Math.floorMod(this.target.optInt("biome", 0), 4);
            seed = this.target.optInt("seed", 2500);
            rng = new Random(seed * 1000003L + 25L);
            JSONObject m47 = state == null ? null : state.optJSONObject("modes47");
            if (m47 != null) {
                difficulty47 = Math.max(1, Math.min(3, m47.optInt("difficulty", 2)));
                org.json.JSONArray mods = m47.optJSONArray("modifiers");
                if (mods != null) for (int i = 0; i < mods.length(); i++) {
                    JSONObject mo = mods.optJSONObject(i);
                    if (mo == null || !mo.optBoolean("on")) continue;
                    String mid = mo.optString("id");
                    if ("tours_fortes".equals(mid)) modToursFortes47 = true;
                    else if ("pets_rapides".equals(mid)) modPetsRapides47 = true;
                    else if ("nuit_raid".equals(mid)) modNuit47 = true;
                    else if ("elixir_double".equals(mid)) modElixir47 = true;
                }
            }
            JSONObject raid = state == null ? null : state.optJSONObject("raid25");
            deck = raid == null ? 0 : Math.floorMod(raid.optInt("deck", 0), 4);
            JSONArray cards = raid == null ? null : raid.optJSONArray("cards");
            if (cards != null) for (int i = 0; i < cards.length(); i++) {
                JSONObject c = cards.optJSONObject(i);
                if (c != null) allCards.add(new CardDef(c, i));
            }
            // 39 : aucun fallback générique. Main = pets possédés uniques (max 8).
            allCards.removeIf(c -> c.petId < 0);
            hand.addAll(allCards);
            if (hand.isEmpty()) message = "Aucun pet possédé : éclos ou capture un pet avant le raid.";
            buildBase();
            replay.add("Reconnaissance de " + targetName + " — biome " + biomeName() + ", défense simulée hors ligne.");
        }

        public String shapeName45() {
            return new String[]{"Losange","Carré","Rectangle","Croix","Anneau","Spirale",
                "Îlots défensifs","Couloirs croisés","Étoile","Triangle","Fer à cheval","Labyrinthe"}[layout];
        }
        public String biomeName() {
            return new String[]{"Citadelle Obsidienne","Forteresse Magma","Sanctuaire Abyssal","Royaume Engrenages"}[biome];
        }

        private void addBuilding(int kind, String name, float x, float z, float r, float hp, float dps, float range) {
            float lv = 1f + Math.max(0, target.optInt("level", 5) - 5) * 0.08f;
            // 47 difficulté réelle : PV/DPS adverses, tours fortes en plus.
            float diff = difficulty47 == 1 ? 0.8f : difficulty47 == 3 ? 1.35f : 1f;
            float dpsMul = diff * (modToursFortes47 && kind == 1 ? 1.3f : 1f);
            buildings.add(new Building(kind, name, x, z, r, hp * lv * diff, dps * lv * dpsMul, range));
        }

        private void buildBase() {
            layout = Math.floorMod(target.optInt("layout", 0), 12); // 45 douze formes
            addBuilding(0, "Citadelle du Roi Dragon", 0, -5.5f, 3.2f, 5200, 0, 0);
            float[][] towers = {{-10,-11},{10,-11},{-13,-1},{13,-1},{0,-13.5f},{-7,4},{7,4}};
            int towerCount = Math.max(3, Math.min(7, target.optInt("towers", 4))); // 45 selon niveau
            String[] towerNames = {"Tour Foudre","Canon Magma","Tour Cristal","Tour Abyssale","Tour Engrenage","Tour Phénix","Tour Obsidienne"};
            for (int i = 0; i < towerCount; i++)
                addBuilding(1, towerNames[i], towers[i][0], towers[i][1], 1.55f, 1900 + i * 160, 105 + i * 14, 8.2f);
            addBuilding(2, "Coffre d'or royal", -6.5f, -6.5f, 1.8f, 1700, 0, 0);
            addBuilding(2, "Mine de gemmes", 6.5f, -6.5f, 1.8f, 1700, 0, 0);
            addBuilding(3, "Habitat des pets gardiens", -10.5f, 5.5f, 2.1f, 1800, 0, 0);
            addBuilding(4, "Autel des héros ennemis", -4.5f, -11.5f, 1.7f, 1800, 35, 6.5f);
            addBuilding(6, "Portail de guilde", 0, -15f, 2.0f, 2100, 45, 7f);
            // 47 base représentative : ferme, grenier, laboratoire en 3D au sol.
            addBuilding(8, "Ferme du royaume", 10.5f, 5.5f, 2.2f, 1500, 0, 0);
            addBuilding(9, "Grenier des récoltes", -13.5f, -6f, 1.8f, 1600, 0, 0);
            addBuilding(10, "Laboratoire runique", 13.5f, -6f, 1.8f, 1700, 30, 6f);
            // 45 murs selon la forme du royaume (12 formes, pas que losange).
            int wallCount = Math.max(16, Math.min(28, target.optInt("walls", 20)));
            for (int i = 0; i < wallCount; i++) {
                float[] pt = shapeWallPoint45(i, wallCount);
                addBuilding(7, "Mur " + shapeName45(), pt[0], pt[1], 1.05f, 1250, 0, 0);
            }
            int baseTier = Math.max(1, Math.min(5, 1 + target.optInt("level", 5) / 6));
            for (Building b : buildings) b.tier = b.townHall ? Math.min(5, baseTier + 1) : baseTier;
            initialBuildings = buildings.size();
            for (int i = 0; i < 4; i++) spawnDefender(i);
        }

        private float[] shapeWallPoint45(int i, int n) {
            float t = i / (float) n;
            double a = t * Math.PI * 2;
            float x = 0, z = -5;
            switch (layout) {
                case 0: { float tt = t * 4f; int e = Math.min(3, (int) tt); float f = tt - e;
                    float[][] pts = {{0,-15.5f},{15.5f,-5f},{0,5.5f},{-15.5f,-5f},{0,-15.5f}};
                    x = pts[e][0] + (pts[e+1][0]-pts[e][0])*f;
                    z = pts[e][1] + (pts[e+1][1]-pts[e][1])*f; break; }
                case 1: { float tt = t * 4f; int e = Math.min(3, (int) tt); float f = tt - e;
                    float[][] pts = {{-13,-16},{13,-16},{13,6},{-13,6},{-13,-16}};
                    x = pts[e][0] + (pts[e+1][0]-pts[e][0])*f;
                    z = pts[e][1] + (pts[e+1][1]-pts[e][1])*f; break; }
                case 2: { float tt = t * 4f; int e = Math.min(3, (int) tt); float f = tt - e;
                    float[][] pts = {{-17,-13},{17,-13},{17,3},{-17,3},{-17,-13}};
                    x = pts[e][0] + (pts[e+1][0]-pts[e][0])*f;
                    z = pts[e][1] + (pts[e+1][1]-pts[e][1])*f; break; }
                case 3: x = (i % 2 == 0) ? -4 + (i % 8) * 1.15f : -15 + (i % 10) * 3.3f;
                    z = (i % 2 == 0) ? -15 + i * 0.85f : -5 + ((i / 10) % 2 == 0 ? -3.5f : 3.5f); break;
                case 4: x = (float) Math.cos(a) * 14.5f; z = -5f + (float) Math.sin(a) * 10.5f; break;
                case 5: { double aa = i * 0.55; float r = 4.5f + i * 0.42f;
                    x = (float) Math.cos(aa) * r; z = -5f + (float) Math.sin(aa) * r * 0.68f; break; }
                case 6: { int isle = i % 4; float[][] c = {{-10,-11},{10,-11},{-10,2},{10,2}};
                    double aa = (i / 4) / Math.max(1f, n / 4f) * Math.PI * 2;
                    x = c[isle][0] + (float) Math.cos(aa) * 4.6f;
                    z = c[isle][1] + (float) Math.sin(aa) * 3.6f; break; }
                case 7: x = -16 + (i % 9) * 4f; z = -14 + (i / 9) * 8.5f; if (Math.abs(x) < 2) x += 3; break;
                case 8: { float r = (i % 2 == 0) ? 15f : 8.5f;
                    x = (float) Math.cos(a) * r; z = -5f + (float) Math.sin(a) * r * 0.72f; break; }
                case 9: { float tt = t * 3f; int e = Math.min(2, (int) tt); float f = tt - e;
                    float[][] pts = {{0,-16},{15,5},{-15,5},{0,-16}};
                    x = pts[e][0] + (pts[e+1][0]-pts[e][0])*f;
                    z = pts[e][1] + (pts[e+1][1]-pts[e][1])*f; break; }
                case 10: { double aa = Math.PI * (0.15 + t * 1.7);
                    x = (float) Math.cos(aa) * 14.5f; z = -5f + (float) Math.sin(aa) * 10.5f; break; }
                default: x = -15 + (i % 8) * 4.3f; z = -14.5f + (i / 8) * 6.2f;
                    if ((i / 8) % 2 == 1) x = 15 - (i % 8) * 4.3f; break;
            }
            return new float[]{Math.max(-19f, Math.min(19f, x)), Math.max(-16.5f, Math.min(7.5f, z))};
        }
        private void spawnDefender(int i) {
            Unit u = new Unit();
            u.friendly = false; u.hero = i == 0; u.flying = i == 2;
            u.cardArt = new int[]{0,3,4,5}[i % 4]; u.element = (biome * 2 + i) % 10;
            u.name = new String[]{"Héros gardien","Meute gardienne","Serpent gardien","Chevalier gardien"}[i % 4];
            u.x = -7 + i * 4.6f; u.z = -1.5f + (i % 2) * 3f;
            u.maxHp = u.hp = u.hero ? 2600 : 950 + i * 180;
            u.dps = u.hero ? 155 : 82 + i * 12; u.speed = u.flying ? 2.5f : 1.9f; u.range = u.flying ? 3.2f : 1.35f;
            u.phase = rng.nextFloat() * 6.28f;
            units.add(u);
        }

        public int destruction() {
            // 36: murs pondérés faible (0,1) : le % reflète les vrais bâtiments,
            // pas les 22 segments de mur. 100% exige toujours tout détruire.
            float dead = 0f, total = 0f;
            for (Building b : buildings) {
                float wgt = b.kind == 7 ? 0.1f : 1f;
                total += wgt; if (!b.alive) dead += wgt;
            }
            return Math.round(dead * 100f / Math.max(1f, total));
        }
        /** 36 butin lié aux bâtiments de butin réellement détruits (0..1). */
        public float lootFraction() {
            float got = 0f, total = 0f;
            for (Building b : buildings) {
                float wgt = b.kind == 2 || b.kind == 9 ? 3f : b.kind == 8 ? 2f : b.townHall ? 2f : 0f; // 47 ferme/grenier = butin
                if (wgt <= 0f) continue;
                total += wgt; if (!b.alive) got += wgt;
            }
            return total <= 0f ? 0f : got / total;
        }
        public boolean deployZoneOk(float x, float z) {
            // 45 zone selon la forme réelle du royaume adverse.
            if (x < -21f || x > 21f || z < -17f || z > 16f) return false;
            float nx = x / 17f, nz = (z + 5f) / 12f;
            float r = (float) Math.sqrt(nx * nx + nz * nz);
            double a = Math.atan2(nz, nx);
            switch (layout) {
                case 0: return Math.abs(x) / 19f + Math.abs(z + 5f) / 13f >= 1f;
                case 1: return Math.abs(x) >= 14.5f || z <= -17f || z >= 7.5f;
                case 2: return Math.abs(x) >= 18.5f || z <= -14.5f || z >= 4.5f;
                case 3: return r >= 0.92f && !(Math.abs(x) < 5.5f && z > -16f && z < 6f);
                case 8: return r >= 0.72f + 0.28f * Math.abs(Math.sin(a * 2.5));
                case 9: return z >= 6.5f || Math.abs(x) >= 16f - Math.max(0f, z + 5f) * 0.55f || z <= -16f;
                case 10: return r >= 1.02f || (z > 2f && Math.abs(x) < 7f);
                default: return r >= 1.0f;
            }
        }
        public boolean townHallDown() {
            for (Building b : buildings) if (b.townHall) return !b.alive;
            return false;
        }
        public int stars() {
            int d = destruction();
            return d >= 100 ? 3 : (d >= 50 && townHallDown()) ? 2 : (d >= 50 || townHallDown()) ? 1 : 0;
        }
        public int secondsLeft() { return Math.max(0, (int)Math.ceil(duration - elapsed)); }

        public boolean deploySelected(float x, float z) {
            if (finished || paused || selected < 0 || selected >= hand.size()) return false;
            CardDef card = hand.get(selected);
            if (mana < card.cost) { message = "Mana insuffisant pour " + card.name + " (" + card.cost + ")."; return false; }
            x = Math.max(-21f, Math.min(21f, x)); z = Math.max(-17f, Math.min(16f, z));
            if (!card.spell && !deployZoneOk(x, z)) {
                message = "Déploie sur le périmètre cyan autour de ce royaume " + shapeName45() + ".";
                return false;
            }
            mana -= card.cost; started = true; deployed++;
            if (card.spell) castSpell(card, x, z);
            else {
                for (int i = 0; i < card.count; i++) {
                    Unit u = new Unit();
                    u.friendly = true; u.hero = card.hero; u.siege = card.siege; u.flying = card.flying;
                    u.cardArt = card.visualIndex; u.element = card.element; u.name = card.name; u.petStage = card.petStage; u.petId = card.petId;
                    u.glbLineage = card.glbLineage; u.glbStage = card.glbStage; // 37 pet réel
                    double a = i * Math.PI * 2 / Math.max(1, card.count);
                    u.x = x + (float)Math.cos(a) * (card.count > 1 ? 1.15f : 0);
                    u.z = z + (float)Math.sin(a) * (card.count > 1 ? 0.8f : 0);
                    u.maxHp = u.hp = card.hp; u.dps = card.dps;
                    u.speed = (card.siege ? 1.05f : card.flying ? 2.55f : card.hero ? 1.85f : 2.05f)
                            * (modPetsRapides47 ? 1.15f : 1f); // 47 modificateur réel
                    u.range = card.siege ? 6.8f : card.flying ? 3.4f : 1.45f;
                    u.phase = rng.nextFloat() * 6.28f;
                    u.deployDelay45 = card.deployDelay45 * (modPetsRapides47 ? 0.7f : 1f);
                    u.skill45 = card.skill45; u.skillPower45 = card.skillPower45;
                    u.skillKind45 = card.skillKind45; u.skillCooldown45 = 4f;
                    units.add(u);
                }
                effects.add(new Effect(x, z, 3.2f, 0.9f, 15, 0xFF22D3EE));
                message = card.name + " arrive dans " + String.format(java.util.Locale.FRANCE, "%.1f", card.deployDelay45) + " s, puis sa compétence " + card.skill45 + " se chargera.";
                replay.add(Math.round(elapsed) + "s — " + card.name + " déployé sur le périmètre de la base.");
                if (listener != null) listener.onRaidSound("deploy");
            }
            // 39 chaque pet possédé se déploie une fois par raid.
            hand.remove(selected);
            if (selected >= hand.size()) selected = Math.max(0, hand.size() - 1);
            return true;
        }

        private void castSpell(CardDef card, float x, float z) {
            int art = card.art;
            effects.add(new Effect(x, z, art == 12 ? 5.5f : 4.6f, 1.25f, art - 8, 0xFFFFD54F));
            replay.add(Math.round(elapsed) + "s — Sort " + card.name + " lancé sur la base ennemie.");
            if (listener != null) listener.onRaidSound(art == 8 || art == 11 ? "explosion" : "ultimate");
            if (art == 10 || art == 12 || art == 15) {
                for (Unit u : units) if (u.alive && u.friendly && dist(u.x, u.z, x, z) < 6f) {
                    if (art == 10) u.hp = Math.min(u.maxHp, u.hp + 650);
                    if (art == 12) u.hp = Math.min(u.maxHp * 1.35f, u.hp + 420);
                    if (art == 15 && u.hp < u.maxHp * 0.45f) u.hp = u.maxHp * 0.8f;
                }
                message = card.name + " protège et renforce tes unités.";
                return;
            }
            float dmg = 520 + card.level * 95 + (art == 8 ? 420 : art == 11 ? 300 : 0);
            for (Building b : buildings) if (b.alive && dist(b.x, b.z, x, z) < 5.2f + b.radius) damageBuilding(b, dmg);
            for (Unit u : units) if (u.alive && !u.friendly && dist(u.x, u.z, x, z) < 5.4f) damageUnit(u, dmg * 0.9f);
            message = card.name + " frappe la base ennemie !";
        }

        public boolean useSkill45(int petId) {
            Unit hero = null;
            for (Unit u : units) if (u.alive && u.friendly && u.petId == petId) { hero = u; break; }
            if (hero == null) { message = "Ce pet n'est pas encore déployé."; return false; }
            if (hero.deployDelay45 > 0) {
                message = hero.name + " arrive dans " + String.format(java.util.Locale.FRANCE, "%.1f", hero.deployDelay45) + " s.";
                return false;
            }
            if (hero.skillCooldown45 > 0) {
                message = hero.skill45 + " de " + hero.name + " prête dans "
                        + String.format(java.util.Locale.FRANCE, "%.1f", hero.skillCooldown45) + " s.";
                return false;
            }
            hero.skillCooldown45 = 12f; hero.ultimate = 0;
            float power = (float) hero.skillPower45;
            effects.add(new Effect(hero.x, hero.z, 7f, 1.5f, 14, 0xFFFF7043));
            if (hero.skillKind45 == 1) {
                for (Unit u : units) if (u.alive && u.friendly)
                    u.hp = Math.min(u.maxHp, u.hp + 260f * power);
            } else if (hero.skillKind45 == 2) {
                for (Unit u : units) if (u.alive && u.friendly) u.shield45 = 5f;
            } else if (hero.skillKind45 == 3) {
                hero.rage45 = 6f;
                for (Unit u : units) if (u.alive && u.friendly) u.rage45 = Math.max(u.rage45, 4f);
            } else {
                for (Building b : buildings) if (b.alive && dist(b.x, b.z, hero.x, hero.z) < 8.5f)
                    damageBuilding(b, 330f * power);
                for (Unit u : units) if (u.alive && !u.friendly && dist(u.x, u.z, hero.x, hero.z) < 8.5f)
                    damageUnit(u, 300f * power);
            }
            message = "✦ " + hero.skill45 + " de " + hero.name + " !";
            replay.add(Math.round(elapsed) + "s — " + hero.skill45 + " (" + hero.name + ").");
            if (listener != null) listener.onRaidSound("ultimate");
            return true;
        }
        public boolean useUltimate() {
            for (Unit u : units) if (u.alive && u.friendly && u.deployDelay45 <= 0
                    && u.skillCooldown45 <= 0) return useSkill45(u.petId);
            message = "Compétences en charge : attends la fin du délai de tes pets.";
            return false;
        }

        private static float dist(float ax, float az, float bx, float bz) {
            float dx = ax - bx, dz = az - bz; return (float)Math.sqrt(dx * dx + dz * dz);
        }
        private void damageBuilding(Building b, float dmg) {
            if (!b.alive) return;
            b.hp -= dmg;
            if (b.hp <= 0) {
                b.hp = 0; b.alive = false;
                effects.add(new Effect(b.x, b.z, b.radius * 2.4f, 1.1f, 0, 0xFFFF7043));
                replay.add(Math.round(elapsed) + "s — " + b.name + " détruit (" + destruction() + "%).");
                if (listener != null) listener.onRaidSound("explosion");
            }
        }
        private void damageUnit(Unit u, float dmg) {
            if (!u.alive || u.deployDelay45 > 0) return;
            if (u.shield45 > 0) dmg *= 0.35f;
            u.hp -= dmg;
            if (u.hp <= 0) { u.hp = 0; u.alive = false; effects.add(new Effect(u.x, u.z, 2.2f, 0.7f, 12, 0xFFAB47BC)); }
        }

        public void update(float rawDt) {
            if (finished || paused) return;
            float dt = Math.min(0.05f, Math.max(0f, rawDt)) * speedMul;
            if (started) elapsed += dt;
            mana = Math.min(10f, mana + dt * (elapsed > 120 ? 0.72f : 0.48f) * (modElixir47 ? 1.6f : 1f)); // 47 élixir double (borné)
            defenderTimer -= dt;
            if (started && defenderTimer <= 0 && elapsed < 150) {
                defenderTimer = 24f;
                int aliveDef = 0; for (Unit u : units) if (u.alive && !u.friendly) aliveDef++;
                if (aliveDef < 7) { spawnDefender(rng.nextInt(4)); message = "Des défenseurs sortent de l'habitat ennemi !"; }
            }
            // Tours et défenses tirent de vrais projectiles.
            for (Building b : buildings) {
                if (!b.alive || b.dps <= 0) continue;
                b.cooldown -= dt;
                Unit best = null; float bd = 999;
                for (Unit u : units) if (u.alive && u.friendly && u.deployDelay45 <= 0) {
                    float d = dist(b.x, b.z, u.x, u.z);
                    if (d < b.range && d < bd) { bd = d; best = u; }
                }
                if (best != null && b.cooldown <= 0) {
                    b.cooldown = 0.85f;
                    Projectile p = new Projectile();
                    p.x = b.x; p.y = 3.6f; p.z = b.z; p.tx = best.x; p.ty = 1.2f; p.tz = best.z;
                    p.speed = 13f; p.damage = b.dps * 0.85f; p.friendly = false; p.unit = best; p.color = 0xFFFF7043;
                    projectiles.add(p);
                    if (listener != null) listener.onRaidSound("tower");
                }
            }
            // Unités : ciblage, déplacement, attaque.
            for (Unit u : units) {
                if (!u.alive) continue;
                u.cooldown -= dt; u.phase += dt * 7f;
                if (u.deployDelay45 > 0) { u.deployDelay45 -= dt; continue; }
                if (u.skillCooldown45 > 0) u.skillCooldown45 -= dt;
                if (u.shield45 > 0) u.shield45 -= dt;
                if (u.rage45 > 0) u.rage45 -= dt;
                if (u.friendly) u.ultimate = u.skillCooldown45 <= 0 ? 100f
                        : Math.min(99f, (1f - u.skillCooldown45 / 12f) * 100f);
                if (u.friendly) {
                    Unit enemy = nearestEnemy(u, u.siege ? 0f : 7.5f);
                    if (enemy != null) { fightUnit(u, enemy, dt); continue; }
                    Building b = nearestBuilding(u);
                    if (b == null) continue;
                    float d = dist(u.x, u.z, b.x, b.z) - b.radius;
                    if (d > u.range) moveToward(u, b.x, b.z, dt);
                    else if (u.cooldown <= 0) {
                        u.cooldown = u.siege ? 1.5f : 0.8f;
                        if (u.siege || u.flying) fire(u, b, null, u.dps * (u.siege ? 1.6f : 0.85f));
                        else damageBuilding(b, u.dps * 0.8f * (u.rage45 > 0 ? 1.6f : 1f));
                        if (u.hero) u.ultimate = Math.min(100f, u.ultimate + 9f);
                    }
                } else {
                    Unit enemy = nearestFriendly(u, 13f);
                    if (enemy != null) fightUnit(u, enemy, dt);
                    else moveToward(u, 0, 5.5f, dt * 0.45f);
                }
            }
            // Projectiles.
            for (int i = projectiles.size() - 1; i >= 0; i--) {
                Projectile p = projectiles.get(i);
                float dx = p.tx - p.x, dy = p.ty - p.y, dz = p.tz - p.z;
                float d = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
                float step = p.speed * dt;
                if (d <= step || d < 0.25f) {
                    if (p.building != null) damageBuilding(p.building, p.damage);
                    if (p.unit != null) damageUnit(p.unit, p.damage);
                    effects.add(new Effect(p.tx, p.tz, p.splash ? 3.4f : 1.5f, 0.45f, 13, p.color));
                    projectiles.remove(i);
                } else { p.x += dx / d * step; p.y += dy / d * step; p.z += dz / d * step; }
            }
            for (int i = effects.size() - 1; i >= 0; i--) {
                effects.get(i).ttl -= dt;
                if (effects.get(i).ttl <= 0) effects.remove(i);
            }
            if (destruction() >= 100 || elapsed >= duration) finish();
        }

        private Unit nearestEnemy(Unit u, float maxDist) {
            Unit best = null; float bd = maxDist;
            for (Unit e : units) if (e.alive && !e.friendly) {
                float d = dist(u.x, u.z, e.x, e.z);
                if (d < bd) { bd = d; best = e; }
            }
            return best;
        }
        private Unit nearestFriendly(Unit u, float maxDist) {
            Unit best = null; float bd = maxDist;
            for (Unit e : units) if (e.alive && e.friendly) {
                float d = dist(u.x, u.z, e.x, e.z);
                if (d < bd) { bd = d; best = e; }
            }
            return best;
        }
        private Building nearestBuilding(Unit u) {
            Building best = null; float bd = 999;
            for (Building b : buildings) if (b.alive) {
                float score = dist(u.x, u.z, b.x, b.z);
                if (b.kind == 7) score += u.siege ? 8f : 1.5f; // 36 murs = obstacle, pas cible prioritaire
                if (b.kind == 1) score -= 1.2f;
                if (score < bd) { bd = score; best = b; }
            }
            return best;
        }
        private void moveToward(Unit u, float tx, float tz, float dt) {
            float dx = tx - u.x, dz = tz - u.z, d = (float)Math.sqrt(dx * dx + dz * dz);
            if (d < 0.05f) return;
            float step = u.speed * dt;
            u.x += dx / d * Math.min(step, d); u.z += dz / d * Math.min(step, d);
            // Séparation douce, sans reconstruire la scène.
            for (Unit o : units) if (o != u && o.alive) {
                float dd = dist(u.x, u.z, o.x, o.z);
                if (dd > 0.01f && dd < 0.85f) { u.x += (u.x - o.x) / dd * 0.018f; u.z += (u.z - o.z) / dd * 0.018f; }
            }
        }
        private void fightUnit(Unit u, Unit enemy, float dt) {
            float d = dist(u.x, u.z, enemy.x, enemy.z);
            if (d > u.range) moveToward(u, enemy.x, enemy.z, dt);
            else if (u.cooldown <= 0) {
                u.cooldown = 0.8f;
                if (u.flying || u.siege) fire(u, null, enemy, u.dps * 0.85f);
                else damageUnit(enemy, u.dps * 0.8f * (u.rage45 > 0 ? 1.6f : 1f));
                if (u.hero && u.friendly) u.ultimate = Math.min(100f, u.ultimate + 11f);
            }
        }
        private void fire(Unit u, Building b, Unit target, float dmg) {
            Projectile p = new Projectile();
            p.x = u.x; p.y = u.flying ? 3.2f : 1.8f; p.z = u.z;
            p.tx = b != null ? b.x : target.x; p.ty = b != null ? 2.2f : 1.2f; p.tz = b != null ? b.z : target.z;
            p.speed = 12f; p.damage = dmg; p.friendly = u.friendly; p.building = b; p.unit = target;
            p.splash = u.siege; p.color = u.friendly ? 0xFF22D3EE : 0xFFFF7043;
            projectiles.add(p);
            if (listener != null) listener.onRaidSound("projectile");
        }

        public void surrender() { if (!finished) { message = "Retraite : aucun pet perdu, revanche disponible."; finish(); } }
        private void finish() {
            if (finished) return;
            finished = true;
            replay.add("Fin du raid : " + destruction() + "% détruit, " + stars() + " étoile(s), " + deployed + " carte(s) déployée(s).");
            if (listener != null && !resultSent) { resultSent = true; listener.onRaidFinished(this); }
        }
    }

    /** Assets haute résolution chargés progressivement, cache borné. */
    public static final class Assets {
        private final Context context;
        private final ExecutorService loader = Executors.newSingleThreadExecutor();
        private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(24, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 28; }
        };
        private final Map<String, String> resolved = new HashMap<>();
        public Assets(Context context) { this.context = context.getApplicationContext(); }

        public Bitmap bitmap(String group, int index, int maxSize) {
            String key = group + "/" + index + "/" + maxSize;
            synchronized (cache) { Bitmap b = cache.get(key); if (b != null) return b; }
            String path = resolve(group, index);
            if (path == null) return null;
            Bitmap b = decodeSampled(path, maxSize);
            if (b != null) synchronized (cache) { cache.put(key, b); }
            return b;
        }
        public void preload(final String group, final int index, final int maxSize, final Runnable done) {
            loader.execute(() -> { bitmap(group, index, maxSize); if (done != null) done.run(); });
        }
        private String resolve(String group, int index) {
            String key = group + "/" + index;
            if (resolved.containsKey(key)) return resolved.get(key);
            String[] preferred = null;
            if ("biomes".equals(group)) preferred = new String[]{
                "raid25/biomes/biome_void.webp", "raid25/biomes/biome_magma.webp",
                "raid25/biomes/biome_abyss.webp", "raid25/biomes/biome_celestial.webp"};
            if (preferred != null && index >= 0 && index < preferred.length) {
                try (InputStream in = context.getAssets().open(preferred[index])) {
                    resolved.put(key, preferred[index]); return preferred[index];
                } catch (Throwable ignored) {}
            }
            String[] candidates = {
                "raid25/" + group + "/" + singular(group) + String.format("%02d.webp", index),
                "raid25/" + group + "/" + String.format("%02d.webp", index),
                "raid25/" + group + "/" + singular(group) + index + ".webp",
                "raid25/" + group + "/" + index + ".webp",
                "raid25/" + group + "/" + singular(group) + String.format("%02d.jpg", index),
                "raid25/" + group + "/" + String.format("%02d.jpg", index)
            };
            for (String p : candidates) {
                try (InputStream in = context.getAssets().open(p)) {
                    resolved.put(key, p); return p;
                } catch (Throwable ignored) {}
            }
            // Dernier recours : lister le dossier et prendre l'index trié.
            try {
                String[] files = context.getAssets().list("raid25/" + group);
                if (files != null && files.length > 0) {
                    java.util.Arrays.sort(files);
                    String p = "raid25/" + group + "/" + files[Math.floorMod(index, files.length)];
                    resolved.put(key, p); return p;
                }
            } catch (Throwable ignored) {}
            resolved.put(key, null); return null;
        }
        private String singular(String group) {
            if ("cards".equals(group)) return "card";
            if ("biomes".equals(group)) return "biome";
            if ("buildings".equals(group)) return "building";
            if ("effects".equals(group)) return "effect";
            if ("pets_hd".equals(group)) return "pet";
            return group;
        }
        private Bitmap decodeSampled(String path, int maxSize) {
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = context.getAssets().open(path)) { BitmapFactory.decodeStream(in, null, bounds); }
                int sample = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSize) sample *= 2;
                BitmapFactory.Options opt = new BitmapFactory.Options();
                opt.inSampleSize = sample; opt.inPreferredConfig = Bitmap.Config.ARGB_8888;
                try (InputStream in = context.getAssets().open(path)) { return BitmapFactory.decodeStream(in, null, opt); }
            } catch (Throwable ignored) { return null; }
        }
    }

    /** Musiques et sons originaux du pack raid25, repli silencieux. */
    public static final class Audio {
        private final Context context;
        private MediaPlayer music;
        private SoundPool pool;
        private final Map<String, Integer> sounds = new HashMap<>();
        private String currentMusic = "";
        private boolean enabled = true;
        public Audio(Context context) {
            this.context = context.getApplicationContext();
            try {
                pool = new SoundPool.Builder().setMaxStreams(8)
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
                for (String n : new String[]{"deploy","projectile","explosion","loot","victory","defeat","ultimate","tower"}) {
                    String path = findAudio("raid25/sfx/sfx_" + n); if (path == null) path = findAudio("raid25/sfx/" + n);
                    if (path != null) try (AssetFileDescriptor afd = context.getAssets().openFd(path)) {
                        sounds.put(n, pool.load(afd, 1));
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) { pool = null; }
        }
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
            if (!enabled) stopMusic();
        }
        public void playMusic(String name) {
            if (!enabled || name.equals(currentMusic)) return;
            String path = findAudio("raid25/audio/music_" + name); if (path == null) path = findAudio("raid25/audio/" + name);
            if (path == null) return;
            stopMusic();
            try {
                music = new MediaPlayer();
                try (AssetFileDescriptor afd = context.getAssets().openFd(path)) {
                    music.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                }
                music.setLooping(true); music.setVolume(0.42f, 0.42f); music.prepare(); music.start();
                currentMusic = name;
            } catch (Throwable ignored) { stopMusic(); }
        }
        public void play(String name) {
            if (!enabled || pool == null) return;
            Integer id = sounds.get(name);
            if (id != null) try { pool.play(id, 0.75f, 0.75f, 1, 0, 1f); } catch (Throwable ignored) {}
        }
        public void pause() { try { if (music != null && music.isPlaying()) music.pause(); } catch (Throwable ignored) {} }
        public void resume() { try { if (enabled && music != null) music.start(); } catch (Throwable ignored) {} }
        public void stopMusic() {
            currentMusic = "";
            try { if (music != null) { music.stop(); music.release(); } } catch (Throwable ignored) {}
            music = null;
        }
        private String findAudio(String base) {
            for (String ext : new String[]{".wav", ".ogg", ".mp3", ".flac"}) {
                try (InputStream in = context.getAssets().open(base + ext)) { return base + ext; }
                catch (Throwable ignored) {}
            }
            return null;
        }
    }
}
