import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static java.lang.Math.*;

final class World {
    static final int N=128,H=68,S=N*N;
    // Item numbers 41..44 use their own models. Terrain atlas entries here are faces, never blocks.
    static final int ROCK=41,SLING=42,BAT=43,HAMMER=44;
    static final int CART=68,RAFT=69;
    final Vault vault=new Vault();
    boolean oldSites,oldStores;
    final Ride ride=new Ride();
    static final int ZOMBIE=10,GHOST=11,SHOT=12;
    final Armor armor=new Armor();
    final Random rolls=new Random();
    final Travylew travylew=new Travylew();
    boolean jumped,airJump,training,legacy;
    double wardTimer,hitTime;
    Entity lastHit;
    int mitigation,spawnIndex;
    static final int[] CATALOG={1,2,3,4,15,61,57,58,59,60,62,63,5,7,9,6,8,10,27,11,26,38,17,12,13,14,16,55,37,24,18,19,20,21,22,23,25,39,40};
    static final int[] PALETTE=java.util.stream.IntStream.concat(Arrays.stream(CATALOG),
        java.util.stream.IntStream.of(CART,RAFT,Vault.SABER,Vault.ARBALEST,Vault.PICK,Vault.TONIC)).toArray();
    static final int[][] RECIPES={
        // Product, count, station, then ingredient/count pairs. -1 accepts any trunk.
        {15,4,0,-1,1},{16,1,0,15,4},{46,4,0,15,2},{24,4,0,12,1,46,1},
        {28,1,16,15,3,46,2},{29,1,16,15,3,46,2},{30,1,16,15,1,46,2},
        {31,1,16,3,3,46,2},{32,1,16,3,3,46,2},{33,1,16,3,1,46,2},
        {51,1,16,3,2,46,1},{55,1,16,3,8},{56,1,55,13,1,12,1},
        {34,1,16,56,3,46,2},{35,1,16,56,3,46,2},{36,1,16,56,1,46,2},
        {49,1,16,46,3,47,3},{50,4,0,46,1,48,1,54,1},{53,3,0,52,1},{37,2,16,14,1,15,1},
        {ROCK,8,0,3,1},{SLING,1,16,46,3,47,1},{BAT,1,16,15,3,46,1},{HAMMER,1,16,3,5,46,2},
        {Armor.HELM,1,16,56,3},{Armor.CHEST,1,16,56,5},{Armor.LEGS,1,16,56,4},{Armor.BOOTS,1,16,56,2},
        {CART,1,16,15,6,46,4},{RAFT,1,16,-1,3,15,2,46,2},
        {Vault.PICK,1,16,Vault.STAR,3,46,2},{Vault.TONIC,2,0,Vault.CRYSTAL,1,23,1}
    };
    final byte[] blocks;
    final Frontier frontier;
    long worldX(){return frontier.ox+(long)floor(x);}
    long worldZ(){return frontier.oz+(long)floor(z);}
    final int[] inv=new int[76],bar=new int[7];
    int slot,hp=16,revision=1;
    // Bounds accumulated between draws. Frontier shifts invalidate the entire buffer.
    int minX=N,minZ=N,minY=H,maxX=-1,maxY=-1,maxZ=-1,drawn;
    int lightRevision;
    void drawn(){
        minX=minZ=N;minY=H;maxX=maxZ=maxY=-1;drawn=revision;
    }
    final boolean creative;
    boolean fly,grounded,peaceful;
    double x,y,z,yaw,pitch,vy,hour=8,damage,regen,attack,spawnTime;
    String note="";
    double notice;
    static InputStream asset(String name) {
        return Objects.requireNonNull(World.class.getResourceAsStream("/"+name),name);
    }
    World(boolean creative) throws IOException {this(creative,new Random().nextLong());}
    World(boolean creative,long seed) throws IOException {
        this.creative=fly=creative;
        try(var in=new GZIPInputStream(asset("grassland.gz"))){blocks=in.readAllBytes();}
        if(blocks.length!=S*H)throw new IOException("Invalid terrain");
        Sites.hut(blocks);
        frontier=new Frontier(blocks.clone(),seed);
        if(creative){
            for(int b:PALETTE)inv[b]=1;
            System.arraycopy(new int[]{0,1,15,57,58,37,4},0,bar,0,7);slot=1;
        }
        home();
    }
    void message(String s){note=s;notice=2;}
    static int idx(int a,int b,int c){return a+c*N+b*S;}
    static boolean in(int a,int b,int c){return a>=0&&a<N&&c>=0&&c<N&&b>=0&&b<H;}
    // 11 is a source. 64..70 encode progressively shallower flowing cells.
    int raw(int a,int b,int c){return in(a,b,c)?blocks[idx(a,b,c)]:0;}
    int get(int a,int b,int c){int v=raw(a,b,c);return v>=64&&v<=70?11:v;}
    boolean wet(double a,double b,double c){
        int v=raw((int)floor(a),(int)floor(b),(int)floor(c));
        return v==11||v>=64&&v<=70&&b-floor(b)<(71-v)/8.;
    }
    final LinkedHashSet<Integer> flow=new LinkedHashSet<>();
    double flowTimer;
    void queue(int a,int b,int c){
        if(in(a,b,c)&&b>0)flow.add(idx(a,b,c));
    }
    void set(int a,int b,int c,int t){
        if(!in(a,b,c)||b==0||raw(a,b,c)==t)return;
        // Changing a ramp's neighbours can restore the block under the player.
        boolean nearby=abs(a-x)<3&&abs(c-z)<3&&abs(b-y)<2&&!collision(x,y,z);
        int old=raw(a,b,c);
        if(old==24||old==37||t==24||t==37)lightRevision++;
        minX=min(minX,a);minY=min(minY,b);minZ=min(minZ,c);
        maxX=max(maxX,a);maxY=max(maxY,b);maxZ=max(maxZ,c);
        blocks[idx(a,b,c)]=(byte)t;revision++;
        if(nearby&&collision(x,y,z)&&!collision(x,floor(y)+1,z)){
            y=floor(y)+1;vy=0;
        }
        frontier.record(a,b,c,t);
        queue(a,b,c);queue(a,b-1,c);queue(a,b+1,c);
        queue(a-1,b,c);queue(a+1,b,c);queue(a,b,c-1);queue(a,b,c+1);
    }
    static final int[][] SIDES={{1,0},{-1,0},{0,1},{0,-1}};
    void flowStep(){
        int budget=min(flow.size(),160);
        for(int i=0;i<budget;i++){
            var it=flow.iterator();int p=it.next();it.remove();
            int a=p%N,b=p/S,c=p/N%N,v=blocks[p];
            if(v!=0&&(v<64||v>70))continue;
            if(a==0||a==N-1||c==0||c==N-1){
                frontier.pending.add(new Frontier.Water(frontier.ox+a,b,frontier.oz+c));continue;
            }
            int level=71;
            if(get(a,b+1,c)==11)level=64;
            else for(var off:SIDES){
                int u=a+off[0],r=c+off[1],source=raw(u,b,r);
                if(source==11)level=64;
                else if(source>=64&&source<=70&&solid(get(u,b-1,r)))level=min(level,source+1);
            }
            set(a,b,c,level==71?0:level);
        }
    }
    double stride,gait;
    boolean swimming,submerged;
    static final class Drop {
        final int id;
        int amount;
        double x,y,z,age,vy;
        Drop(int id,int amount,double x,double y,double z){
            this.id=id;this.amount=amount;this.x=x;this.y=y;this.z=z;vy=2.7;
        }
    }
    final List<Drop> drops=new ArrayList<>();
    int picked,pickedCount;
    void drop(int id,int n,double a,double b,double c){
        if(creative||id==11)return;
        for(Drop d:drops)if(d.id==id&&dist(a-d.x,b-d.y,c-d.z)<.6){
            d.amount+=n;d.age=0;return;
        }
        drops.add(new Drop(id,n,a,b,c));
    }
    void updateDrops(double dt){
        for(var it=drops.iterator();it.hasNext();){
            Drop d=it.next();d.age+=dt;
            if(d.age>300){it.remove();continue;}
            if(d.x<0||d.x>=N||d.z<0||d.z>=N)continue;
            boolean water=wet(d.x,d.y,d.z);
            d.vy=water?min(2.,d.vy+(12-5*d.vy)*dt):max(-20,d.vy-dt*19);
            double ny=d.y+d.vy*dt;
            int b=(int)floor(ny+(d.vy>0?.13:-.13));
            if(Slopes.inside(this,d.x,ny+(d.vy>0?.13:-.13),d.z)){
                if(Slopes.inside(this,d.x,d.y,d.z))d.y=Slopes.top(this,(int)d.x,(int)d.y,(int)d.z,d.x,d.z,0)+.14;
                else d.y=d.vy>0?b-.131:Slopes.top(this,(int)d.x,b,(int)d.z,d.x,d.z,0)+.131;
                d.vy=d.vy< -2?-d.vy*.23:0;
            }else d.y=ny;
            double dx=x-d.x,dy=y+.83-d.y,dz=z-d.z,r=dist(dx,dy,dz);
            if(d.age<.55||r>(armor.has(Armor.Perk.MAGNET)?4:1.65)||!clear(d.x,d.y,d.z,dx,dy,dz))continue;
            if(r<.58){
                add(d.id,d.amount);picked=d.id;pickedCount=d.amount;it.remove();
            }else{
                double t=min(1,dt*9/r);
                d.x+=dx*t;d.y+=dy*t;d.z+=dz*t;d.vy=0;
            }
        }
    }
    boolean clear(double a,double b,double c,double dx,double dy,double dz){
        int n=(int)ceil(dist(dx,dy,dz)*10);
        for(int i=1;i<n;i++)if(Slopes.inside(this,a+dx*i/n,b+dy*i/n,c+dz*i/n))return false;
        return true;
    }
    static boolean plant(int b){return b>=18&&b<=25||b==39||b==40;}
    static boolean solid(int b){return b>0&&b!=11&&!plant(b);}
    static boolean logBlock(int b){return b==5||b==7||b==9;}
    static boolean leaf(int b){return b==6||b==8||b==10||b==27;}
    static boolean tool(int b){return b>=28&&b<=36||b==49||b==51||b>=SLING&&b<=HAMMER||b==CART||b==RAFT||b>=Vault.SABER&&b<=Vault.PICK;}
    static boolean placeable(int b){return b>0&&!tool(b)&&(b<=40||b>=57&&b<64||b==55);}
    int item(){return bar[slot];}
    int count(int b){return b<0?inv[5]+inv[7]+inv[9]:inv[b];}
    void add(int b,int n){
        if(creative)return;
        if(b<0){for(int id:new int[]{5,7,9}){int q=min(inv[id],-n);add(id,-q);n+=q;}return;}
        inv[b]+=n;
        for(int i=1;i<7;i++)if(bar[i]==b){if(inv[b]==0)bar[i]=0;return;}
        if(n>0)for(int i=1;i<7;i++)if(bar[i]==0){bar[i]=b;return;}
    }
    void equip(int b){
        if(b>0&&inv[b]==0)return;
        for(int i=0;i<7;i++)if(bar[i]==b){slot=i;return;}
        if(slot==0)slot=6;bar[slot]=b;
    }
    boolean near(int station){
        if(station==0)return true;
        for(int a=(int)x-4;a<=x+4;a++)for(int c=(int)z-4;c<=z+4;c++)
            for(int b=(int)y-3;b<=y+4;b++)if(get(a,b,c)==station&&dist(a+.5-x,b-.4-y,c+.5-z)<4.6)return true;
        return false;
    }
    boolean can(int[] r){
        if(creative||Armor.piece(r[0])&&armor.complete(r[0])||tool(r[0])&&inv[r[0]]>0||!near(r[2]))return false;
        for(int i=3;i<r.length;i+=2)if(count(r[i])<r[i+1])return false;
        return true;
    }
    boolean craft(int[] r){
        if(!can(r))return false;
        for(int i=3;i<r.length;i+=2)add(r[i],-r[i+1]);
        if(Armor.piece(r[0])){
            var perk=armor.forge(r[0],rolls);
            message(Armor.NAMES[r[0]-64]+"   +   "+perk.label);
            notice=4;
        }else{
            add(r[0],r[1]);
            if(r[0]!=ROCK||item()!=SLING)equip(r[0]);
        }
        return true;
    }
    void home(){
        vault.reset(this);ride.pack();
        if(frontier.ox!=0||frontier.oz!=0){
            populated=false;entities.clear();echo=lastHit=null;
            frontier.shift(this,0,0);
        }
        x=64.5;z=78.5;vy=yaw=0;pitch=-.104;grounded=airJump=jumped=false;
        y=H;while(y>1&&!solid(get((int)x,(int)y-1,(int)z)))y--;
        if(y<19){
            for(int r=1;r<48;r++)for(int i=-r;i<=r;i++)for(int k=-r;k<=r;k++){
                if(max(abs(i),abs(k))!=r)continue;
                int top=H;
                while(top>18&&!solid(get(64+i,top-1,78+k)))top--;
                if(top>18&&get(64+i,top,78+k)!=11){x+=i;z+=k;y=top;return;}
            }
        }
    }
    boolean collision(double a,double b,double c){
        if(a<.29||a>=N-.29||c<.29||c>=N-.29||b<1||b>H+1)return true;
        for(int i=(int)(a-.29);i<=a+.29;i++)for(int j=(int)(b+.0001);j<=b+1.799;j++)
            for(int k=(int)(c-.29);k<=c+.29;k++)if(solid(get(i,j,k))&&b+.0001<Slopes.top(this,i,j,k,a,c,.29))return true;
        return false;
    }
    double support(double a,double b,double c){
        double surface=Slopes.floorAt(this,a,b,c,.29,.0002);
        return Double.isFinite(surface)?surface:b;
    }
    double stepHeight(double a,double b,double c){
        for(int i=(int)(a-.29);i<=a+.29;i++)for(int k=(int)(c-.29);k<=c+.29;k++)
            if(get(i,(int)(b+.001),k)==Sites.STEP)return floor(b+.001)+1;
        double floor=Slopes.floorAt(this,a,b,c,.29,.16);
        return floor>=b-.16?floor:b;
    }
    void moveAxis(double a,double c){
        double b=grounded&&!fly&&!swimming?stepHeight(a,y,c):y;
        if(!collision(a,b,c)){x=a;y=b;z=c;}
    }
    void move(double dt,int right,int fwd,boolean up,boolean down,boolean fast){
        if(ride.id!=0){
            ride.move(this,dt,right,fwd,up);
            frontier.follow(this);
            return;
        }
        swimming=!fly&&wet(x,y+.55,z);submerged=wet(x,y+1.62,z);
        double speed=fly?(fast?13:7):swimming?(fast?3.35:2.55):(fast?6.3:4.55);
        if(swimming&&armor.has(Armor.Perk.FINS))speed*=1.6;
        if(fast&&!swimming&&!fly&&armor.has(Armor.Perk.DASH))speed*=1.25;
        speed*=dt/max(1,hypot(right,fwd));
        boolean press=up&&!jumped;
        jumped=up;
        if(swimming||fly)airJump=false;
        double dx=(cos(yaw)*right-sin(yaw)*fwd)*speed,dz=(-cos(yaw)*fwd-sin(yaw)*right)*speed;
        double ox=x,oz=z;
        if(dx!=0)moveAxis(x+dx,z);
        if(dz!=0)moveAxis(x,z+dz);
        double distance=hypot(x-ox,z-oz);
        stride+=distance*2.56;
        gait+=(min(1,distance/max(.0001,dt*3))-gait)*min(1,dt*12);
        if(fly)vy=((up?1:0)-(down?1:0))*6;
        else if(swimming){
            double target=up?4.5:down?-4.2:submerged?.95:-.85;
            vy+=(target-vy)*(1-exp(-dt*6.8));
            if(up&&!submerged&&(abs(x-ox-dx)>.0001||abs(z-oz-dz)>.0001))vy=9.65;
        }else if(grounded&&up){vy=9.65;airJump=true;}
        else if(press&&airJump&&armor.has(Armor.Perk.JUMP)){vy=9.65;airJump=false;}
        else vy=max(-45,vy-dt*(vy>0?36:43));
        grounded=false;
        if(!collision(x,y+vy*dt,z))y+=vy*dt;
        else{
            if(vy<0){grounded=true;airJump=false;y=support(x,y,z);}
            else y=floor(y+1.8+.5)-1.8;
            vy=0;
        }
        frontier.follow(this);
    }
    record Hit(int a,int b,int c,int id,int nx,int ny,int nz,double d){}
    double dx(){return -sin(yaw)*cos(pitch);}
    double dy(){return sin(pitch);}
    double dz(){return -cos(yaw)*cos(pitch);}
    Hit aim(){
        int a=(int)x,b=(int)(y+1.62),c=(int)z;
        double vx=dx(),vy=dy(),vz=dz();
        for(double d=.015;d<(creative?10:6);d+=.015){
            int i=(int)floor(x+d*vx),j=(int)floor(y+1.62+d*vy),k=(int)floor(z+d*vz);
            int id=get(i,j,k);
            if(id>0&&(id!=11||creative||item()==25)&&y+1.62+d*vy<=Slopes.top(this,i,j,k,x+d*vx,z+d*vz,0)){
                if(i==a&&b==j&&c==k&&Slopes.at(this,i,j,k)>=0)b=j+1;
                if(!plant(id)||y+1.62+d*vy-j<(id==39?.22:id==25?.13:.86)&&abs(x+d*vx-i-.5)<.36&&abs(z+d*vz-k-.5)<.36)
                    return new Hit(i,j,k,id,a,b,c,d);
            }
            a=i;b=j;c=k;
        }
        return null;
    }
    String requirement(int b){
        if(creative)return "";
        if(b==Sites.STEEL||b==Sites.EMBER){
            if(vault.sealed(this))return "Defeat the Cinder King";
            return item()==34||item()==Vault.PICK?"":"Use an iron pickaxe";
        }
        if(b==Sites.BOX||b==Sites.RELIC)return "Right click to open";
        if(b==Sites.LOCK||b==Sites.SEAL||b==Sites.GATE||b==Sites.WALL)return "Vault masonry";
        if(b==17)return "Bedrock";
        if(b==11)return "Select a lily pad";
        if(b==3||b==12||b==13||b==14||b==37||b==55){
            if(item()!=28&&item()!=31&&item()!=34&&item()!=Vault.PICK)return "Equip a pickaxe";
            if(b==13&&item()<31)return "Use a stone pickaxe";
            if(b==14&&item()<34)return "Use an iron pickaxe";
        }
        return "";
    }
    double duration(int b){
        if(creative)return .115;
        if(item()==Vault.PICK&&(b==3||b==12||b==13||b==14||b==55||b==85||b==86))return .135;
        int type=item()>=28&&item()<=36?(item()-28)%3:-1,tier=1+(item()-28)/3;
        if(plant(b)||leaf(b))return .16;
        if(logBlock(b)||b==15||b==16)return type==1?.36/tier:1.02;
        if(b==1||b==2||b==4||b==38||b==26)return type==2?.16/tier:.42;
        return .85/(type==0?max(1,tier):1)/(type==0&&armor.has(Armor.Perk.MINER)?1.35:1);
    }
    boolean mine(Hit h){
        if(h==null||h.b<=0||get(h.a,h.b,h.c)!=h.id||!requirement(h.id).isEmpty())return false;
        set(h.a,h.b,h.c,0);
        int loot=switch(h.id){
            case Sites.STEEL->Vault.STAR;case Sites.EMBER->Vault.CRYSTAL;
            case Sites.EMPTY,Sites.SHELF,Sites.CARTON->15;case Sites.STEP->3;
            case 39->48;default->h.id>=80?59:h.id;
        };
        drop(loot,1,h.a+.5,h.b+.42,h.c+.5);
        int above=get(h.a,h.b+1,h.c);
        if(plant(above)){drop(above==39?48:above,1,h.a+.5,h.b+1.42,h.c+.5);set(h.a,h.b+1,h.c,0);}
        return true;
    }
    boolean place(Hit h){
        if(h==null)return false;
        int id=item();
        if(!creative&&vault.site!=null&&y<15&&get(vault.x(this),7,vault.z(this))==Sites.SEAL){
            message("Clear the vault before building here");return false;
        }
        if(id==53&&h.id==1){
            for(int i=-2;i<=2;i++)for(int k=-2;k<=2;k++)if(get(i+h.a,h.b,h.c+k)==1&&get(i+h.a,h.b+1,h.c+k)==0&&(i*k==0||random()<.3))set(i+h.a,h.b+1,h.c+k,19+(int)(random()*3));
            add(53,-1);return true;
        }
        if(!placeable(id)||inv[id]<1)return false;
        boolean replace=plant(h.id);
        int a=replace?h.a:h.nx,b=replace?h.b:h.ny,c=replace?h.c:h.nz;
        if(!in(a,b,c)||b==0||solid(get(a,b,c)))return false;
        if(solid(id)&&abs(a+.5-x)<.791&&abs(c+.5-z)<.791&&y<b+1&&y+1.8>b)return false;
        if(plant(id)&&(id==25?get(a,b-1,c)!=11:!solid(get(a,b-1,c))))return false;
        if(plant(get(a,b,c)))drop(get(a,b,c),1,a+.5,b+.5,c+.5);
        set(a,b,c,id);add(id,-1);return true;
    }
    static double dist(double x,double y,double z){return sqrt(x*x+y*y+z*z);}
    static class Entity {
        boolean bound;int kind,hp; double x,y,z,vx,vy,vz,timer,flash,heading;
        Entity(int k,double x,double y,double z){kind=k;hp=k==Vault.BOSS?Vault.LIFE:k==ZOMBIE?15:k==GHOST?9:k==1?6:8;this.x=x;this.y=y;this.z=z;timer=1.2;}
        double walk,stun,wind;int power;
        double height(){return switch(kind){case Vault.BOSS->2.95;case 2,9,ZOMBIE->1.85;case GHOST->1.27;case 5->1.43;case 7->.25;case 8->.65;default->.82;};}
        boolean enemy(){return kind==ZOMBIE||kind==GHOST||kind==Vault.BOSS;}
        boolean targetable(){return hp>0&&(enemy()||kind>=5&&kind<=8);}
    }
    final List<Entity> entities=new ArrayList<>();
    boolean night(){return hour%24>=18.6||hour%24<5.7;}
    void strike(Entity m,int points){
        if(m.hp<=0||m.kind==Vault.BOSS&&!vault.inChamber(this))return;
        m.flash=.2;m.hp-=points;
        if(m.enemy()){lastHit=m;hitTime=1.9;}
        if(m.hp>0)return;
        if(m.kind==Vault.BOSS){vault.defeat(this);return;}
        if(m.kind==8||m.kind==GHOST)drop(47,2,m.x,m.y+.35,m.z);
        else if(m.kind==ZOMBIE){
            drop(52,1,m.x,m.y+.5,m.z);drop(54,2,m.x+.19,m.y+.48,m.z);drop(50,3,m.x-.22,m.y+.5,m.z);
        }else drop(m.kind==7?53:52,1,m.x,m.y+.25,m.z);
    }
    void knock(Entity m,double force,double stun){
        if(m.kind==Vault.BOSS)return;
        double range=max(.01,hypot(m.x-x,m.z-z));
        m.vx=force*(m.x-x)/range;m.vz=force*(m.z-z)/range;
        m.wind=0;m.stun=stun;
    }
    boolean fight(Hit hit){
        if(creative)return false;
        if(attack>0)return true;
        int id=item();
        if(id==49||id==SLING||id==Vault.ARBALEST){
            boolean sling=id==SLING;
            int ammo=sling?ROCK:50;
            if(inv[ammo]==0){message(sling?"Craft rocks from stone":"No arrows");return true;}
            Entity shot=new Entity(sling?SHOT:4,x,y+1.62,z);
            double speed=id==Vault.ARBALEST?34:sling?21:24;
            shot.vx=dx()*speed;shot.vy=dy()*speed;shot.vz=dz()*speed;shot.heading=yaw+PI;
            shot.power=(id==Vault.ARBALEST?13:sling?4:5)+(armor.has(Armor.Perk.HUNTER)?2:0);
            shot.timer=3;entities.add(shot);add(ammo,-1);
            attack=(id==Vault.ARBALEST?.61:sling?.32:.45)*(armor.has(Armor.Perk.HASTE)?.7:1);
            return true;
        }
        double reach=id==HAMMER?3.1:id==BAT||id==Vault.SABER?4.1:3.8;
        double near=hit==null?reach:min(hit.d+.2,reach);
        Entity best=null;
        for(Entity m:entities)if(m.targetable()){
            double a=m.x-x,b=m.y+m.height()*.5-y-1.62,c=m.z-z,d=a*dx()+b*dy()+c*dz();
            if(d>0&&d<near&&hypot(a-dx()*d,c-dz()*d)<.64&&abs(b-dy()*d)<m.height()*.62
                &&clear(x,y+1.62,z,a,b,c)){near=d;best=m;}
        }
        if(best==null){
            if(id!=BAT&&id!=HAMMER&&id!=Vault.SABER)return false;
            attack=id==HAMMER?.92:.46;return true;
        }
        int bonus=armor.has(Armor.Perk.POWER)?2:0;
        if(id==HAMMER){
            strike(best,9+bonus);knock(best,3,.55);
            for(Entity m:entities)if(m!=best&&m.enemy()&&m.hp>0&&dist(m.x-best.x,m.y-best.y,m.z-best.z)<2.25
                    &&clear(best.x,best.y+.8,best.z,m.x-best.x,m.y-best.y,m.z-best.z)){
                strike(m,4+bonus);knock(m,3,.42);
            }
            attack=.92;
        }else if(id==Vault.SABER){
            strike(best,10+bonus);attack=.37;
            if(best.hp<=0)hp=min(16,hp+2);
        }else if(id==BAT){
            strike(best,5+bonus);knock(best,15,.26);attack=.46;
        }else{
            strike(best,bonus+(id==51?5:id==29||id==32||id==35?4:2));attack=.31;
        }
        return true;
    }
    void hurt(Entity source,int n){
        if(damage>0||creative||peaceful)return;
        damage=1;
        if(armor.has(Armor.Perk.WARD)&&wardTimer<=0){
            wardTimer=12;message("Ward blocked a hit");return;
        }
        // Carry fractional protection forward so a single piece matters on small hits.
        mitigation+=n*armor.protection();
        hp-=n-mitigation/100;mitigation%=100;
        regen=armor.has(Armor.Perk.MEND)?3.5:7;
        if(source!=null&&armor.has(Armor.Perk.THORNS))strike(source,3);
    }
    void projectile(Entity m,double dt){
        m.x+=m.vx*dt;m.y+=m.vy*dt;m.z+=m.vz*dt;m.vy-=dt*(m.kind==SHOT?9:3.5);
        if(m.timer<=0||Slopes.inside(this,m.x,m.y,m.z)){m.hp=0;return;}
        for(Entity t:entities)if(t.targetable()&&hypot(t.x-m.x,t.z-m.z)<.53&&m.y>t.y-.09&&m.y<t.y+t.height()+.09){
            strike(t,m.power);if(m.power>=13&&t.kind!=Vault.BOSS)knock(t,1,.44);m.hp=0;break;
        }
    }
    void spawnEnemy(){
        int kind=(spawnIndex%2==0)?ZOMBIE:GHOST;
        for(int i=0;i<36;i++){
            double angle=random()*PI*2,r=8+random()*4;
            int a=(int)(x+sin(angle)*r),c=(int)(z+cos(angle)*r);
            for(int off=0;off<=9;off++){
                int b=(int)y+(off%2==0?off/2:-(off+1)/2);
                if(b<=1||b>=H||!solid(get(a,b-1,c))||get(a,b,c)==11||collision(a+.5,b,c+.5))continue;
                entities.add(new Entity(kind,a+.5,b,c+.5));spawnIndex++;return;
            }
        }
    }
    void pursue(Entity m,double dt,double a,double c,double d){
        m.heading=atan2(a,c);
        if(m.stun>0){
            m.stun-=dt;
            double nx=m.x+m.vx*dt,nz=m.z+m.vz*dt;
            if(!collision(nx,m.y,nz)){m.x=nx;m.z=nz;}
            m.vx*=exp(-5*dt);m.vz*=exp(-5*dt);return;
        }
        boolean ghost=m.kind==GHOST;
        double range=ghost?1.95:1.62;
        if(ghost){
            // A wisp can pass through obstacles, but must emerge and charge in sight.
            m.walk+=dt*3;
            m.y+=clamp(y+.55+.16*sin(m.walk)-m.y,-2.6*dt,2.6*dt);
        }else if(!collision(m.x,m.y-dt*7,m.z))m.y-=dt*7;
        else m.y=support(m.x,m.y,m.z);
        boolean visible=abs(m.y-y)<1.35&&!solid(get((int)m.x,(int)(m.y+.84),(int)m.z))&&clear(m.x,m.y+.84,m.z,a,y-m.y,c);
        if(d>range-.43||!visible){
            double step=dt*(ghost?2.15:1.63);
            if(ghost){m.x+=a*step/d;m.z+=c*step/d;}
            else{
                // Try a straight step, a ledge, then glancing directions round corners.
                for(double turn:TURNS){
                    double nx=m.x+step*sin(m.heading+turn),nz=m.z+step*cos(m.heading+turn);
                    double stepY=stepHeight(nx,m.y,nz);
                    if(collision(nx,stepY,nz)){
                        if(collision(nx,m.y+1,nz)||collision(m.x,m.y+1,m.z))continue;
                        m.y++;
                    }else m.y=stepY;
                    m.x=nx;m.z=nz;m.walk+=step*5;break;
                }
            }
        }
        if(!visible||d>range){m.wind=0;return;}
        if(m.timer>0)return;
        m.wind+=dt/(ghost?.74:.38);
        if(m.wind>=1){
            hurt(m,ghost?3:4);m.wind=0;m.timer=ghost?1.9:1.35;
            if(ghost)knock(m,10,.41);
        }
    }
    static final double[] TURNS={0,.72,-.72,1.44,-1.44,1.91,-1.91};

