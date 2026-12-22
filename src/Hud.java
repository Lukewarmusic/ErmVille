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
    static final int PLAY=0,TITLE=1,PAUSE=2,BAG=3,CREATE=4;
    static final int SURVIVAL=1,CREATIVE=2,RESUME=3,SWITCH=4,QUIT=5,QUALITY=6,PEACE=7,HOME=8,
                     EDIT=9,ACCEPT=10,CANCEL=11,HAIR=12,FOV=13,VIEW=14,MAKE=15,
                     FILTER=16,EQUIP=100,CRAFT=200,SWATCH=300;
    static final int INK=0x131e24,PAPER=0xfff4d2,MINT=0xbbe283,GOLD=0xffcf71,MUTED=0xb4c4bb;
    final BufferedImage sheet;
    final String[] names;
    final ArrayList<Button> buttons=new ArrayList<>();
    BufferedImage img;
    Graphics2D g;
    int width,cx,mx,my,recipe,screen=TITLE,hover,lastHash;
    boolean debug,ready;
    Profile profile=new Profile();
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
        option(EDIT,x,433,350,profile.created?"Edit character":"Create character",19);
        option(QUIT,x,497,350,"Exit",38);
        text("WASD   Move      E   Inventory      F11   Fullscreen",x,652,16,PAPER,false);
    }
    void pause(World w,Renderer r){
        veil(0,0,width,720,138);int x=cx-195;
        panel(x-28,35,446,650);
        text("Paused",cx,91,30,PAPER,true);
        option(RESUME,x,119,390,"Resume",0);
        option(QUALITY,x,182,390,"Graphics    "+r.mode(),37);
        option(VIEW,x,245,390,profile.third?"Third person    F5":"First person    F5",4);
        text("Field of view",x,332,18,PAPER,false);
        text(profile.fov+"°",x+358,332,18,GOLD,true);
        boolean hit=button(x,339,390,38,FOV);
        int at=(profile.fov-60)*370/60;
        box(x+10,355,370,7,INK);box(x+10,355,at,7,MINT);
        box(x+at,347,20,23,hit?PAPER:GOLD);
        option(EDIT,x,389,390,"Edit character",19);
        option(w.creative?HOME:PEACE,x,452,390,w.creative?"Return to spawn":"Peaceful    "+(w.peaceful?"On":"Off"),1);
        option(SWITCH,x,515,390,"Save and change world",16);
        option(QUIT,x,578,390,"Save and exit",15);
        text("E   Inventory     F3   Stats     F11   Fullscreen",cx,660,15,MUTED,true);
    }
    void slider(){profile.fov=60+clamp((int)round((mx-cx+185)*60./370),0,60);}
    void creator(){
        veil(0,0,width,720,112);
        int x=cx-440;
        panel(x,58,880,604);
        text(profile.created?"Edit character":"Create your character",x+36,117,30,PAPER,false);
        box(x+36,141,808,2,0x475d60);
        g.setPaint(new GradientPaint(0,165,new Color(0x456863),0,530,new Color(0x14252f)));
        g.fillRect(x+36,164,322,360);
        g.setColor(new Color(0x12212a));g.fillOval(x+93,465,208,26);
        text("PREVIEW",x+197,201,15,0xc3d9c8,true);
        int a=x+401;
        for(int i=0;i<5;i++){
            int y=179+i*57;
            text(Profile.LABELS[i],a,y+25,17,PAPER,false);
            for(int j=0;j<7;j++){
                int bx=a+112+j*47;
                boolean over=button(bx,y,39,39,SWATCH+10*i+j);
                box(bx,y,39,39,profile.palette[i]==j?GOLD:over?PAPER:INK);
                box(bx+4,y+4,31,31,Profile.COLORS[i][j]);
                if(profile.palette[i]==j){box(bx+13,y+14,13,13,INK);box(bx+16,y+17,7,7,PAPER);}
            }
        }
        text("Hairstyle",a,495,17,PAPER,false);
        option(HAIR,a+112,461,321,Profile.STYLES[profile.style]+"    ›",-1);
        option(CANCEL,x+36,564,322,"Cancel",-1);
        option(ACCEPT,a,564,433,profile.created?"Save changes":"Save character",-1);
    }
    void inventory(World w){
        veil(0,0,width,720,126);int x=cx-464;
        panel(x,28,928,586);
        text(w.creative?"Creative palette":"Backpack",x+26,78,26,PAPER,false);
        int cols=w.creative?10:7,step=w.creative?88:54,n=0;
        int[] ids=w.creative?World.CATALOG:java.util.stream.IntStream.range(1,64).filter(i->w.inv[i]>0).toArray();
        if(!w.creative)for(int j=0;j<56;j++)box(x+26+j%7*step,108+j/7*step,49,49,0x1c2b32);
        for(int id:ids){
            int a=x+26+n%cols*step,b=108+n/cols*step,s=step-5;n++;
            boolean over=button(a,b,s,s,EQUIP+id);
            box(a,b,s,s,over?MINT:w.item()==id?GOLD:0x475954);
            box(a+2,b+2,s-4,s-4,over?0x58784c:INK);
            icon(id,a+5,b+5,s-10);
            if(!w.creative&&w.inv[id]>1)text(""+w.inv[id],a+s-16,b+s-4,14,PAPER,true);
        }
        if(!w.creative){
            if(n==0){
                text("Break a tree, then walk over",x+211,292,17,MUTED,true);
                text("the logs to pick them up.",x+211,317,17,MUTED,true);
            }
            int a=x+436;
            box(a-18,60,2,520,0x42575a);
            text("Crafting",a,78,26,PAPER,false);
            int count=0;
            for(int[] r:World.RECIPES)if(w.can(r))count++;
            boolean over=button(a+243,50,218,39,FILTER);
            box(a+243,50,218,39,over?0x486753:INK);
            text(ready?"Show all recipes":"Ready to make   "+count,a+352,76,16,MINT,true);
            int pos=0;
            for(int i=0;i<World.RECIPES.length;i++){
                int[] r=World.RECIPES[i];boolean can=w.can(r);
                if(ready&&!can)continue;
                int left=a+(pos%7)*66,top=108+(pos/7)*66;pos++;
                boolean hover=button(left,top,61,61,CRAFT+i);
                box(left,top,61,61,recipe==i?GOLD:hover?PAPER:can?MINT:0x43575d);
                box(left+3,top+3,55,55,can?0x385943:INK);
                icon(r[0],left+7,top+7,47);
                if(can)box(left+48,top+5,8,8,MINT);
            }
            if(pos==0)text("Gather materials to unlock recipes.",a+230,209,17,MUTED,true);
            int i=hover>=CRAFT&&hover<SWATCH?hover-CRAFT:recipe;
            int[] r=World.RECIPES[i];
            box(a,318,458,182,0x19282e);
            icon(r[0],a+11,329,55);
            text(names[r[0]]+(r[1]>1?"  × "+r[1]:""),a+80,350,21,PAPER,false);
            text(r[2]==0?"By hand":names[r[2]]+(w.near(r[2])?" nearby":" required"),a+80,375,16,w.near(r[2])?MINT:GOLD,false);
            text("HAVE / NEED",a+382,375,13,MUTED,true);
            for(int j=3;j<r.length;j+=2){
                int y=389+(j-3)*17,have=w.count(r[j]);
                icon(r[j]<0?5:r[j],a+18,y,31);
                text(r[j]<0?"Any log":names[r[j]],a+61,y+23,16,PAPER,false);
                text(have+" / "+r[j+1],a+384,y+23,17,have>=r[j+1]?MINT:0xff9983,true);
            }
            boolean can=w.can(r);
            if(can)option(MAKE,a,520,458,"Craft  "+names[r[0]],-1);
            else{
                box(a,520,458,54,0x38494f);
                text(World.tool(r[0])&&w.inv[r[0]]>0?"Already owned":!w.near(r[2])?"Move closer to a "+names[r[2]].toLowerCase():"Missing materials",a+229,554,18,MUTED,true);
            }
        }
        int center=w.creative?cx:x+211;
        if(hover>=EQUIP&&hover<CRAFT)text(names[hover-EQUIP],center,557,18,GOLD,true);
        text(w.creative?"Click to equip     G   Flight     E   Close":"Click to equip     E   Close",center,587,16,MUTED,true);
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
        int hash=Objects.hash(width,screen,recipe,ready,Arrays.hashCode(profile.palette),profile.style,profile.fov,profile.third,profile.created,action(),w.slot,w.hp,w.creative,w.fly,w.peaceful,w.damage>.72,
            w.notice>0?w.note:"",Arrays.hashCode(w.inv),Arrays.hashCode(w.bar),r.preset,debug?fps:-1,
            debug?(int)w.x:0,debug?(int)w.y:0,debug?(int)w.z:0,(int)(progress*12),swing);
        if(img!=null&&lastHash==hash)return null;
        lastHash=hash;buttons.clear();hover=-1;
        if(img==null||img.getWidth()!=width)img=new BufferedImage(width,720,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,width,720);
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if(screen==TITLE)title();
        if(screen==CREATE)creator();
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
            bar(w);
        }
        g.dispose();return img;
    }
}
