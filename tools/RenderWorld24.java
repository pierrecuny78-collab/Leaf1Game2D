import com.leafvibe.leaf1game2d.World3DGeometry;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;
public class RenderWorld24 {
 static class Tri { double[] x=new double[3],y=new double[3]; double z; Color c; }
 public static void main(String[] a) throws Exception {
  java.util.List<World3DGeometry.Entity> e=new ArrayList<>();
  String[][] base={{"hotel_ville","Hôtel de ville Leaf","0","-15"},{"murs","Murs","-14","16"},{"murs","Murs","14","16"},{"portes","Portes","0","18"},{"tours_defense","Tour","-19","-7"},{"tours_defense","Tour","19","-7"},{"caserne","Caserne","-16","4"},{"autel_heros","Autel","16","4"},{"entrepot_or","Or","-9","-12"},{"entrepot_nourriture","Grenier","9","-12"},{"laboratoire","Labo","-20","-16"},{"musee","Musée","20","-16"},{"habitat_leaf","Habitat Leaf","-10","10"},{"portail_guilde","Guilde","10","10"},{"sanctuaire","Sanctuaire","0","-23"},{"cristal","Cristal","21","12"},{"forge","Forge","-21","12"},{"boutique","Boutique","-21","-2"},{"nurserie","Nurserie","21","-2"}};
  for(int i=0;i<base.length;i++){String id=base[i][0];String kind=id.contains("tours")?"tower":id.equals("habitat_leaf")?"habitat":"building";e.add(new World3DGeometry.Entity(90000+i,kind,id,base[i][1],Float.parseFloat(base[i][2]),Float.parseFloat(base[i][3]),3,i%10,i%4));}
  for(int i=0;i<6;i++){double an=i*Math.PI/3+.35;e.add(new World3DGeometry.Entity(90200+i,"habitat","habitat"+i,"Habitat "+i,(float)Math.cos(an)*25f,(float)Math.sin(an)*20f,2,i,i%4));}
  String[] vil={"maison","ferme","atelier","marche","route","deco","puits","ecole"};
  for(int i=0;i<vil.length;i++){double an=2.35+i*.30;e.add(new World3DGeometry.Entity(96000+i,"building","village_"+vil[i],vil[i],(float)Math.cos(an)*25f,(float)Math.sin(an)*22.5f,2,(i+2)%10,i%4));}
  for(int i=0;i<6;i++)e.add(new World3DGeometry.Entity(97000+i,"pet16","pet"+i,"Pet "+i,-12+i*4.8f,13.5f+(i%2)*2,1+i%10,i,i));
  e.add(new World3DGeometry.Entity(97600,"boss16","titan_leaf","Titan Leaf",0,-20,5,0,0));
  World3DGeometry.Mesh m=World3DGeometry.buildStatic(e,90000,2,2,0,7,0);
  java.util.List<World3DGeometry.Pet> pets=new ArrayList<>();
  for(int i=0;i<5;i++){World3DGeometry.Pet p=new World3DGeometry.Pet(1234+i*777,i*2,Math.min(9,i*2),i*3,-8+i*4,7+(i%2)*3);p.scale*=1.25f;pets.add(p);}
  World3DGeometry.Mesh dyn=World3DGeometry.buildDynamic(pets,2,2);
  BufferedImage im=new BufferedImage(1600,900,BufferedImage.TYPE_INT_RGB);Graphics2D g=im.createGraphics();
  g.setPaint(new GradientPaint(0,0,new Color(18,4,42),0,900,new Color(4,20,48)));g.fillRect(0,0,1600,900);
  Random r=new Random(24);for(int i=0;i<220;i++){g.setColor(new Color(255,255,255,90+r.nextInt(150)));int s=r.nextInt(3)+1;g.fillRect(r.nextInt(1600),r.nextInt(430),s,s);}
  g.setColor(new Color(103,232,249,120));g.setStroke(new BasicStroke(3));g.drawOval(1180,45,250,250);g.setColor(new Color(255,213,79,100));g.drawOval(1210,75,190,190);
  java.util.List<Tri> tris=new ArrayList<>();
  addMesh(tris,m);addMesh(tris,dyn);
  tris.sort(Comparator.comparingDouble(t->-t.z)); // far first
  for(Tri t:tris){int[] xs={(int)t.x[0],(int)t.x[1],(int)t.x[2]};int[] ys={(int)t.y[0],(int)t.y[1],(int)t.y[2]};g.setColor(t.c);g.fillPolygon(xs,ys,3);}
  g.dispose();ImageIO.write(im,"png",new File(a[0]));System.out.println("triangles="+(m.triangles()+dyn.triangles())+" out="+a[0]);
 }
 static void addMesh(java.util.List<Tri> out,World3DGeometry.Mesh m){
  float[] d=m.data;double yaw=0.65,pitch=0.82,dist=52;
  double ex=Math.sin(yaw)*Math.cos(pitch)*dist, ey=2+Math.sin(pitch)*dist, ez=Math.cos(yaw)*Math.cos(pitch)*dist;
  double fx=-ex,fy=1.5-ey,fz=-ez;double fl=Math.sqrt(fx*fx+fy*fy+fz*fz);fx/=fl;fy/=fl;fz/=fl;
  double rx=-fz,ry=0,rz=fx;double rl=Math.sqrt(rx*rx+rz*rz);rx/=rl;rz/=rl; // cross(forward, up) normalized-ish
  double ux=ry*fz-rz*fy,uy=rz*fx-rx*fz,uz=rx*fy-ry*fx;
  for(int i=0;i+32<d.length;i+=33){Tri t=new Tri();double zsum=0;boolean bad=false;
   for(int v=0;v<3;v++){int o=i+v*11;double x=d[o]-ex,y=d[o+1]-ey,z=d[o+2]-ez;
    double xc=x*rx+y*ry+z*rz, yc=x*ux+y*uy+z*uz, zc=x*fx+y*fy+z*fz;
    if(zc<1){bad=true;break;}
    double persp=864/zc;t.x[v]=800+xc*persp;t.y[v]=450-yc*persp;zsum+=zc;
    if(t.x[v]<-400||t.x[v]>2000||t.y[v]<-400||t.y[v]>1300)bad=true;}
   if(bad)continue;t.z=zsum/3;int o=i;double nx=d[o+3],ny=d[o+4],nz=d[o+5];
   double light=.55+.55*Math.max(0,nx*-.45+ny*.82+nz*.35);light=Math.round(light*4)/4.0;
   int rr=clamp(d[o+6]*255*light),gg=clamp(d[o+7]*255*light),bb=clamp(d[o+8]*255*light);
   t.c=new Color(rr,gg,bb);out.add(t);}
 }
 static int clamp(double v){return Math.max(0,Math.min(255,(int)v));}
}