    static World training()throws IOException{
        World w=new World(false);
        w.training=true;w.populated=true;w.hour=22;w.spawnTime=16;
        w.set(62,26,77,16);w.set(63,26,76,24);w.set(66,26,76,37);
        w.add(BAT,1);w.add(HAMMER,1);w.add(SLING,1);w.add(ROCK,64);w.add(3,16);w.add(56,48);
        w.equip(BAT);
        w.entities.add(new Entity(ZOMBIE,63,26,71.5));
        w.entities.add(new Entity(GHOST,66.5,26.6,70));
        for(Entity m:w.entities)m.stun=3;
        w.message("Practice   •   2 Bat    3 Hammer    4 Slingshot    E Armor    M Leave");w.notice=8;
        return w;
    }
    boolean populated;
    Entity echo;
    double seen;
    int ground(int a,int c){
        for(int b=H-2;b>1;b--){
            int id=get(a,b-1,c);
            if(id==11||leaf(id)||logBlock(id))return -1;
            if(solid(id))return b;
        }
        return -1;
    }
    void herd(int kind,int a,int c){
        for(int i=0;i<81;i++){
            int u=a+(i*5%9)-4,v=c+(i/9)-4,b=ground(u,v);
            if(i==0){u=a;v=c;b=ground(a,c);}
            if(b>0&&!collision(u+.5,b,v+.5)){
                entities.add(new Entity(kind,u+.5,b,v+.5));return;
            }
        }
    }
    void populate(){
        populated=true;
        if(frontier.ox!=0||frontier.oz!=0){
            for(int i=0;i<8;i++){
                double a=i*PI/4;
                herd(5+i%4,(int)(x+cos(a)*14),(int)(z+sin(a)*14));
            }
            return;
        }
        herd(0,65,73);herd(5,60,71);herd(6,67,75);herd(7,63,75);
        herd(5,78,59);herd(6,47,63);herd(7,73,84);herd(8,58,65);
    }
    // One draw per entry. Prefer sheltered spaces outside the initial line of sight.
    void encounter(int roll){
        if(roll!=0)return;
        double best=-1;
        for(int r=8;r<=18;r++)for(int i=0;i<72;i++){
            double angle=yaw+i*PI/36;
            int a=(int)(x+sin(angle)*r),c=(int)(z+cos(angle)*r),b=ground(a,c);
            if(b<1||abs(b-y)>6||collision(a+.5,b,c+.5))continue;
            double dx=a+.5-x,dz=c+.5-z;
            if(dx*dx()+dz*dz()>r*.15)continue;
            boolean cover=false;
            for(var v:SIDES)if(solid(get(a+v[0],b+1,c+v[1])))cover=true;
            double score=(cover?4:0)+(clear(x,y+1.62,z,dx,b-y,dz)?2:0)+random();
            if(score>best){echo=new Entity(9,a+.5,b,c+.5);best=score;}
        }
    }
    void haunt(double dt){
        if(echo==null)return;
        double a=echo.x-x,b=echo.y-y,c=echo.z-z,d=dist(a,b,c);
        echo.heading=atan2(-a,-c);
        if(d>42||d<1.7){echo=null;return;}
        if((a*dx()+b*dy()+c*dz())>.96*d&&clear(x,y+1.62,z,a,b,c))seen+=dt;
        if(seen>.24)echo=null;
    }
    void wildlife(double dt){
        if((flowTimer-=dt)<=0){flowStep();flowTimer=.14;}
        updateDrops(dt);haunt(dt);
        attack-=dt;notice-=dt;damage-=dt;regen-=dt;wardTimer-=dt;hitTime-=dt;
        if(hp<16&&regen<=0){hp++;regen=armor.has(Armor.Perk.MEND)?1.5:3;}
        if(!populated)populate();
        vault.tick(this);
        boolean hostile=!creative&&!peaceful&&(night()||y<21);
        if(hostile&&vault.site==null&&(spawnTime-=dt)<=0){
            if(entities.stream().filter(Entity::enemy).count()<5)spawnEnemy();
            spawnTime=5.4;
        }
        int n=entities.size();
        for(int i=0;i<n;i++){
            Entity m=entities.get(i);
            if(m.hp<=0)continue;
            m.timer-=dt;m.flash-=dt;
            double a=x-m.x,c=z-m.z,d=max(.01,hypot(a,c));
            if(m.kind==SHOT||m.kind==4){projectile(m,dt);continue;}
            if(m.kind==Vault.BOSS){vault.attack(this,dt);continue;}
            if(m.enemy()){
                if(!hostile||d>32){if(lastHit==m)lastHit=null;m.hp=0;continue;}
                pursue(m,dt,a,c,d);continue;
            }
            if(m.timer<0){m.heading=random()*PI*2;m.timer=6+random()*5;}
            if(m.timer>4&&m.timer<7){
                double speed=dt*(m.kind==7?.32:.71);
                double nx=m.x+speed*sin(m.heading),nz=m.z+speed*cos(m.heading);
                if(wet(nx,m.y-.2,nz)||wet(nx,m.y-1.2,nz)){m.heading+=PI;m.timer=2;}
                else if(!collision(nx,stepHeight(nx,m.y,nz),nz)){m.y=stepHeight(nx,m.y,nz);m.x=nx;m.z=nz;m.walk+=speed*5;}
                else if(!collision(nx,m.y+1,nz)){m.x=nx;m.y++;m.z=nz;}
            }
            if(wet(m.x,m.y+.45,m.z)&&!collision(m.x,m.y+dt*2,m.z))m.y+=dt*2;
            else if(!collision(m.x,m.y-dt*6,m.z))m.y-=dt*6;else m.y=support(m.x,m.y,m.z);
        }
        entities.removeIf(m->m.hp<=0);
        if(hp<=0){home();hp=16;spawnTime=9;entities.clear();lastHit=null;populated=training;message("Back home. Inventory kept.");}
    }
    void save(Path path)throws IOException{
        Files.createDirectories(path.getParent());
        Path tmp=path.resolveSibling(path.getFileName()+".tmp");
        try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))){
            out.writeInt(0x45564c31);out.writeBoolean(creative);out.writeBoolean(fly);out.writeBoolean(peaceful);
            for(double v:new double[]{x,y,z,yaw,pitch,hour})out.writeDouble(v);
            out.writeInt(slot);out.writeInt(hp);
            for(int i=0;i<64;i++)out.writeInt(inv[i]);for(int b:bar)out.writeInt(b);out.write(frontier.island);
            out.writeInt(drops.size());
            for(Drop d:drops){
                out.writeByte(d.id);out.writeInt(d.amount);
                out.writeDouble(d.x);out.writeDouble(d.y);out.writeDouble(d.z);out.writeDouble(d.age);
            }
            out.writeInt(flow.size());
            for(int p:flow)out.writeInt(p);
            armor.write(out);
            out.writeInt(mitigation);out.writeDouble(max(0,wardTimer));
            frontier.write(out);
            // Keep the original inventory layout. Portable vehicles are always packed on load.
            out.writeByte(68|(creative?0:inv[CART]+2*inv[RAFT]));
            for(int id=Vault.STAR;id<inv.length;id++)out.writeInt(inv[id]);
            out.writeInt(frontier.terrain.protectedRegions.size());
            for(var region:frontier.terrain.protectedRegions){out.writeLong(region.x());out.writeLong(region.z());}
            out.writeInt(frontier.terrain.compactStores.size());
            for(var region:frontier.terrain.compactStores){out.writeLong(region.x());out.writeLong(region.z());}
        }
        if((oldSites||oldStores)&&Files.exists(path)){
            Path backup=path.resolveSibling(path.getFileName()+(legacy?".pre-armor":oldStores?".pre-stores":".pre-vaults"));
            if(!Files.exists(backup))Files.copy(path,backup);
            oldSites=oldStores=legacy=false;
        }
        try{Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}
    }
    void preserveBuilds()throws IOException{
        // Old saves have no structure version. Keep old terrain in regions with edits,
        // including the region containing a returning player outside the home island.
        var keep=new HashSet<Terrain.Chunk>();
        for(var key:frontier.edits.keySet())keep.add(new Terrain.Chunk(key.x()&-64L,key.z()&-64L));
        var here=new Terrain.Chunk(worldX()&-64L,worldZ()&-64L);
        if(!here.original())keep.add(here);
        frontier.terrain=new Terrain(frontier.terrain.seed,keep);
        if(worldX()>=53&&worldX()<=59&&worldZ()>=74&&worldZ()<=84&&y<35)return;
        try(var in=new GZIPInputStream(asset("grassland.gz"))){
            byte[] pristine=in.readAllBytes();
            for(int i=53;i<=59;i++)for(int j=22;j<=34;j++)for(int k=74;k<=84;k++){
                int p=idx(i,j,k);
                if(pristine[p]!=frontier.island[p])return;
            }
        }
        Sites.hut(frontier.island);
    }
    static World load(Path path,boolean creative)throws IOException{
        World w=new World(creative);if(!Files.exists(path))return w;
        w.oldSites=true;
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))))){
            if(in.readInt()!=0x45564c31||in.readBoolean()!=creative)throw new IOException("Invalid save "+path);
            w.fly=in.readBoolean();w.peaceful=in.readBoolean();
            w.x=in.readDouble();w.y=in.readDouble();w.z=in.readDouble();w.yaw=in.readDouble();w.pitch=in.readDouble();w.hour=in.readDouble();
            w.slot=in.readInt();w.hp=in.readInt();
            for(int i=0;i<64;i++)w.inv[i]=in.readInt();for(int i=0;i<7;i++)w.bar[i]=in.readInt();
            in.readFully(w.frontier.island);
            // Original worlds end after the terrain array.
            w.legacy=true;
            int first=in.read();
            if(first!=-1){
                int n=(first<<24)|(in.readUnsignedByte()<<16)|in.readUnsignedShort();
                if(n<0||n>S*H)throw new IOException("Invalid drop count");
                for(int i=0;i<n;i++){
                    Drop d=new Drop(in.readUnsignedByte(),in.readInt(),in.readDouble(),in.readDouble(),in.readDouble());
                    d.age=in.readDouble();d.vy=0;
                    if(d.id<1||d.id>=64&&d.id!=Vault.STAR&&d.id!=Vault.CRYSTAL||d.amount<=0)throw new IOException("Invalid drop");
                    w.drops.add(d);
                }
                int next=in.readInt();
                if(next<0||next>S*H)throw new IOException("Invalid flow count");
                for(int i=0;i<next;i++){
                    int p=in.readInt();if(p<0||p>=S*H)throw new IOException("Invalid flow");
                    w.flow.add(p);
                }
                in.mark(1);
                if(in.read()!=-1){
                    in.reset();w.armor.read(in);
                    w.mitigation=in.readInt();w.wardTimer=in.readDouble();
                    if(w.mitigation<0||w.mitigation>=100||!(w.wardTimer>=0&&w.wardTimer<=12))
                        throw new IOException("Invalid armor data");
                    w.frontier.read(in);
                    int vehicles=in.read();
                    if(vehicles>=64&&vehicles<=71){
                        w.oldSites=false;
                        for(int id=Vault.STAR;id<w.inv.length;id++){
                            w.inv[id]=in.readInt();
                            if(w.inv[id]<0)throw new IOException("Invalid vault inventory");
                        }
                        int count=in.readInt();
                        if(count<0||count>1000000)throw new IOException("Invalid region count");
                        var keep=new HashSet<Terrain.Chunk>();
                        for(int i=0;i<count;i++)keep.add(new Terrain.Chunk(in.readLong(),in.readLong()));
                        var compact=new HashSet<Terrain.Chunk>();
                        if(vehicles<68){
                            w.oldStores=true;
                            for(var key:w.frontier.edits.keySet())
                                compact.add(new Terrain.Chunk(key.x()&-64L,key.z()&-64L));
                            compact.add(new Terrain.Chunk(w.worldX()&-64L,w.worldZ()&-64L));
                        }else{
                            int nStores=in.readInt();
                            if(nStores<0||nStores>1000000)throw new IOException("Invalid shop region count");
                            for(int i=0;i<nStores;i++)compact.add(new Terrain.Chunk(in.readLong(),in.readLong()));
                        }
                        w.frontier.terrain=new Terrain(w.frontier.terrain.seed,keep,compact);
                        vehicles&=3;
                    }else if(vehicles!=-1&&(creative||vehicles<1||vehicles>3))throw new IOException("Invalid vehicle data");
                    if(in.read()!=-1)throw new IOException("Unexpected world data");
                    if(!creative&&vehicles!=-1){w.inv[CART]=vehicles&1;w.inv[RAFT]=vehicles>>1;}
                    w.legacy=false;
                }
            }
        }
        if(w.oldSites)w.preserveBuilds();
        w.frontier.fill(w);
        return w;
    }
}
