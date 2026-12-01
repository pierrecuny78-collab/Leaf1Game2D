package com.leafvibe.leaf2games2d;

import android.app.Activity;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
import android.graphics.RectF;
import org.json.JSONObject;

public class MainActivity extends Activity {
    GameView gameView;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        gameView = new GameView();
        setContentView(gameView);
        SharedPreferences prefs = getSharedPreferences("leaf2games2d_save", MODE_PRIVATE);
        String saved = prefs.getString("snapshot", null);
        if (saved != null) { GameBridge.nativeRestore(saved); gameView.refresh(); gameView.invalidate(); }
    }

    @Override protected void onPause() {
        if (gameView != null) {
            try { getSharedPreferences("leaf2games2d_save", MODE_PRIVATE).edit().putString("snapshot", GameBridge.nativeSnapshot()).apply(); }
            catch (Exception ignored) { }
        }
        super.onPause();
    }

    final class GameView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        JSONObject data = new JSONObject();
        float scale, ox, oy;
        GameView() { super(MainActivity.this); setFocusable(true); refresh(); }

        void refresh() {
            try { data = new JSONObject(GameBridge.nativeSnapshot()); }
            catch (Exception ignored) { }
        }
        int val(String key, int fallback) { return data.optInt(key, fallback); }
        void rect(Canvas c, float x, float y, float w, float h, int color) {
            p.setColor(color); c.drawRect(x,y,x+w,y+h,p);
        }
        void round(Canvas c,float x,float y,float w,float h,float r,int color) {
            p.setColor(color); c.drawRoundRect(new RectF(x,y,x+w,y+h),r,r,p);
        }
        void text(Canvas c,String s,float x,float y,float size,int color) {
            p.setColor(color); p.setTextSize(size); p.setFakeBoldText(true); c.drawText(s,x,y,p); p.setFakeBoldText(false);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(Color.rgb(10,20,29));
            scale=Math.min(getWidth()/480f,getHeight()/270f);
            ox=(getWidth()-480*scale)/2f; oy=(getHeight()-270*scale)/2f;
            canvas.save(); canvas.translate(ox,oy); canvas.scale(scale,scale);
            drawWorld(canvas); drawHud(canvas); drawControls(canvas);
            canvas.restore();
        }
        void drawWorld(Canvas c) {
            rect(c,12,38,456,190,0xFF173B35);
            // 30 x 16 pixel-art tile meadow with winding river and paths
            for(int y=0;y<16;y++) for(int x=0;x<30;x++) {
                int col=((x*7+y*11)%5==0)?0xFF397B50:(((x+y)%3==0)?0xFF347449:0xFF2F6D46);
                if ((x>=10&&x<=13&&y>=0&&y<=5) || (x>=11&&x<=14&&y==6)) col=0xFF397F9A;
                if ((x>=5&&x<=24&&y>=10&&y<=11) || (x>=17&&x<=18&&y>=8)) col=0xFF96784C;
                rect(c,16+x*14,44+y*9,14,9,col);
                if ((x*13+y*3)%17==0) rect(c,19+x*14,46+y*9,2,2,0xFF8BBE69);
            }
            // Ancient trees, rocks and bushes
            for(int[] t:new int[][]{{3,2},{5,5},{25,2},{27,5},{3,12},{26,12}}) {
                rect(c,16+t[0]*14+5,44+t[1]*9+5,4,8,0xFF69452F);
                round(c,16+t[0]*14,44+t[1]*9-5,14,13,5,0xFF1E573A);
                rect(c,16+t[0]*14+3,44+t[1]*9-2,4,3,0xFF4F9856);
            }
            // Golden egg, forest spirit and training slime
            drawEgg(c,16+15*14+7,44+8*9+4);
            drawCreature(c,16+23*14+7,44+7*9+4,0xFFB7E46B);
            drawCreature(c,16+19*14+7,44+4*9+4,0xFF9A8BE8);
            int px=val("x",7), py=val("y",5);
            // player shadow and 16-bit adventurer
            round(c,16+px*14+2,44+py*9+6,10,4,3,0x66000000);
            rect(c,16+px*14+4,44+py*9,6,6,0xFFFFD29B);
            rect(c,16+px*14+3,44+py*9-2,8,3,0xFF5C382D);
            rect(c,16+px*14+3,44+py*9+6,3,4,0xFF4A9DDB);
            rect(c,16+px*14+7,44+py*9+6,3,4,0xFF3474B4);
            // Location label
            round(c,20,202,120,17,6,0xCC10251F);
            text(c,"PRAIRIE DES ORIGINES",27,214,8,0xFFE7F5D7);
        }
        void drawEgg(Canvas c,float x,float y) {
            p.setColor(0xFFFFD76A); c.drawOval(x-4,y-6,x+4,y+6,p);
            rect(c,x-2,y-2,4,2,0xFFFFF4C4);
            p.setColor(0xFFFFF1B0); c.drawCircle(x,y-8,7,p);
        }
        void drawCreature(Canvas c,float x,float y,int color) {
            p.setColor(color); c.drawOval(x-6,y-5,x+6,y+6,p);
            rect(c,x-4,y-7,3,3,0xFFFFFFFF); rect(c,x+2,y-7,3,3,0xFFFFFFFF);
            rect(c,x-3,y-6,1,2,0xFF18252A); rect(c,x+3,y-6,1,2,0xFF18252A);
        }
        void drawHud(Canvas c) {
            round(c,12,8,456,25,8,0xFF10232B);
            text(c,"LEAF",20,25,12,0xFF75D99A);
            text(c,"BRUMEFEUILLE",58,24,9,0xFFEAF4E9);
            text(c,"NIV. "+val("level",1),190,24,10,0xFFFFD166);
            text(c,"✦ "+val("coins",0),255,24,10,0xFFFFD166);
            text(c,"ŒUFS "+val("eggs",0),320,24,9,0xFFFFE6A3);
            text(c,"ESPRITS "+val("creatures",0),382,24,9,0xFFBDEB9C);
            // XP and health bars
            round(c,15,234,130,7,3,0xFF253C45);
            round(c,15,234,130*val("xp",0)/100f,7,3,0xFF63C78B);
            text(c,"XP "+val("xp",0)+"/100",15,251,8,0xFFBCE8CB);
            round(c,155,234,95,7,3,0xFF253C45);
            round(c,155,234,95*val("health",100)/100f,7,3,0xFFE36F65);
            text(c,"PV "+val("health",100),155,251,8,0xFFF4C4BE);
            text(c,"COMBATS "+val("battles",0),265,246,8,0xFFC9D8D4);
        }
        void button(Canvas c,float x,float y,float w,float h,String label,int color) {
            round(c,x,y+2,w,h,7,0xFF08151A);
            round(c,x,y,w,h,7,color);
            text(c,label,x+7,y+h/2+3,9,0xFFFFFFFF);
        }
        void drawControls(Canvas c) {
            button(c,14,174,34,25,"◀",0xFF365D69);
            button(c,50,174,34,25,"▶",0xFF365D69);
            button(c,32,146,34,25,"▲",0xFF365D69);
            button(c,32,202,34,25,"▼",0xFF365D69);
            button(c,345,174,55,27,"AGIR",0xFFB27A36);
            button(c,405,174,61,27,"ÉCLORE",0xFF527E53);
            button(c,345,205,55,24,"COMBAT",0xFF8A5361);
            button(c,405,205,61,24,"SAC",0xFF456C86);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if(e.getAction()==MotionEvent.ACTION_UP) {
                float x=(e.getX()-ox)/scale, y=(e.getY()-oy)/scale;
                if(y>140 && x<90) {
                    if(x<49 && y>170) GameBridge.nativeMove(-1,0);
                    else if(x>=49 && y>170 && y<202) GameBridge.nativeMove(1,0);
                    else if(y<174) GameBridge.nativeMove(0,-1);
                    else GameBridge.nativeMove(0,1);
                } else if(x>340 && y>170 && y<204) {
                    if(x>400) GameBridge.nativeHatch(); else GameBridge.nativeCollect();
                } else if(x>340 && y>=204) {
                    if(x<402) GameBridge.nativeBattle();
                    else { GameBridge.nativeCollect(); }
                } else {
                    if(x<240) GameBridge.nativeMove(x<120?-1:1,0);
                    else GameBridge.nativeCollect();
                }
                refresh(); invalidate(); return true;
            }
            return true;
        }
    }
}
