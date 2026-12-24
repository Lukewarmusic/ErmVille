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
    static final int PLAY=0,TITLE=1,PAUSE=2,BAG=3,CREATE=4,NEW_WORLD=5;
    static final int NEW=21,FRESH_SURVIVAL=22,FRESH_CREATIVE=23,BACK=24;
    boolean saveFailed;
    static final int SURVIVAL=1,CREATIVE=2,RESUME=3,SWITCH=4,QUIT=5,QUALITY=6,PEACE=7,HOME=8,
                     EDIT=9,ACCEPT=10,CANCEL=11,HAIR=12,FOV=13,VIEW=14,MAKE=15,
                     FILTER=16,GEAR=17,PRACTICE=18,DISTANCE=19,OBJECTIVES=20,PERK=40,EQUIP=100,CRAFT=200,SWATCH=300;
    static final int INK=0x131e24,PAPER=0xfff4d2,MINT=0xbbe283,GOLD=0xffcf71,MUTED=0xb4c4bb;
    final BufferedImage sheet;
    final String[] names;
    final ArrayList<Button> buttons=new ArrayList<>();
    BufferedImage img;
    Graphics2D g;
    int width,cx,mx,my,recipe,screen=TITLE,hover,lastHash;
    boolean debug,ready,gear;
    Profile profile=new Profile();
    boolean tour;
    Objective goal;
    long refreshAt;
    void objectivePanel(int y){
        int x=width-352;
        boolean done=goal==Objective.COMPLETE;
        int color=done?MINT:GOLD;
        veil(x,y,335,90,205);
        box(x,y,4,90,color);
        icon(goal.icon(),x+13,y+14,36);
        text(done?"JOURNEY COMPLETE":"NEXT OBJECTIVE",x+60,y+22,13,color,false);
        text("O  Hide",x+299,y+22,12,MUTED,true);
        text(goal.task(),x+60,y+47,17,PAPER,false);
        text(goal.hint(),x+16,y+74,14,0xd6e5df,false);
    }
    Hud()throws IOException{
        try(var in=World.asset("items.png")){sheet=ImageIO.read(in);}
        try(var in=World.asset("names.txt")){names=Arrays.copyOf(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\\R"),76);}
        System.arraycopy(Vault.ITEMS,0,names,Vault.STAR,Vault.ITEMS.length);
        names[World.CART]="Wooden cart";names[World.RAFT]="Log raft";
        names[0]="Hand";
        names[41]="Rock";names[42]="Slingshot";names[43]="Baseball bat";names[44]="Hammer";
        System.arraycopy(Armor.NAMES,0,names,64,4);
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
        if(GearArt.ICONS[i]!=null){g.drawImage(GearArt.ICONS[i],x,y,size,size,null);return;}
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
        logo(x,141);
        box(x+441,145,102,63,INK);box(x+445,149,94,52,0x247976);
        text("3D",x+492,189,39,PAPER,true);
        text("Lukewarm Mine and Build Simulator",x,257,24,PAPER,false);
        option(SURVIVAL,x,305,350,"Survival",28);
        option(CREATIVE,x,369,350,"Creative",63);
        option(NEW,x,433,350,"Create New World",1);
        option(EDIT,x,497,350,profile.created?"Edit character":"Create character",19);
        option(PRACTICE,x,561,350,"Combat practice",World.HAMMER);
        option(QUIT,x,625,350,"Exit",38);
    }
    void newWorld(){
        veil(0,0,width,720,146);
        panel(cx-273,141,546,438);
        text("Create New World",cx,200,31,PAPER,true);
        text("Choose a mode to start fresh with a new seed.",cx,244,18,PAPER,true);
        text("Your old world will be backed up automatically.",cx,274,17,MINT,true);
        option(FRESH_SURVIVAL,cx-205,307,410,"New Survival World",28);
        option(FRESH_CREATIVE,cx-205,374,410,"New Creative World",63);
        option(BACK,cx-205,441,410,"Cancel",-1);
        text(saveFailed?"Could not save. Check free space and try again.":"Your character and settings stay the same.",cx,540,16,saveFailed?GOLD:MUTED,true);
    }
    void pause(World w,Renderer r){
        veil(0,0,width,720,138);int x=cx-195;
        panel(x-28,14,446,692);
        text("Paused",cx,57,28,PAPER,true);
        option(RESUME,x,76,390,"Resume",-1);
        option(QUALITY,x,136,390,"Graphics    "+r.mode(),37);
        option(VIEW,x,196,390,profile.third?"Third person    F5":"First person    F5",4);
        range(x,278,FOV,"Field of view",profile.fov+"°",(profile.fov-60)*370/60);
        range(x,340,DISTANCE,"Render distance",profile.distance+" blocks",(profile.distance-32)*370/64);
        option(EDIT,x,390,390,"Edit character",19);
        option(w.creative?HOME:PEACE,x,450,390,w.creative?"Return to spawn":"Peaceful    "+(w.peaceful?"On":"Off"),1);
        option(SWITCH,x,510,390,w.training?"Leave practice":"Save and change world",16);
        option(QUIT,x,570,390,w.training?"Exit":"Save and exit",15);
        if(!w.creative&&!w.training&&!tour)
            option(OBJECTIVES,x,630,390,"Objectives    "+(profile.objectives?"On":"Off")+"    [O]",24);
        else text("F3   Stats     F7   Survey     F11   Fullscreen",cx,663,15,MUTED,true);
    }
    void range(int x,int y,int id,String name,String value,int at){
        text(name,x,y,18,PAPER,false);text(value,x+330,y,17,GOLD,true);
        boolean over=button(x,y+3,390,35,id);
        box(x+10,y+17,370,7,INK);box(x+10,y+17,at,7,MINT);
        box(x+at,y+9,20,23,over?PAPER:GOLD);
    }
    void slider(){slider(FOV);}
    void slider(int id){
        double t=clamp((mx-cx+185)/370.,0.,1.);
        if(id==DISTANCE)profile.distance=32+8*(int)round(t*8);
        else profile.fov=60+(int)round(t*60);
    }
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
    void equipment(World w,int x){
        Armor gear=w.armor;
        text(gear.protection()+"% damage reduction",x+214,124,16,MINT,true);
        String tip="Craft again to unlock a different upgrade.";
        for(int slot=0;slot<4;slot++){
            int top=141+slot*96,base=x+25;
            box(base,top,377,90,0x17272e);
            icon(64+slot,base+5,top+14,50);
            text(Armor.NAMES[slot],base+62,top+23,16,PAPER,false);
            int worn=gear.worn[slot];
            text(worn==0?"Unequipped":Armor.perk(slot,worn).label,base+233,top+23,15,worn==0?MUTED:MINT,false);
            for(int v=1;v<=3;v++){
                int bx=base+60+(v-1)*104;
                boolean owned=gear.unlocked(slot,v),active=worn==v;
                var perk=Armor.perk(slot,v);
                boolean over=button(bx,top+35,100,43,PERK+slot*3+v-1);
                if(over)tip=perk.tip;
                box(bx,top+35,100,43,over?PAPER:active?MINT:owned?0x728a89:0x35494d);
                box(bx+2,top+37,96,39,active?0x34543f:INK);
                text(perk.label,bx+50,top+54,12,owned?PAPER:MUTED,true);
                text(active?"ON":owned?"EQUIP":"LOCKED",bx+50,top+70,10,active?MINT:owned?GOLD:0x84989a,true);
            }
        }
        text(tip,x+214,549,15,GOLD,true);
        text("Click to equip or remove    E   Close",x+214,583,15,MUTED,true);
    }
    void inventory(World w){
        veil(0,0,width,720,126);int x=cx-464;
        panel(x,28,928,586);
        text(w.creative?"Creative palette":gear?"Armor":"Backpack",x+26,78,26,PAPER,false);
        if(!w.creative){
            boolean over=button(x+215,50,186,39,GEAR);
            box(x+215,50,186,39,over?0x486753:INK);
            text(gear?"Backpack":"Armor   "+w.armor.protection()+"%",x+308,76,16,MINT,true);
        }
        if(gear&&!w.creative)equipment(w,x);
        else{
        int cols=w.creative?9:8,step=w.creative?84:47,n=0;
        int[] ids=w.creative?World.PALETTE:java.util.stream.IntStream.range(1,w.inv.length).filter(i->w.inv[i]>0).toArray();
        if(!w.creative)for(int j=0;j<64;j++)box(x+26+j%8*step,108+j/8*step,42,42,0x1c2b32);
        for(int id:ids){
            int a=x+(w.creative?88:26)+n%cols*step,b=108+n/cols*step,s=step-5;n++;
            boolean over=button(a,b,s,s,EQUIP+id);
            box(a,b,s,s,over?MINT:w.item()==id?GOLD:0x475954);
            box(a+2,b+2,s-4,s-4,over?0x58784c:INK);
            icon(id,a+5,b+5,s-10);
            if(!w.creative&&w.inv[id]>1)text(""+w.inv[id],a+s-16,b+s-4,14,PAPER,true);
        }
        }
        if(!w.creative){
            if(!gear&&Arrays.stream(w.inv).sum()==0){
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
                int left=a+(pos%8)*58,top=100+(pos/8)*58;pos++;
                boolean hover=button(left,top,54,55,CRAFT+i);
                box(left,top,54,55,recipe==i?GOLD:hover?PAPER:can?MINT:0x43575d);
                box(left+3,top+3,48,49,can?0x385943:INK);
                icon(r[0],left+6,top+6,42);
                if(can)box(left+41,top+5,8,8,MINT);
            }
            if(pos==0)text("Gather materials to unlock recipes.",a+230,209,17,MUTED,true);
            int i=hover>=CRAFT&&hover<SWATCH?hover-CRAFT:recipe;
            int[] r=World.RECIPES[i];
            box(a,339,458,171,0x19282e);
            icon(r[0],a+11,343,51);
            text(names[r[0]]+(r[1]>1?"  × "+r[1]:""),a+80,362,20,PAPER,false);
            text(r[2]==0?"By hand":names[r[2]]+(w.near(r[2])?" nearby":" required"),a+80,386,16,w.near(r[2])?MINT:GOLD,false);
            text("HAVE / NEED",a+382,386,13,MUTED,true);
            for(int j=3;j<r.length;j+=2){
                int y=400+(j-3)*17,have=w.count(r[j]);
                icon(r[j]<0?5:r[j],a+18,y,31);
                text(r[j]<0?"Any log":names[r[j]],a+61,y+23,16,PAPER,false);
                text(have+" / "+r[j+1],a+384,y+23,17,have>=r[j+1]?MINT:0xff9983,true);
            }
            boolean can=w.can(r);
            boolean piece=Armor.piece(r[0]);
            if(piece)text("Rolls a new upgrade and equips it.",a+18,486,16,GOLD,false);
            if(can)option(MAKE,a,520,458,"Craft  "+names[r[0]],-1);
            else{
                box(a,520,458,54,0x38494f);
                text(piece&&w.armor.complete(r[0])?"All three upgrades unlocked":World.tool(r[0])&&w.inv[r[0]]>0?"Already owned":!w.near(r[2])?"Move closer to a "+names[r[2]].toLowerCase():"Missing materials",a+229,554,18,MUTED,true);
            }
        }
        if(gear&&!w.creative)return;
        int center=w.creative?cx:x+211;
        if(!w.creative)text("Shift   Sprint     Ctrl   Dive     F5   View",center,508,15,MUTED,true);
        if(hover>=EQUIP&&hover<CRAFT){
            int item=hover-EQUIP;
            text(names[item],center,557,18,GOLD,true);
            String hint=switch(item){
                case Vault.SABER->"Restores 2 health on a kill";
                case Vault.ARBALEST->"Uses arrows and stuns foes";
                case Vault.TONIC->"Right click to heal 6 health";
                default->"";
            };
            if(!hint.isEmpty())text(hint,center,532,14,MINT,true);
        }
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
            if(b>0)icon(b,x+10,y+9,44);
            if(!w.creative&&w.inv[b]>1)text(""+w.inv[b],x+43,y+57,15,PAPER,true);
            text(""+(i+1),x+5,y+15,12,MUTED,false);
        }
    }
    BufferedImage draw(World w,Renderer r,int width,int fps,double progress,boolean swing){
        this.width=width;cx=width/2;
        boolean showHit=w.lastHit!=null&&w.hitTime>0;
        var boss=w.vault.boss;
        String bearing=w.vault.bearing(w);
        boolean danger=boss!=null&&boss.wind>0;
        if(screen!=PLAY||!profile.objectives||w.creative||w.training||tour)goal=null;
        else{
            // Throttle crafting station searches and reuse the HUD until the text changes.
            long now=System.nanoTime();
            if(goal==null||lastHash==-1||now>=refreshAt){
                goal=Objective.next(w);refreshAt=now+200_000_000L;
            }
        }
        int hash=Objects.hash(w.travylew.caption(),goal,profile.objectives,boss==null?0:boss.hp,danger,bearing,w.vault.prompt,showHit?31*w.lastHit.kind+w.lastHit.hp:-1,w.hitTime>1.77,width,screen,recipe,ready,gear,w.armor.revision,w.training,w.ride.id,Arrays.hashCode(profile.palette),profile.style,profile.fov,profile.distance,profile.third,profile.created,action(),w.slot,w.hp,w.creative,w.fly,w.peaceful,w.damage>.72,
            w.notice>0?w.note:"",Arrays.hashCode(w.inv),Arrays.hashCode(w.bar),r.preset,debug?fps:-1,
            debug?w.worldX():0,debug?(int)w.y:0,debug?w.worldZ():0,(int)(progress*12),swing);
        if(img!=null&&lastHash==hash)return null;
        lastHash=hash;buttons.clear();hover=-1;
        if(img==null||img.getWidth()!=width)img=new BufferedImage(width,720,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();g.setComposite(AlphaComposite.Clear);g.fillRect(0,0,width,720);
        g.setComposite(AlphaComposite.SrcOver);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if(screen==TITLE)title();
        if(screen==NEW_WORLD)newWorld();
        if(screen==CREATE)creator();
        if(screen==PAUSE)pause(w,r);
        if(screen==BAG){
            inventory(w);bar(w);
            if(w.notice>0&&w.note.contains("   +   ")){
                veil(cx-205,604,410,30,243);text(w.note,cx,625,16,MINT,true);
            }
        }
        if(screen==PLAY){
            if(w.damage>.72){g.setColor(new Color(255,45,30,70));g.fillRect(0,0,width,720);}
            if(w.creative||w.peaceful){
                veil(18,18,217,36,157);
                text(w.ride.id!=0?names[w.ride.id]:w.fly?"Flying    G to land":w.creative?"Creative    G to fly":"Peaceful",31,42,17,PAPER,false);
            }else hearts(w.hp);
            if(!w.creative){
                int armor=w.armor.protection();
                if(armor>0){
                    veil(20,debug?156:58,135,32,161);
                    icon(Armor.CHEST,25,debug?158:60,27);
                    text(armor+"% guard",60,debug?178:80,15,MINT,false);
                }
                if(w.training)text("PRACTICE    /    M to leave",width-154,40,16,GOLD,true);
                if(w.item()==World.SLING||w.item()==49||w.item()==Vault.ARBALEST){
                    int ammo=w.item()==World.SLING?World.ROCK:50;
                    veil(cx+233,649,93,43,180);icon(ammo,cx+239,653,34);
                    text(""+w.inv[ammo],cx+293,677,18,PAPER,true);
                }
            }
            if(debug){
                veil(18,63,389,85,171);
                text(fps+" FPS    "+r.mode()+"   "+r.rw+" × "+r.rh+"   Q"+r.quality,30,88,17,MINT,false);
                text("X "+w.worldX()+"     Y "+(int)w.y+"     Z "+w.worldZ(),30,112,16,PAPER,false);
                long east=64-w.worldX(),south=78-w.worldZ();
                String compass=(south==0?"":Math.abs(south)+(south>0?" S  ":" N  "))+
                    (east==0?"":Math.abs(east)+(east>0?" E":" W"));
                text(compass.isEmpty()?"At spawn":"To spawn    "+compass,30,135,15,GOLD,false);
            }
            if(w.ride.id!=0){
                veil(cx-244,16,488,30,190);
                text("W/S   Drive     A/D   Steer     Space   Brake     R   Pack",cx,37,15,PAPER,true);
            }else if(w.item()==World.CART||w.item()==World.RAFT){
                veil(cx-135,602,270,30,190);
                text(w.item()==World.CART?"R   Ride cart on land":"R   Launch raft in water",cx,623,16,GOLD,true);
            }
            if(w.ride.id==0){
            veil(cx-2,349,5,23,123);veil(cx-11,358,23,5,123);
            box(cx-1,351,3,19,0xffffff);box(cx-9,359,19,3,0xffffff);
            }
            int rightTop=boss!=null?132:(showHit||w.training||w.ride.id!=0?80:18);
            if(goal!=null){objectivePanel(rightTop);rightTop+=96;}
            if(!bearing.isEmpty()){
                veil(width-352,rightTop,335,33,189);text(bearing,width-185,rightTop+22,15,MINT,true);
            }
            String dialogue=w.travylew.caption();
            if(!dialogue.isEmpty()){
                int span=g.getFontMetrics(new Font(Font.SANS_SERIF,Font.BOLD,17)).stringWidth(dialogue)+46;
                veil(cx-span/2,512,span,36,207);text(dialogue,cx,536,17,MINT,true);
            }
            if(!w.vault.prompt.isEmpty()&&w.notice<=0){
                veil(cx-192,545,384,32,177);text(w.vault.prompt,cx,567,16,GOLD,true);
            }
            if(boss!=null){
                veil(cx-201,16,402,67,211);
                text((w.vault.enraged?"Enraged   /   ":"")+"Cinder King     "+boss.hp+" / "+Vault.LIFE,cx,42,19,GOLD,true);
                box(cx-184,55,368,12,INK);box(cx-184,55,368*boss.hp/Vault.LIFE,12,0xff5439);
                if(danger){
                    veil(cx-147,91,294,32,205);text("MOVE  •  Get clear of the ring",cx,113,16,0xff9c6b,true);
                }
            }else if(showHit){
                boolean ghost=w.lastHit.kind==World.GHOST;
                int health=Math.max(0,w.lastHit.hp),full=ghost?9:15;
                int accent=ghost?0xffad49:0xffbc71;
                veil(cx-99,23,198,48,176);
                text((ghost?"Ghost":"Zombie")+(health==0?" down":""),cx,45,16,PAPER,true);
                box(cx-84,54,168,6,INK);
                box(cx-84,54,168*health/full,6,accent);
                if(w.hitTime>1.77)for(int a:new int[]{-1,1})for(int b:new int[]{-1,1})
                    for(int k=7;k<13;k++)box(cx+a*k,360+b*k,3,3,accent);
            }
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
