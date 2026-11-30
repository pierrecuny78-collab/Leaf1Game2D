package com.leafvibe.leaf2games2d;
import android.app.Activity;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Color;
public class MainActivity extends Activity {
 @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);setContentView(new GameView());}
 final class GameView extends View {
  final Paint p=new Paint();
  GameView(){super(MainActivity.this);setFocusable(true);}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);c.drawColor(Color.rgb(17,35,43));
   float cell=Math.min(getWidth()/30f,getHeight()/16f),ox=(getWidth()-cell*30)/2,oy=(getHeight()-cell*16)/2;
   p.setColor(Color.rgb(48,91,67));c.drawRect(ox,oy,ox+cell*30,oy+cell*16,p);
   for(int y=0;y<16;y++)for(int x=0;x<30;x++){p.setColor(((x+y)%2==0)?0xFF376F50:0xFF3B7654);c.drawRect(ox+x*cell,oy+y*cell,ox+(x+1)*cell,oy+(y+1)*cell,p);}
   int px=8,py=8,coins=0,xp=0,level=1;
   try{org.json.JSONObject j=new org.json.JSONObject(GameBridge.nativeSnapshot());px=j.getInt("x");py=j.getInt("y");coins=j.getInt("coins");xp=j.getInt("xp");level=j.getInt("level");}catch(Exception ignored){}
   p.setColor(0xFFFFD166);c.drawRect(ox+15*cell+cell*.25f,oy+8*cell+cell*.25f,ox+15*cell+cell*.75f,oy+8*cell+cell*.75f,p);
   p.setColor(0xFF68C7FF);c.drawRect(ox+px*cell+cell*.12f,oy+py*cell+cell*.12f,ox+(px+1)*cell-cell*.12f,oy+(py+1)*cell-cell*.12f,p);
   p.setColor(Color.WHITE);p.setTextSize(28);c.drawText("Leaf2Games2D   Niv. "+level+"   XP "+xp+"   Pieces "+coins,getWidth()*.04f,getHeight()*.08f,p);
   p.setTextSize(20);c.drawText("Touch gauche/droite/haut/bas pour bouger • touche le carré jaune pour récolter",getWidth()*.04f,getHeight()*.95f,p);
  }
  @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()==MotionEvent.ACTION_UP){float nx=e.getX()/getWidth(),ny=e.getY()/getHeight();if(nx>.35f&&nx<.65f&&ny>.35f&&ny<.65f)GameBridge.nativeCollect();else if(nx<.33f)GameBridge.nativeMove(-1,0);else if(nx>.67f)GameBridge.nativeMove(1,0);else if(ny<.5f)GameBridge.nativeMove(0,-1);else GameBridge.nativeMove(0,1);invalidate();return true;}return true;}
 }
}
