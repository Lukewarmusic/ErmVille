import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

final class Hud {
    record Button(int x,int y,int w,int h,int action) {
        boolean contains(int a,int b){return a>=x&&b>=y&&a<x+w&&b<y+h;}
    }
    static final int PLAY=0,TITLE=1,PAUSE=2,BAG=3;
    static final int SURVIVAL=1,CREATIVE=2,RESUME=3,SWITCH=4,QUIT=5,QUALITY=6,PEACE=7,HOME=8,
                     BACK=9,NEXT=10,EQUIP=100,CRAFT=200;
    static final int INK=0x131e24,PAPER=0xfff4d2,MINT=0xbbe283,GOLD=0xffcf71,MUTED=0xb4c4bb;
    final BufferedImage sheet;
    final String[] names;
    final ArrayList<Button> buttons=new ArrayList<>();
    BufferedImage img;
    Graphics2D g;
    int width,cx,mx,my,scroll,screen=TITLE,hover,lastHash;
    boolean debug;
    Hud()throws IOException{
        try(var in=World.asset("items.png")){sheet=ImageIO.read(in);}
        try(var in=World.asset("names.txt")){names=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R");}
        names[0]="Hand";
    }
    void box(int x,int y,int w,int h,int rgb){g.setColor(new Color(rgb));g.fillRect(x,y,w,h);}
    void veil(int x,int y,int w,int h,int alpha){g.setColor(new Color(10,20,27,alpha));g.fillRect(x,y,w,h);}
    void text(String s,int x,int y,int size,int color,boolean center){
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,size));
        if(center)x-=g.getFontMetrics().stringWidth(s)/2;
        g.setColor(new Color(0,0,0,125));g.drawString(s,x,y+2);
        g.setColor(new Color(color));g.drawString(s,x,y);
    }
    void icon(int i,int x,int y,int size){
        int u=i%8*64,v=i/8*64;
        g.drawImage(sheet,x,y,x+size,y+size,u,v,u+64,v+64,null);
    }
    int action(){
        for(var b:buttons)if(b.contains(mx,my))return b.action;
        return -1;
    }
    boolean button(int x,int y,int w,int h,int action){
        Button b=new Button(x,y,w,h,action);buttons.add(b);
        boolean hit=b.contains(mx,my);
        if(hit)hover=action;
        return hit;
    }
    void panel(int x,int y,int w,int h){
        veil(x+4,y+6,w,h,110);box(x,y,w,h,INK);box(x+3,y+3,w-6,h-6,0x576d6a);
        box(x+5,y+5,w-10,h-10,0x233239);
    }
    void option(int id,int x,int y,int width,String label,int item){
        boolean over=button(x,y,width,54,id);
        box(x,y,width,54,INK);box(x+3,y+3,width-6,48,over?0x669343:0x415756);
        box(x+3,y+3,width-6,3,over?MINT:0x799089);box(x+3,y+47,width-6,4,over?0x3f642c:0x304446);
        if(item>=0)icon(item,x+12,y+7,38);
        text(label,x+(item<0?width/2:64),y+34,20,over?0xffffff:PAPER,item<0);
        if(item>=0)text("›",x+width-30,y+34,26,over?PAPER:MUTED,false);
    }
    void logo(int x,int y){
        int[][] chars={{31,16,16,30,16,16,31},{30,17,17,30,20,18,17},{17,27,21,21,17,17,17},
                       {17,17,17,17,17,10,4},{31,4,4,4,4,4,31},{16,16,16,16,16,16,31}};
        int[] order={0,1,2,3,4,5,5,0};
        for(int pass=0;pass<3;pass++)for(int k=0;k<8;k++)for(int j=0;j<7;j++)for(int i=0;i<5;i++){
            if((chars[order[k]][j]&(16>>i))==0)continue;
            int a=x+9*(k*6+i),b=y+j*9;
            if(pass==0)box(a-4,b-4,17,24,INK);
            if(pass==1)box(a,b+6,9,10,k<3?0x976431:0x477133);
            if(pass==2)box(a,b,9,9,k<3?(j<4?PAPER:GOLD):(j<4?0xdafa99:0x9dd765));
        }
    }
    void title(){
        g.setPaint(new GradientPaint(0,0,new Color(8,20,25,214),width*.68f,0,new Color(8,20,25,0)));
        g.fillRect(0,0,width,720);
        int x=width/13;
        logo(x,149);
        text("G R A S S L A N D S",x,258,16,PAPER,false);
        option(SURVIVAL,x,305,350,"Survival",28);
        option(CREATIVE,x,369,350,"Creative",63);
        option(QUIT,x,433,350,"Exit",38);
        text("WASD   Move       Mouse   Look       E   Inventory",x,652,16,PAPER,false);
    }
    void pause(World w,Renderer r){
        veil(0,0,width,720,117);int x=cx-186;
        panel(x-28,97,428,526);
        text("ErmVille",cx,153,30,PAPER,true);
        text(w.creative?"Creative":"Survival",cx,180,16,MINT,true);
        option(RESUME,x,203,372,"Resume",0);
        option(QUALITY,x,267,372,"Graphics    "+r.mode(),37);
        option(w.creative?HOME:PEACE,x,331,372,w.creative?"Return to spawn":"Peaceful    "+(w.peaceful?"On":"Off"),19);
        option(SWITCH,x,395,372,"Save and change world",1);
        option(QUIT,x,459,372,"Save and exit",15);
        text("WASD   Move     Space   Jump     Ctrl   Run",cx,548,15,MUTED,true);
        text(w.creative?"G   Flight     Space   Up     Shift   Down":"Hold left to mine     Right to place",cx,574,15,MUTED,true);
        text("E   Inventory     F3   Stats     F4   Graphics",cx,598,15,MUTED,true);
    }
    void inventory(World w){
        veil(0,0,width,720,114);int x=cx-454;
        panel(x,45,908,563);
        text(w.creative?"Creative palette":"Backpack",x+26,90,25,PAPER,false);
        text("E   Close",x+795,88,16,MUTED,false);
        int cols=w.creative?10:8,step=w.creative?86:53,n=0;
        int[] ids=w.creative?World.CATALOG:java.util.stream.IntStream.range(1,64).filter(i->w.inv[i]>0).toArray();
        for(int id:ids){
            int a=x+27+n%cols*step,b=119+n/cols*step,s=step-5;n++;
            boolean over=button(a,b,s,s,EQUIP+id);
            box(a,b,s,s,over?MINT:w.item()==id?GOLD:0x475954);
            box(a+2,b+2,s-4,s-4,over?0x58784c:INK);
            icon(id,a+5,b+5,s-10);
            if(!w.creative&&w.inv[id]>1)text(""+w.inv[id],a+s-19,b+s-4,14,PAPER,false);
        }
        if(!w.creative){
            if(n==0)text("Hold left click on a tree to collect logs.",x+28,149,17,MUTED,false);
            text(w.near(55)?"Kiln":w.near(16)?"Workbench":"Craft",x+472,90,25,GOLD,false);
            if(button(x+623,63,70,36,BACK))box(x+623,63,70,36,0x476254);
            if(button(x+697,63,70,36,NEXT))box(x+697,63,70,36,0x476254);
            text("Up",x+657,87,16,MUTED,true);text("Down",x+730,87,16,MUTED,true);
            for(int i=0;i<8;i++){
                int[] r=World.RECIPES[i+scroll];int a=x+473,b=117+58*i;
                boolean over=button(a,b,406,53,CRAFT+i+scroll),can=w.can(r);
                box(a,b,406,53,can?over?0x557a42:0x3a5b42:over?0x414d50:0x18252c);
                icon(r[0],a+5,b+6,40);
                text(names[r[0]]+(r[1]>1?"  ×"+r[1]:""),a+55,b+21,16,can?MINT:PAPER,false);
                StringJoiner cost=new StringJoiner("   ");
                for(int j=3;j<r.length;j+=2)cost.add(r[j+1]+" "+(r[j]<0?"Log":names[r[j]]));
                text(cost.toString(),a+55,b+42,14,MUTED,false);
                String state=can?"Make":World.tool(r[0])&&w.inv[r[0]]>0?"Owned":!w.near(r[2])?names[r[2]]:"";
                text(state,a+349,b+23,14,can?MINT:GOLD,true);
            }
        }
        int center=w.creative?cx:x+235;
        if(hover>=EQUIP&&hover<CRAFT)text(names[hover-EQUIP],center,534,20,GOLD,true);
        text(w.creative?"Click a block to equip it.   G toggles flight.":"Click an item to equip it.  Scroll for recipes.",center,568,16,MUTED,true);
    }
    void hearts(int hp){
        int[] mask={54,127,127,127,62,28,8};
        for(int k=0;k<8;k++)for(int j=0;j<7;j++)for(int i=0;i<7;i++)
            if((mask[j]&(1<<i))!=0)box(24+k*26+i*3,24+j*3,3,3,hp>2*k+(i>=4?1:0)?(i<3&&j==1?0xffc0a4:0xff5551):0x4a3436);
    }
    void bar(World w){
        for(int i=0;i<7;i++){
            int x=cx-224+i*64,y=638,b=w.bar[i];
            boolean hot=w.slot==i;
            veil(x,y,63,63,210);
            if(hot){box(x-2,y-2,67,67,PAPER);box(x+2,y+2,59,59,0x584b39);}
            else{box(x+1,y+1,61,2,0x84918a);box(x+1,y+3,2,58,0x64716a);}
            if(i==0||b>0)icon(b,x+10,y+9,44);
            if(!w.creative&&w.inv[b]>1)text(""+w.inv[b],x+43,y+57,15,PAPER,true);
            text(""+(i+1),x+5,y+15,12,MUTED,false);
        }
    }
    BufferedImage draw(World w,Renderer r,int width,int fps,double progress,boolean swing){
        this.width=width;cx=width/2;
        int hash=Objects.hash(width,screen,scroll,action(),w.slot,w.hp,w.creative,w.fly,w.peaceful,w.damage>.72,
            w.notice>0?w.note:"",Arrays.hashCode(w.inv),Arrays.hashCode(w.bar),r.preset,debug?fps:-1,
            debug?(int)w.x:0,debug?(int)w.y:0,debug?(int)w.z:0,(int)(progress*12),swing);
        if(img!=null&&lastHash==hash)return null;
        lastHash=hash;buttons.clear();hover=-1;
        if(img==null||img.getWidth()!=width)img=new BufferedImage(width,720,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,width,720);
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if(screen==TITLE)title();
        if(screen==PAUSE)pause(w,r);
        if(screen==BAG){inventory(w);bar(w);}
        if(screen==PLAY){
            if(w.damage>.72){g.setColor(new Color(255,45,30,70));g.fillRect(0,0,width,720);}
            if(w.creative||w.peaceful){
                veil(18,18,217,36,157);
                text(w.fly?"Flying    G to land":w.creative?"Creative    G to fly":"Peaceful",31,42,17,PAPER,false);
            }else hearts(w.hp);
            if(debug){
                veil(18,63,340,62,171);
                text(fps+" FPS    "+r.mode()+"   "+r.rw+" × "+r.rh+"   Q"+r.quality,30,88,17,MINT,false);
                text("X "+(int)w.x+"     Y "+(int)w.y+"     Z "+(int)w.z,30,112,16,PAPER,false);
            }
            veil(cx-2,349,5,23,123);veil(cx-11,358,23,5,123);
            box(cx-1,351,3,19,0xffffff);box(cx-9,359,19,3,0xffffff);
            if(progress>0){veil(cx-40,382,80,6,177);box(cx-39,383,(int)(78*progress),4,GOLD);}
            if(w.notice>0){
                int len=(int)g.getFontMetrics(new Font(Font.SANS_SERIF,Font.BOLD,18)).getStringBounds(w.note,g).getWidth()+34;
                veil(cx-len/2,568,len,35,159);text(w.note,cx,592,18,PAPER,true);
            }
            int held=w.item(),s=held==0?180:148;
            int move=swing?30:(int)(sin((int)(progress*12)*1.3)*18);
            icon(held,width-s-38-move,720-s+27-move,s);
            bar(w);
        }
        g.dispose();return img;
    }
}
