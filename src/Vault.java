import static java.lang.Math.*;
import java.util.*;

/** The gate and the seal in the floor are persistent checkpoints, stored as world edits. */
final class Vault {
    static final int BOSS=13, LIFE=108;
    static final int STAR=70,CRYSTAL=71,SABER=72,ARBALEST=73,PICK=74,TONIC=75;
    static final String[] ITEMS={"Starsteel","Ember crystal","Sunflare saber","Frost arbalest","Starsteel pickaxe","Ember tonic"};
    Sites.Lot site,waypoint,candidate,lootSite;
    boolean checkedLoot;
    long regionX=Long.MIN_VALUE,regionZ=Long.MIN_VALUE;
    Sites.Lot nearby(World w){
        long x=floorDiv(w.worldX(),64L),z=floorDiv(w.worldZ(),64L);
        if(regionX!=x||regionZ!=z){
            regionX=x;regionZ=z;candidate=Sites.lot(w.frontier.terrain,x,z,true);
        }
        return candidate;
    }
    boolean sealed(World w){
        var area=nearby(w);
        return area!=null&&w.get((int)(area.x()-w.frontier.ox),7,(int)(area.z()-w.frontier.oz))==Sites.SEAL;
    }
    int track=-1;
    World.Entity boss;
    boolean guards,enraged;
    double markX,markZ,radius;
    String prompt="",navigation="";
    long navX,navZ;
    int navTurn;
    void locate(World w){
        navigation="";track=track==5?-1:track+1;
        waypoint=track<0?null:Sites.closest(w,track);
        if(waypoint==null)w.message(track<0?"Survey off":"No "+Sites.names[track]+" nearby");
    }
    String bearing(World w){
        if(waypoint==null)return "";
        long x=waypoint.x()-w.worldX(),z=waypoint.door()-w.worldZ();
        String name=track==5?"Amcor hut":Sites.names[track];

        double angle=IEEEremainder(atan2(-x,-z)-w.yaw,2*PI);
        int turn=abs(angle)<.15?0:angle<0?1:2;
        if(x!=navX||z!=navZ||turn!=navTurn||navigation.isEmpty()){
            navX=x;navZ=z;navTurn=turn;
            String dir=turn==0?"Ahead":turn==1?"Right":"Left";
            navigation=name+"    "+(abs(x)+abs(z)<3?"Arrived":dir+"   "+round(hypot(x,z))+" blocks")+"    F7";
        }
        return navigation;
    }
    int x(World w){return (int)(site.x()-w.frontier.ox);}
    int z(World w){return (int)(site.z()-w.frontier.oz);}
    static boolean container(int b){return b==Sites.BOX||b==Sites.RELIC||b==Sites.LOCK||b==Sites.EMPTY;}
    static String label(int b){
        return switch(b){
            case Sites.BOX->"Right click   •   Search crate";
            case Sites.RELIC->"Right click   •   Claim relic";
            case Sites.LOCK->"Sealed   •   Defeat the Cinder King";
            case Sites.EMPTY->"Empty crate";
            case Sites.GATE->"Defeat the guards to open the gate";
            case Sites.STEEL->"Starsteel vein";
            case Sites.EMBER->"Ember crystal";
            default->"";
        };
    }
    static boolean open(World w,World.Hit h){
        if(h==null||!container(h.id())||w.get(h.a(),h.b(),h.c())!=h.id())return false;
        if(h.id()==Sites.EMPTY||h.id()==Sites.LOCK){w.message(label(h.id()));return true;}
        if(w.creative){w.message("Loot is available in Survival");return true;}
        long x=w.frontier.ox+h.a(),z=w.frontier.oz+h.c();
        Random rng=new Random(w.frontier.terrain.mix(x,z,750+h.b()));
        w.set(h.a(),h.b(),h.c(),Sites.EMPTY);
        if(h.id()==Sites.RELIC){
            int item=rng.nextBoolean()?SABER:ARBALEST;
            if(w.inv[item]>0&&w.inv[item==SABER?ARBALEST:SABER]==0)item=item==SABER?ARBALEST:SABER;
            if(w.inv[item]==0)w.add(item,1);
            w.equip(item);
            w.add(50,24);w.add(STAR,2);w.add(CRYSTAL,2);
            w.message("Relic   •   "+ITEMS[item-STAR]+"    +2 Starsteel    +2 Crystals    +24 Arrows");
        }else{
            int n=2+rng.nextInt(4),m=3+rng.nextInt(6);
            int[] ids={15,24,46,50,41,12,47,56};
            String[] names={"planks","torches","sticks","arrows","rocks","coal","silk","iron bars"};
            int a=rng.nextInt(4),b=4+rng.nextInt(4);
            if(b==7)m=1+rng.nextInt(2);
            w.add(ids[a],n);w.add(ids[b],m);
            boolean tonic=h.b()<15||rng.nextInt(5)==0;
            if(tonic)w.add(TONIC,1);
            w.message("Found   "+n+" "+names[a]+"    "+m+" "+names[b]+(tonic?"    +1 Ember tonic":""));
        }
        w.notice=3.6;return true;
    }
    void reset(World w){
        w.entities.removeIf(e->e.bound);
        if(w.lastHit!=null&&w.lastHit.bound)w.lastHit=null;
        boss=null;guards=enraged=false;site=null;
    }
    World.Entity summon(World w,int kind,int dx,int dz){
        var e=new World.Entity(kind,x(w)+dx+.5,kind==World.GHOST?8.5:8,z(w)+dz+.5);
        e.bound=true;w.entities.add(e);return e;
    }
    boolean inChamber(World w){
        if(site==null)return false;
        return abs(w.x-x(w)-.5)<8&&abs(w.z-z(w)-.5)<8&&w.y<14&&w.y>=7;
    }
    void tick(World w){
        if(w.creative||w.peaceful||w.training||w.y>15||w.y<7){
            if(site!=null)reset(w);
            return;
        }
        if(site==null)site=nearby(w);
        if(site==null)return;
        int a=x(w),c=z(w);
        double dx=abs(w.x-a-.5),dz=w.z-c;
        if(dx>11||dz< -10||dz>23){reset(w);return;}
        if(w.get(a,7,c)!=Sites.SEAL)return;
        if(w.get(a,8,c+8)==Sites.GATE){
            if(!guards&&dx<4.6&&dz>=9&&dz<17&&w.y<11){
                guards=true;
                summon(w,World.ZOMBIE,-2,11);summon(w,World.ZOMBIE,2,11);summon(w,World.GHOST,0,10);
                w.message("Cinder Vault   •   Clear the three guards");
            }
            if(guards&&w.entities.stream().noneMatch(e->e.bound&&e.hp>0)){
                for(int i=-1;i<=1;i++)for(int j=8;j<=10;j++)w.set(a+i,j,c+8,0);
                w.message("Gate open   •   Watch the floor for fire");guards=false;
            }
        }else if(inChamber(w)&&boss==null){
            boss=summon(w,BOSS,0,-3);boss.timer=1.6;
            w.message("Cinder King   •   Dodge past the red ring");
        }
    }
    void defeat(World w){
        lootSite=site;checkedLoot=true;
        int a=x(w),c=z(w);
        w.set(a,7,c,63);w.set(a,8,c-7,Sites.RELIC);
        for(var e:w.entities)if(e.bound)e.hp=0;
        w.message("Cinder King defeated   •   Claim the chest and mine the veins");w.notice=5;
        boss=null;enraged=false;w.lastHit=null;
    }
    void attack(World w,double dt){
        var m=boss;
        double a=w.x-m.x,c=w.z-m.z,d=max(.01,hypot(a,c));
        m.heading=atan2(a,c);
        if(!inChamber(w)){
            m.wind=0;m.timer=1.2;m.hp=min(LIFE,m.hp+1);return;
        }
        if(!enraged&&m.hp<=LIFE/2){
            enraged=true;w.message("Enraged   •   Faster strikes, two wisps");
            summon(w,World.GHOST,-4,-3);summon(w,World.GHOST,4,-3);
        }
        if(m.timer<=0){
            if(m.wind==0){
                boolean slam=d<3.1;
                markX=(slam?m.x:w.x)-x(w);markZ=(slam?m.z:w.z)-z(w);
                radius=slam?3.85:2.65;
            }
            m.wind+=dt/(enraged?.78:1.08);
            if(m.wind>=1){
                if(hypot(w.x-x(w)-markX,w.z-z(w)-markZ)<radius)w.hurt(m,enraged?8:6);
                m.wind=0;m.timer=enraged?.86:1.34;
            }
        }else if(d>1.7){
            double step=(enraged?3.6:2.45)*dt;
            for(double turn:World.TURNS){
                double nx=m.x+sin(m.heading+turn)*step,nz=m.z+cos(m.heading+turn)*step;
                if(abs(nx-x(w)-.5)>6.6||abs(nz-z(w)-.5)>6.6||w.collision(nx,8,nz))continue;
                m.x=nx;m.z=nz;m.walk+=step*5;break;
            }
        }
    }
}
