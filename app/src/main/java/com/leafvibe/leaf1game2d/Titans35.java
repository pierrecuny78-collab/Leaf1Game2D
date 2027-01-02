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
 * Titans35 — pets IA massifs originaux proches des références gacha anime
 * de Pierre (armures, écailles, ailes, griffes, engrenages, chaînes,
 * planètes, orbes, duo yin-yang) + mécanismes complétés des autres jeux :
 * génétique IV/nature, meubles, conditions d'évolution, sets de runes,
 * bannière spark, presets, recherche, garnison, saison, production,
 * combat d'action avec esquive en temps réel.
 * Design 100 x 64 paysage. Aucun asset copié.
 */
public final class Titans35 {
    public interface Callback { void onCommand(String op, JSONObject extra); }
    private Callback cb; private JSONObject st; private Context ctx;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private float u = 10f, ux = 10f, ox = 0f, oy = 0f, vw = 0f, vh = 0f; // 36 pleine largeur/hauteur
    private int tab = 0, titan = 20, parentA = 0, parentB = 20, furnItem = 0;
    private long cineStart = 0; private String cineSkill = "";
    private final Map<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(48, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,Bitmap> e){return size()>80;}
    }; // 36 cache borné (64 titans + fonds)
    private static final String[] TABS = {"🐲 Titans", "⚔️ Action", "🧬 Génome", "🔮 Runes/Bannière", "🏰 Royaume+"};
    private static final String[] SKILLS = {"Orbes élémentaires", "Chaînes cosmiques", "Engrenages du destin",
            "Planètes en orbite", "Griffes de cristal", "Harmonie yin-yang"};
    private static final String[] FURN = {"🛋️ Canapé", "🪴 Plante", "📚 Bibliothèque", "🛏️ Lit",
            "🪟 Fenêtre", "🎹 Piano", "🧸 Peluche", "💎 Cristal"};

    private static final class Btn { RectF r; Runnable act;
        Btn(float x,float y,float w,float h,Runnable a){r=new RectF(x,y,x+w,y+h);act=a;} }
    private final List<Btn> btns = new ArrayList<>();

    // Combat d'action temps réel
    private boolean fighting = false, sent = false;
    private float px = 50f, php = 100f, ehp = 100f, energy = 0f;
    private long fightStart = 0, lastTick = 0, dodgeUntil = 0, atkCd = 0;
    private int dodges = 0, hits = 0, enemy = 17;
    private final List<float[]> shots = new ArrayList<>(); // x,y,vy
    private long nextShot = 0;

    public void setContext(Context c){ctx=c;}
    public void setCallback(Callback c){cb=c;}
    public void setState(JSONObject s){st=s;
        if(s!=null){JSONObject g=s.optJSONObject("genome");
            if(g!=null){parentA=g.optInt("parent_a",parentA);parentB=g.optInt("parent_b",parentB);}}}
    public void open(){tab=0;fighting=false;}

    private Bitmap loadSampled(String path,int maxDim){ // 36 inSampleSize
        Bitmap b=cache.get(path); if(b!=null||ctx==null)return b;
        try{
            BitmapFactory.Options bounds=new BitmapFactory.Options();
            bounds.inJustDecodeBounds=true;
            try(InputStream in=ctx.getAssets().open(path)){BitmapFactory.decodeStream(in,null,bounds);}
            int sample=1;
            while(Math.max(bounds.outWidth,bounds.outHeight)/(sample*2)>=maxDim)sample*=2;
            BitmapFactory.Options opts=new BitmapFactory.Options(); opts.inSampleSize=sample;
            try(InputStream in=ctx.getAssets().open(path)){b=BitmapFactory.decodeStream(in,null,opts);}
        }catch(Throwable ignored){b=null;}
        if(b!=null)cache.put(path,b); return b;
    }
    public Bitmap pet(int i){
        return loadSampled("anime35/pets/pet"+String.format("%02d",Math.floorMod(i,64))+".webp",512);
    }
    public Bitmap bg(String n){
        return loadSampled("anime35/bg/"+n+".webp",1280);
    }
    private float X(float x){return ox+x*ux;} private float Y(float y){return oy+y*u;}
    private void panel(Canvas c,float x,float y,float w,float h,int col){
        p.setStyle(Paint.Style.FILL);p.setColor(col);
        c.drawRoundRect(new RectF(X(x),Y(y),X(x+w),Y(y+h)),1.1f*u,1.1f*u,p);
        p.setStyle(Paint.Style.STROKE);p.setColor(0xFFFFD54F);p.setStrokeWidth(0.14f*u);
        c.drawRoundRect(new RectF(X(x),Y(y),X(x+w),Y(y+h)),1.1f*u,1.1f*u,p);
        p.setStyle(Paint.Style.FILL);}
    private void text(Canvas c,String s,float x,float y,float size,int col,Paint.Align al,boolean bold){
        p.setColor(col);p.setTextSize(size*u);p.setTextAlign(al);
        p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        p.setShadowLayer(size*u*0.14f,0,size*u*0.07f,0xCC000000);
        c.drawText(s==null?"":s,X(x),Y(y),p);p.clearShadowLayer();}
    private String fit(String s,float maxW,float size){p.setTextSize(size*u);
        if(s==null)return ""; if(p.measureText(s)<=maxW*ux)return s;
        String o=s; while(o.length()>2&&p.measureText(o+"…")>maxW*ux)o=o.substring(0,o.length()-1);
        return o+"…";}
    private void btn(Canvas c,float x,float y,float w,float h,String label,int col,Runnable act){
        btns.add(new Btn(x,y,w,h,act));panel(c,x,y,w,h,col);
        float size=Math.min(2.9f,h*0.42f);
        text(c,fit(label,w-1f,size),x+w/2,y+h/2+size*0.36f,size,Color.WHITE,Paint.Align.CENTER,true);}
    private void hot(float x,float y,float w,float h,Runnable a){btns.add(new Btn(x,y,w,h,a));}
    private void sprite(Canvas c,Bitmap b,float cx,float cy,float size){
        if(b==null)return;float sc=Math.min(size/Math.max(1,b.getWidth()),size/Math.max(1,b.getHeight()));
        float dw=b.getWidth()*sc,dh=b.getHeight()*sc;
        c.drawBitmap(b,null,new RectF(X(cx)-dw/2*u,Y(cy)-dh/2*u,X(cx)+dw/2*u,Y(cy)+dh/2*u),p);}
    private void drawBg(Canvas c,String name,float dim){
        Bitmap b=bg(name);
        if(b!=null){float sc=Math.max(vw/b.getWidth(),vh/b.getHeight()); // 36 cover pleine zone
            float dw=b.getWidth()*sc,dh=b.getHeight()*sc;
            c.drawBitmap(b,null,new RectF((vw-dw)/2f,(vh-dh)/2f,(vw+dw)/2f,(vh+dh)/2f),p);}
        p.setColor((int)(dim*255)<<24|0x05030D);c.drawRect(X(0),Y(0),X(100),Y(64),p);}
    private void cmd(String id,int choice,int quality){
        if(cb==null)return;JSONObject e=new JSONObject();
        try{e.put("id",id);e.put("choice",choice);e.put("quality",quality);}catch(Exception ignored){}
        cb.onCommand("feature35",e);}
    private void cmdExtra(JSONObject e){if(cb!=null)cb.onCommand("feature35",e);}

    public void draw(Canvas c,float wPx,float hPx,long now){
        btns.clear();u=hPx/64f;ux=wPx/100f;vw=wPx;vh=hPx;ox=0f;oy=0f; // 36 pleine zone au-dessus nav
        drawBg(c,tab==4?"kingdom":"battle",tab==0?0.18f:0.45f);
        text(c,"🐲 TITANS 35 — IA anime massifs",2,5.6f,4.1f,Color.WHITE,Paint.Align.LEFT,true);
        int total=st==null?0:st.optInt("total");
        text(c,"64 titans originaux • "+total+" actions systèmes",2,9.2f,2.6f,0xFFFFE58A,Paint.Align.LEFT,true);
        for(int i=0;i<TABS.length;i++){final int t=i;
            btn(c,1.5f+i*19.6f,10.2f,18.8f,5f,TABS[i],tab==i?0xE6AD1457:0xCC1B1035,
                ()->{tab=t;fighting=false;});}
        if(tab==0)drawTitans(c,now);else if(tab==1)drawAction(c,now);
        else if(tab==2)drawGenome(c,now);else if(tab==3)drawRunes(c,now);
        else drawKingdom(c,now);
    }

    private void drawTitans(Canvas c,long now){
        // Grand titan focal + cinématique d'attaque
        long cine=now-cineStart;
        float lunge=cine<900?(float)Math.sin(cine/900f*Math.PI)*7f:0f;
        float bob=(float)Math.sin(now/480.0)*0.7f;
        sprite(c,pet(titan),34+lunge,39+bob,46f);
        if(cine<1400){
            float pr=cine/1400f;
            sprite(c,pet((titan+13)%64),34+lunge+pr*34f,34+bob-pr*8f,13f+pr*8f);
            text(c,"✦ "+cineSkill+" ✦",50,19,4.2f,0xFFFFE58A,Paint.Align.CENTER,true);
        }
        panel(c,58,17,40.5f,20,0xD9120A2E);
        text(c,"Titan n°"+(titan+1)+" / 64",60,22,3.6f,Color.WHITE,Paint.Align.LEFT,true);
        text(c,fit("Armures, écailles, ailes, griffes, engrenages, chaînes, planètes et orbes — original, sans copie.",37,2.5f),
            60,26.5f,2.5f,0xFFE7E5FF,Paint.Align.LEFT,false);
        text(c,"Compétence : "+SKILLS[titan%SKILLS.length],60,31,2.7f,0xFFFFE58A,Paint.Align.LEFT,true);
        btn(c,60,33,17,5.5f,"◀ Précédent",0xCC3949AB,()->titan=Math.floorMod(titan-1,64));
        btn(c,79,33,17.5f,5.5f,"Suivant ▶",0xCC3949AB,()->titan=(titan+1)%64);
        btn(c,58,39,40.5f,7f,"⚔️ ATTAQUE CINÉMATIQUE",0xE6AD1457,()->{
            cineStart=System.currentTimeMillis();cineSkill=SKILLS[titan%SKILLS.length];});
        btn(c,58,47.5f,19.5f,6f,"☯️ Duo yin-yang",0xCC6D28D9,()->{titan=20;cineStart=System.currentTimeMillis();
            cineSkill="Harmonie yin-yang";cmd("duo_trial",0,80);});
        btn(c,79,47.5f,19.5f,6f,"🎲 Titan mystère",0xCC00695C,()->titan=(int)(Math.random()*64));
        // Rangée de vignettes touchables
        for(int i=0;i<8;i++){final int idx=Math.floorMod(titan-3+i,64);
            float x=2+i*12.2f;panel(c,x,55,11.4f,8,idx==titan?0xE6AD1457:0xAA120A2E);
            sprite(c,pet(idx),x+5.7f,59,10.5f);hot(x,55,11.4f,8,()->titan=idx);}
    }

    private void startFight(long now){fighting=true;sent=false;px=50;php=100;ehp=100;energy=0;
        dodges=0;hits=0;shots.clear();fightStart=now;lastTick=now;nextShot=now+700;
        enemy=(int)(Math.random()*64);}
    private void drawAction(Canvas c,long now){
        if(!fighting){
            sprite(c,pet(titan),30,40,42f);sprite(c,pet(enemy),72,36,36f);
            text(c,"Combat d'action : déplace-toi, esquive les orbes, attaque et déclenche l'ultime !",
                50,18,3f,Color.WHITE,Paint.Align.CENTER,true);
            btn(c,34,52,32,7.5f,"⚔️ COMMENCER LE DUEL",0xE6AD1457,()->startFight(now));
            return;
        }
        float dt=Math.min(0.05f,(now-lastTick)/1000f);lastTick=now;
        // Ennemi tire des orbes
        if(now>nextShot&&ehp>0){shots.add(new float[]{18+(float)Math.random()*64,24,16+(float)Math.random()*10});
            nextShot=now+650-(long)Math.min(300,(now-fightStart)/60);}
        sprite(c,pet(enemy),50,29,34f);
        boolean dodging=now<dodgeUntil;
        sprite(c,pet(titan),px,52+(dodging?-2.5f:0),24f);
        p.setColor(0xFFFFD54F);
        for(int i=shots.size()-1;i>=0;i--){float[] s=shots.get(i);s[1]+=s[2]*dt;
            sprite(c,pet((enemy+7)%64),s[0],s[1],6.5f);
            if(s[1]>50&&s[1]<56&&Math.abs(s[0]-px)<6){
                if(dodging){dodges++;energy=Math.min(100,energy+18);}
                else{php-=11;hits++;}
                shots.remove(i);}
            else if(s[1]>63)shots.remove(i);}
        // Barres PV / énergie
        panel(c,8,16.5f,36,3.4f,0xCC0A0618);p.setColor(0xFFEF5350);
        c.drawRect(X(8.3f),Y(16.8f),X(8.3f+35.4f*Math.max(0,ehp)/100f),Y(19.6f),p);
        text(c,"Ennemi "+Math.max(0,(int)ehp)+" PV",26,15.8f,2.6f,Color.WHITE,Paint.Align.CENTER,true);
        panel(c,56,16.5f,36,3.4f,0xCC0A0618);p.setColor(0xFF66BB6A);
        c.drawRect(X(56.3f),Y(16.8f),X(56.3f+35.4f*Math.max(0,php)/100f),Y(19.6f),p);
        text(c,"Toi "+Math.max(0,(int)php)+" PV • esquives "+dodges,74,15.8f,2.6f,Color.WHITE,Paint.Align.CENTER,true);
        panel(c,30,60.5f,40,2.6f,0xCC0A0618);p.setColor(0xFFAB47BC);
        c.drawRect(X(30.3f),Y(60.8f),X(30.3f+39.4f*energy/100f),Y(62.8f),p);
        btn(c,1.5f,52,13,8,"◀",0xCC3949AB,()->px=Math.max(10,px-11));
        btn(c,85.5f,52,13,8,"▶",0xCC3949AB,()->px=Math.min(90,px+11));
        btn(c,15.5f,52,15,8,"💨 Esquive",0xCC00695C,()->{dodgeUntil=System.currentTimeMillis()+650;
            px=Math.max(10,Math.min(90,px+(px<50?14:-14)));});
        btn(c,69.5f,52,15,8,"⚔️ Attaque",0xE6AD1457,()->{
            long n=System.currentTimeMillis();if(n<atkCd)return;atkCd=n+450;
            ehp-=7+Math.random()*6;energy=Math.min(100,energy+12);});
        btn(c,42,52,16,8,energy>=100?"🌟 ULTIME !":"Ultime "+(int)energy+"%",
            energy>=100?0xE6EF6C00:0xCC475569,()->{if(energy>=100){energy=0;ehp-=34;
                cineStart=System.currentTimeMillis();cineSkill=SKILLS[titan%SKILLS.length];}});
        if((ehp<=0||php<=0||now-fightStart>90000)&&!sent){
            sent=true;fighting=false;
            int score=(int)Math.max(0,(100-Math.max(0,ehp))*40+dodges*180+Math.max(0,php)*20-hits*60);
            JSONObject e=new JSONObject();
            try{e.put("id","action_result");e.put("score",score);
                e.put("win",ehp<=0?1:0);e.put("dodges",dodges);}catch(Exception ignored){}
            cmdExtra(e);
        }
    }

    private void drawGenome(Canvas c,long now){
        JSONObject g=st==null?null:st.optJSONObject("genome");
        sprite(c,pet(parentA),17,34,30f);sprite(c,pet(parentB),83,34,30f);
        text(c,"Parent A • "+(g==null?"":g.optString("nature_a")),17,52,2.8f,Color.WHITE,Paint.Align.CENTER,true);
        text(c,"Parent B • "+(g==null?"":g.optString("nature_b")),83,52,2.8f,Color.WHITE,Paint.Align.CENTER,true);
        btn(c,4,54,12,6,"A ◀",0xCC3949AB,()->{parentA=Math.floorMod(parentA-1,64);sendParents();});
        btn(c,17,54,12,6,"A ▶",0xCC3949AB,()->{parentA=(parentA+1)%64;sendParents();});
        btn(c,71,54,12,6,"B ◀",0xCC6D28D9,()->{parentB=Math.floorMod(parentB-1,64);sendParents();});
        btn(c,84,54,12,6,"B ▶",0xCC6D28D9,()->{parentB=(parentB+1)%64;sendParents();});
        panel(c,31,17,38,36,0xE6120A2E);
        text(c,"🧬 IV hérités (avant élevage)",50,21.5f,3.2f,0xFFFFE58A,Paint.Align.CENTER,true);
        JSONArray ivs=g==null?null:g.optJSONArray("ivs");
        for(int i=0;i<6;i++){JSONObject e=ivs==null?null:ivs.optJSONObject(i);
            String line=e==null?"—":e.optString("stat")+" : A "+e.optInt("parent_a")+
                " • B "+e.optInt("parent_b")+" → enfant "+e.optInt("child_min")+"–31 (55%)";
            text(c,line,50,26+i*3.6f,2.6f,Color.WHITE,Paint.Align.CENTER,false);}
        boolean lock=g!=null&&g.optInt("nature_lock")>0;
        btn(c,33,47.6f,34,5.2f,lock?"🔒 Nature A verrouillée":"🔓 Verrouiller nature A",
            lock?0xE6AD1457:0xCC3949AB,()->cmd("nature_lock",0,80));
        btn(c,31,53.2f,38,5.4f,"🥚 Œuf génétique • 120 🍖",0xE6AD1457,()->cmd("genome_hatch",0,85));
        // Conditions d'évolution
        btn(c,31,59f,38,5f,"Évolution : "+(st==null?"":st.optString("evo_cond_name"))+" — touche pour éprouver",
            0xCC0A0618,()->cmd("evo_condition",(st==null?0:st.optInt("evo_cond")+1)%6,80)); // 36 zone >=~5u, au-dessus nav
    }
    private void sendParents(){JSONObject e=new JSONObject();
        try{e.put("id","genome_parents");e.put("a",parentA);e.put("b",parentB);}catch(Exception ignored){}
        cmdExtra(e);}

    private void drawRunes(Canvas c,long now){
        sprite(c,pet((titan+21)%64),18,40,38f);
        panel(c,36,17,62,20,0xE6120A2E);
        text(c,"🔮 Set : "+(st==null?"":st.optString("rune_set_name"))+
            " • puissance "+(st==null?0:st.optInt("rune_power"))+"%",
            67,22,3.2f,0xFFFFE58A,Paint.Align.CENTER,true);
        String[] sets={"Aucun","Feuille 2","Tempête 2","Titan 4","Cosmos 4"};
        for(int i=0;i<5;i++){final int s=i;
            btn(c,37.5f+i*12.2f,25,11.4f,6,sets[i],0xCC3949AB,()->cmd("rune_set",s,80));}
        btn(c,48,32.5f,38,5.5f,"🎲 Reroll sous-stats • 3 💎",0xCC6D28D9,
            ()->cmd("rune_reroll",0,55+(int)(Math.random()*45)));
        panel(c,36,40,62,20,0xE6120A2E);
        int spark=st==null?0:st.optInt("spark"),pity=st==null?0:st.optInt("pity");
        text(c,"✨ Bannière ciblée — spark "+spark+"/30 • pitié "+pity+"/10",
            67,45,3.2f,0xFFFFE58A,Paint.Align.CENTER,true);
        panel(c,40,47,54,3,0xCC0A0618);p.setColor(0xFFFFD54F);
        c.drawRect(X(40.3f),Y(47.3f),X(40.3f+53.4f*Math.min(30,spark)/30f),Y(49.7f),p);
        btn(c,38,52,28,6.5f,"Invocation ciblée • 12 💎",0xE6AD1457,
            ()->cmd("banner_pull",0,40+(int)(Math.random()*60)));
        btn(c,68,52,28,6.5f,spark>=30?"👑 Échanger spark":"Spark "+spark+"/30",
            spark>=30?0xE6EF6C00:0xCC475569,()->cmd("banner_spark",0,90));
        text(c,"Presets d'équipe (sauver / charger) :",18,51.8f,2.8f,Color.WHITE,Paint.Align.CENTER,true);
        for(int i=0;i<3;i++){final int s=i;
            btn(c,3+i*11,53,10.4f,5f,"💾 "+(i+1),0xCC00695C,()->cmd("preset_save",s,80));}
        for(int i=0;i<3;i++){final int s=i;
            btn(c,3+i*11,58.4f,10.4f,5f,"Charger "+(i+1),0xCC3949AB,()->cmd("preset_load",s,80));} // 36 >=5u
    }

    private void drawKingdom(Canvas c,long now){
        // Meubles grille 6x4
        panel(c,1.5f,17,44,34,0xD9120A2E);
        text(c,"🛋️ Maison — confort "+(st==null?0:st.optInt("comfort")),23.5f,21,3f,
            0xFFFFE58A,Paint.Align.CENTER,true);
        Map<Integer,Integer> furn=new HashMap<>();
        JSONArray fa=st==null?null:st.optJSONArray("furniture");
        if(fa!=null)for(int i=0;i<fa.length();i++){JSONObject e=fa.optJSONObject(i);
            if(e!=null)try{furn.put(Integer.parseInt(e.optString("cell")),e.optInt("item"));}catch(Exception ignored){}}
        for(int r=0;r<4;r++)for(int col=0;col<6;col++){final int cell=r*6+col;
            float x=3+col*7.1f,y=23+r*6.4f;
            panel(c,x,y,6.6f,5.9f,furn.containsKey(cell)?0xE66D28D9:0xAA241B4D);
            if(furn.containsKey(cell))text(c,FURN[furn.get(cell)%8].substring(0,2),
                x+3.3f,y+4.1f,3.4f,Color.WHITE,Paint.Align.CENTER,true);
            hot(x,y,6.6f,5.9f,()->{JSONObject e=new JSONObject();
                try{e.put("id","furniture_place");e.put("choice",furnItem);e.put("cell",cell);}
                catch(Exception ignored){}cmdExtra(e);});}
        btn(c,1.5f,52,21,6,"Meuble : "+FURN[furnItem],0xCC3949AB,
            ()->furnItem=(furnItem+1)%8);
        btn(c,24,52,21.5f,6,"🧹 Tout ranger",0xCC475569,()->cmd("furniture_clear",0,80));
        // Recherche arbre à prérequis
        panel(c,47,17,51.5f,20,0xD9120A2E);
        text(c,"🔬 Arbre de recherche (prérequis)",72.5f,21,3f,0xFFFFE58A,Paint.Align.CENTER,true);
        JSONArray ra=st==null?null:st.optJSONArray("research");
        for(int i=0;i<6;i++){final int node=i;JSONObject e=ra==null?null:ra.optJSONObject(i);
            String label=e==null?"Recherche "+(i+1):e.optString("name")+" niv."+e.optInt("level");
            btn(c,48.5f+(i%3)*16.6f,23+(i/3)*6.5f,15.8f,5.8f,label,
                0xCC1565C0,()->cmd("research",node,80));}
        // Garnison + saison + production
        panel(c,47,38.5f,51.5f,22.5f,0xD9120A2E);
        JSONObject gar=st==null?null:st.optJSONObject("garrison");
        text(c,"🛡️ Garnison avant "+(gar==null?0:gar.optInt("avant"))+
            " • ailes "+(gar==null?0:gar.optInt("ailes"))+
            " • arrière "+(gar==null?0:gar.optInt("arriere")),
            72.5f,42.5f,2.8f,Color.WHITE,Paint.Align.CENTER,true);
        String[] roles={"Avant","Ailes","Arrière"};
        for(int i=0;i<3;i++){final int r=i;
            btn(c,48.5f+i*16.6f,44,15.8f,5.5f,"+ "+roles[r],0xCC00695C,()->cmd("garrison",r,80));}
        JSONObject prod=st==null?null:st.optJSONObject("production");
        text(c,"⛏️ Minerai "+(prod==null?0:prod.optInt("minerai"))+" → lingots "+
            (prod==null?0:prod.optInt("lingots"))+" → armes "+(prod==null?0:prod.optInt("armes"))+
            " → équipées "+(prod==null?0:prod.optInt("equipes")),
            72.5f,52.4f,2.7f,0xFFFFE58A,Paint.Align.CENTER,true);
        String[] steps={"Miner","Fondre","Forger","Équiper"};
        for(int i=0;i<4;i++){final int s=i;
            btn(c,48.5f+i*12.4f,53.4f,11.8f,5f,steps[i],0xCC6D28D9,()->cmd("production",s,80));}
        btn(c,1.5f,58.8f,44,5.2f,"🏆 Saison de ligue "+((st==null?0:st.optInt("season"))+1)+
            " • "+(st==null?0:st.optInt("season_points"))+" pts — réclamer",
            0xE6AD1457,()->cmd("season_claim",0,70+(int)(Math.random()*30)));
        btn(c,47,58.8f,51.5f,5.2f,"🌅 Fin de saison (28 jours) — récompense + reset",
            0xCC475569,()->cmd("season_reset",0,80));
    }

    public boolean touch(float xPx,float yPx,float wPx,float hPx,long now){
        u=hPx/64f;ux=wPx/100f;vw=wPx;vh=hPx;ox=0f;oy=0f;
        float x=xPx/ux,y=yPx/u;
        for(int i=btns.size()-1;i>=0;i--){Btn b=btns.get(i);
            if(b.r.contains(x,y)){b.act.run();return true;}}
        return false;
    }
}
