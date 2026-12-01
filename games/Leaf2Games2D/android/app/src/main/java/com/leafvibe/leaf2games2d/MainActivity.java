package com.leafvibe.leaf2games2d;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.RectF;
import android.widget.Toast;
import org.json.JSONObject;

public class MainActivity extends Activity {
    GameView gameView;
    int profile = 0;
    boolean introPending = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        chooseProfile();
    }
    void chooseProfile() {
        String[] names={"Profil 1","Profil 2","Profil 3"};
        new AlertDialog.Builder(this).setTitle("LEAF2GAMES2D — Choisir une sauvegarde")
          .setItems(names,(d,which)->startProfile(which))
          .setCancelable(false).show();
    }
    void startProfile(int slot) {
        profile=slot+1;
        SharedPreferences p=getSharedPreferences("leaf2games2d_profiles",MODE_PRIVATE);
        String key="profile_"+profile;
        String saved=p.getString(key,null);
        GameBridge.nativeNewGame();
        gameView=new GameView();
        if(saved!=null){GameBridge.nativeRestore(saved);gameView.refresh();}
        else introPending=true;
        setContentView(gameView);
        if(introPending)new AlertDialog.Builder(this).setTitle("Bienvenue à Brumefeuille")
          .setMessage("Ton aventure commence dans la Prairie des Origines. Explore, récolte des ressources, trouve des œufs et fais grandir ton premier compagnon.")
          .setPositiveButton("Commencer",(d,w)->{introPending=false;gameView.invalidate();}).show();
    }
    @Override protected void onPause() {
        if(gameView!=null) {
            try { getSharedPreferences("leaf2games2d_profiles",MODE_PRIVATE).edit()
              .putString("profile_"+profile,GameBridge.nativeSnapshot()).apply(); } catch(Exception ignored) {}
        }
        super.onPause();
    }

    final class GameView extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        JSONObject data=new JSONObject();
        float scale,ox,oy,joyX=64,joyY=190,nubX=64,nubY=190;
        boolean joystick=false,inventory=false,mapScreen=false;
        int activePointer=-1,lastDx=0,lastDy=0;
        final Handler moveHandler=new Handler(Looper.getMainLooper());
        final Runnable repeatMove=new Runnable(){public void run(){if(joystick&&(lastDx!=0||lastDy!=0)){GameBridge.nativeMove(lastDx,lastDy);refresh();invalidate();moveHandler.postDelayed(this,150);}}};
        GameView(){super(MainActivity.this);setFocusable(true);refresh();}
        void refresh(){try{data=new JSONObject(GameBridge.nativeSnapshot());}catch(Exception ignored){}}
        int val(String k,int d){return data.optInt(k,d);}
        void rect(Canvas c,float x,float y,float w,float h,int color){p.setColor(color);c.drawRect(x,y,x+w,y+h,p);}
        void round(Canvas c,float x,float y,float w,float h,float r,int color){p.setColor(color);c.drawRoundRect(new RectF(x,y,x+w,y+h),r,r,p);}
        void text(Canvas c,String s,float x,float y,float z,int color){p.setColor(color);p.setTextSize(z);p.setFakeBoldText(true);c.drawText(s,x,y,p);p.setFakeBoldText(false);}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);canvas.drawColor(Color.rgb(10,20,29));
            scale=Math.min(getWidth()/480f,getHeight()/270f);ox=(getWidth()-480*scale)/2f;oy=(getHeight()-270*scale)/2f;
            canvas.save();canvas.translate(ox,oy);canvas.scale(scale,scale);
            drawWorld(canvas);drawHud(canvas);drawControls(canvas);if(inventory)drawInventory(canvas);if(mapScreen)drawMap(canvas);canvas.restore();
        }
        void drawWorld(Canvas c){
            rect(c,12,38,456,190,0xFF173B35);
            for(int y=0;y<16;y++)for(int x=0;x<30;x++){
                int col=((x*7+y*11)%5==0)?0xFF397B50:(((x+y)%3==0)?0xFF347449:0xFF2F6D46);
                if((x>=10&&x<=13&&y>=0&&y<=5)||(x>=11&&x<=14&&y==6))col=0xFF397F9A;
                if((x>=5&&x<=24&&y>=10&&y<=11)||(x>=17&&x<=18&&y>=8))col=0xFF96784C;
                rect(c,16+x*14,44+y*9,14,9,col);
                if((x*13+y*3)%17==0)rect(c,19+x*14,46+y*9,2,2,0xFF8BBE69);
            }
            for(int[] t:new int[][]{{3,2},{5,5},{25,2},{27,5},{3,12},{26,12}}){
                rect(c,16+t[0]*14+5,44+t[1]*9+5,4,8,0xFF69452F);
                round(c,16+t[0]*14,44+t[1]*9-5,14,13,5,0xFF1E573A);
                rect(c,16+t[0]*14+3,44+t[1]*9-2,4,3,0xFF4F9856);
            }
            drawEgg(c,16+23*14+7,44+7*9+4);
            drawResource(c,16+15*14+7,44+8*9+4,0xFF6ACB87);
            drawResource(c,16+7*14+7,44+11*9+4,0xFFB88A5C);
            drawResource(c,16+19*14+7,44+12*9+4,0xFF9DA9B3);
            drawCreature(c,16+19*14+7,44+4*9+4,0xFF9A8BE8);
            int px=val("x",7),py=val("y",5);
            round(c,16+px*14+2,44+py*9+6,10,4,3,0x66000000);
            rect(c,16+px*14+4,44+py*9,6,6,0xFFFFD29B);
            rect(c,16+px*14+3,44+py*9-2,8,3,0xFF5C382D);
            rect(c,16+px*14+3,44+py*9+6,3,4,0xFF4A9DDB);rect(c,16+px*14+7,44+py*9+6,3,4,0xFF3474B4);
            if(val("creatures",0)>0){drawCompanion(c,16+(px+1)*14+7,44+py*9+4,val("evolutionStage",0));text(c,"MOUSSE NIV."+val("creatureLevel",1),16+(px+1)*14-7,44+py*9-6,6,0xFFFFFFFF);}
            round(c,20,202,120,17,6,0xCC10251F);text(c,"PRAIRIE DES ORIGINES",27,214,8,0xFFE7F5D7);
        }
        void drawResource(Canvas c,float x,float y,int color){round(c,x-5,y-4,10,8,2,color);rect(c,x-2,y-7,4,3,0xFFD8E9B5);}
        void drawCompanion(Canvas c,float x,float y,int stage){int color=stage>=3?0xFFFFB85C:(stage>=2?0xFF9C8BE8:(stage>=1?0xFF61CFE0:0xFFB7E46B));drawCreature(c,x,y,color);if(stage>0){rect(c,x-5,y-11,3,5,0xFFFFD76A);rect(c,x+2,y-11,3,5,0xFFFFD76A);}if(stage>1){rect(c,x-9,y-3,3,5,0xFFE9F4FF);rect(c,x+6,y-3,3,5,0xFFE9F4FF);}if(stage>2){rect(c,x-3,y-14,6,3,0xFFFFE17A);}}
        void drawEgg(Canvas c,float x,float y){p.setColor(0xFFFFD76A);c.drawOval(x-4,y-6,x+4,y+6,p);rect(c,x-2,y-2,4,2,0xFFFFF4C4);}
        void drawCreature(Canvas c,float x,float y,int color){p.setColor(color);c.drawOval(x-6,y-5,x+6,y+6,p);rect(c,x-4,y-7,3,3,0xFFFFFFFF);rect(c,x+2,y-7,3,3,0xFFFFFFFF);rect(c,x-3,y-6,1,2,0xFF18252A);rect(c,x+3,y-6,1,2,0xFF18252A);}
        void drawHud(Canvas c){
            round(c,12,8,456,25,8,0xFF10232B);text(c,"LEAF",20,25,12,0xFF75D99A);
            text(c,"BRUMEFEUILLE",58,24,9,0xFFEAF4E9);text(c,"P"+profile+" NIV."+val("level",1),190,24,9,0xFFFFD166);
            text(c,"✦"+val("coins",0),270,24,9,0xFFFFD166);text(c,"ŒUFS "+val("eggs",0),325,24,8,0xFFFFE6A3);
            text(c,"ESPRITS "+val("creatures",0),390,24,8,0xFFBDEB9C);
            round(c,15,234,130,7,3,0xFF253C45);round(c,15,234,130*val("xp",0)/100f,7,3,0xFF63C78B);
            text(c,"XP "+val("xp",0)+"/100",15,251,8,0xFFBCE8CB);
            round(c,155,234,95,7,3,0xFF253C45);round(c,155,234,95*val("health",100)/100f,7,3,0xFFE36F65);
            text(c,"PV "+val("health",100),155,251,8,0xFFF4C4BE);
        }
        void button(Canvas c,float x,float y,float w,float h,String label,int color){round(c,x,y+2,w,h,7,0xFF08151A);round(c,x,y,w,h,7,color);text(c,label,x+5,y+h/2+3,8,0xFFFFFFFF);}
        void drawControls(Canvas c){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(0xAAE2F4DF);c.drawCircle(joyX,joyY,33,p);p.setStyle(Paint.Style.FILL);
            p.setColor(0xCC6FA58A);c.drawCircle(nubX,nubY,13,p);
            button(c,345,174,55,27,"COLLECT",0xFFB27A36);button(c,405,174,61,27,"ÉCLORE",0xFF527E53);
            button(c,345,205,55,24,"COMBAT",0xFF8A5361);button(c,405,205,61,24,"SAC",0xFF456C86);
            button(c,95,174,55,24,"DONJON",0xFF76569B);button(c,155,174,48,24,"MAPS",0xFF397C91);
            button(c,208,174,64,24,"ÉVÉN.",0xFF9A6B39);button(c,278,174,62,24,"COOP",0xFF3D7780);
        }
        void drawMap(Canvas c){round(c,65,35,350,195,10,0xF0192931);text(c,"CARTE DE BRUMEFEUILLE",92,58,14,0xFFFFD76A);
            button(c,88,75,90,35,"PRAIRIE",0xFF397C55);button(c,195,75,90,35,"FORET",0xFF386C50);
            button(c,302,75,90,35,"FALAISES",0xFF786A58);button(c,88,125,90,35,"GLACIERE",0xFF4A8299);
            text(c,"Les nouvelles régions se débloquent avec ta progression.",92,184,9,0xFFEAF4E9);button(c,330,198,70,22,"FERMER",0xFF456C86);}
        void drawInventory(Canvas c){
            round(c,115,45,250,165,10,0xF0192931);text(c,"SAC & COMPAGNONS",135,66,13,0xFFFFD76A);
            text(c,"Œufs : "+val("eggs",0),135,91,11,0xFFFFE6A3);
            text(c,"Bois : "+val("wood",0)+"    Pierre : "+val("stone",0),135,113,10,0xFFE3EBD9);
            text(c,"Herbes : "+val("herbs",0)+"    Pièces : "+val("coins",0),135,133,10,0xFFE3EBD9);
            if(val("creatures",0)>0){drawCompanion(c,155,164,val("evolutionStage",0));text(c,data.optString("creatureName","Mousse")+" — NIV."+val("creatureLevel",1),176,168,10,0xFFBDEB9C);
              text(c,"Rareté : "+data.optString("creatureRarity","commune").toUpperCase(),135,184,8,0xFFFFD76A);
              text(c,"Évolution aux niveaux 10 / 20 / 30...",135,196,8,0xFFFFFFFF);}
            else text(c,"Aucun compagnon : fais éclore un œuf.",135,168,9,0xFFFFFFFF);
            button(c,300,184,48,18,"FERMER",0xFF456C86);
        }
        void moveFromJoystick(float x,float y){
            float dx=x-joyX,dy=y-joyY,dist=(float)Math.sqrt(dx*dx+dy*dy),max=26;
            if(dist>max){dx=dx/dist*max;dy=dy/dist*max;}
            nubX=joyX+dx;nubY=joyY+dy;
            int mx=Math.abs(dx)<9?0:(dx<0?-1:1),my=Math.abs(dy)<9?0:(dy<0?-1:1);
            lastDx=mx;lastDy=my;if(mx!=0||my!=0){moveHandler.removeCallbacks(repeatMove);GameBridge.nativeMove(mx,my);refresh();invalidate();moveHandler.postDelayed(repeatMove,180);}else{moveHandler.removeCallbacks(repeatMove);}
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
            int a=e.getActionMasked(),idx=e.getActionIndex();
            if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){
                if(!inventory&&!mapScreen&&x<92&&y>145){joystick=true;activePointer=e.getPointerId(idx);moveFromJoystick(x,y);return true;}
                return true;
            }
            if(a==MotionEvent.ACTION_MOVE&&joystick){
                int i=e.findPointerIndex(activePointer);if(i>=0)moveFromJoystick((e.getX(i)-ox)/scale,(e.getY(i)-oy)/scale);return true;
            }
            if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){
                if(joystick&&e.getPointerId(idx)==activePointer){joystick=false;activePointer=-1;moveHandler.removeCallbacks(repeatMove);nubX=joyX;nubY=joyY;lastDx=lastDy=0;invalidate();return true;}
                if(mapScreen){if(x>315&&y>190)mapScreen=false;}
                else if(inventory){if(x>285&&y>178)inventory=false;}
                else if(x>400&&y>200){inventory=true;}
                else if(x>340&&y>170&&y<204){if(x>400)GameBridge.nativeHatch();else GameBridge.nativeCollect();}
                else if(x>340&&y>=204&&x<402)GameBridge.nativeBattle();
                else if(x>90&&x<155&&y>165&&y<205){GameBridge.nativeDungeon();refresh();Toast.makeText(MainActivity.this,val("level",1)<3?"Donjon verrouillé : niveau 3 requis":"Étage du donjon : "+val("dungeonFloor",0),Toast.LENGTH_SHORT).show();}
                else if(x>=155&&x<205&&y>165&&y<205){mapScreen=true;}
                else if(x>=205&&x<278&&y>165&&y<205){GameBridge.nativeEvent();refresh();Toast.makeText(MainActivity.this,"Jetons d’événement : "+val("eventTokens",0)+" (20 pièces par participation)",Toast.LENGTH_SHORT).show();}
                else if(x>=278&&x<342&&y>165&&y<205){new AlertDialog.Builder(MainActivity.this).setTitle("Session privée").setMessage("Le serveur multijoueur n’est pas encore déployé. Les profils solo restent disponibles hors ligne.").setPositiveButton("OK",null).show();}
                refresh();invalidate();return true;
            }
            return true;
        }
    }
}
