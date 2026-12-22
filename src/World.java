import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static java.lang.Math.*;

final class World {
    static final int N=128,H=68,S=N*N;
    static final int[] CATALOG={1,2,3,4,15,61,57,58,59,60,62,63,5,7,9,6,8,10,27,11,26,38,17,12,13,14,16,55,37,24,18,19,20,21,22,23,25,39,40};
    static final int[][] RECIPES={
        // Product, count, station, then ingredient/count pairs. -1 accepts any trunk.
        {15,4,0,-1,1},{16,1,0,15,4},{46,4,0,15,2},{24,4,0,12,1,46,1},
        {28,1,16,15,3,46,2},{29,1,16,15,3,46,2},{30,1,16,15,1,46,2},
        {31,1,16,3,3,46,2},{32,1,16,3,3,46,2},{33,1,16,3,1,46,2},
        {51,1,16,3,2,46,1},{55,1,16,3,8},{56,1,55,13,1,12,1},
        {34,1,16,56,3,46,2},{35,1,16,56,3,46,2},{36,1,16,56,1,46,2},
        {49,1,16,46,3,47,3},{50,4,0,46,1,48,1,54,1},{53,3,0,52,1},{37,2,16,14,1,15,1}
    };
    final byte[] blocks;
    final int[] inv=new int[64],bar=new int[7];
    int slot,hp=16,revision=1;
    final boolean creative;
    boolean fly,grounded,peaceful;
    double x,y,z,yaw,pitch,vy,hour=8,damage,regen,attack,spawnTime;
    String note="";
    double notice;
    static InputStream asset(String name) {
        return Objects.requireNonNull(World.class.getResourceAsStream("/"+name),name);
    }
    World(boolean creative) throws IOException {
        this.creative=fly=creative;
        try(var in=new GZIPInputStream(asset("grassland.gz"))){blocks=in.readAllBytes();}
        if(blocks.length!=S*H)throw new IOException("Invalid terrain");
        if(creative){
            for(int b:CATALOG)inv[b]=1;
            System.arraycopy(new int[]{0,1,15,57,58,37,4},0,bar,0,7);slot=1;
        }
        home();
    }
    void message(String s){note=s;notice=2;}
    static int idx(int a,int b,int c){return a+c*N+b*S;}
    static boolean in(int a,int b,int c){return a>=0&&a<N&&c>=0&&c<N&&b>=0&&b<H;}
    int get(int a,int b,int c){return in(a,b,c)?blocks[idx(a,b,c)]:0;}
    void set(int a,int b,int c,int t){if(in(a,b,c)&&b>0){blocks[idx(a,b,c)]=(byte)t;revision++;}}
    static boolean plant(int b){return b>=18&&b<=25||b==39||b==40;}
    static boolean solid(int b){return b>0&&b!=11&&!plant(b);}
    static boolean logBlock(int b){return b==5||b==7||b==9;}
    static boolean leaf(int b){return b==6||b==8||b==10||b==27;}
    static boolean tool(int b){return b>=28&&b<=36||b==49||b==51;}
    static boolean placeable(int b){return b>0&&!tool(b)&&(b<=40||b>=57||b==55);}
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
        if(creative||tool(r[0])&&inv[r[0]]>0||!near(r[2]))return false;
        for(int i=3;i<r.length;i+=2)if(count(r[i])<r[i+1])return false;
        return true;
    }
    boolean craft(int[] r){
        if(!can(r))return false;
        for(int i=3;i<r.length;i+=2)add(r[i],-r[i+1]);
        add(r[0],r[1]);equip(r[0]);return true;
    }
    void home(){
        x=64.5;z=78.5;vy=yaw=0;pitch=-.104;grounded=false;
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
            for(int k=(int)(c-.29);k<=c+.29;k++)if(solid(get(i,j,k)))return true;
        return false;
    }
    void move(double dt,int right,int fwd,boolean up,boolean down,boolean fast){
        boolean water=get((int)x,(int)(y+.45),(int)z)==11;
        double speed=(fly?fast?13:7:water?2.6:fast?5.9:4.15)*dt/max(1,hypot(right,fwd));
        double dx=(cos(yaw)*right-sin(yaw)*fwd)*speed,dz=(-cos(yaw)*fwd-sin(yaw)*right)*speed;
        boolean blocked=false;
        if(!collision(x+dx,y,z))x+=dx;else blocked=true;
        if(!collision(x,y,z+dz))z+=dz;else blocked=true;
        if(fly)vy=((up?1:0)-(down?1:0))*6;
        else if(water&&up)vy=5.2;
        else if(grounded&&(up||blocked&&!collision(x+dx,y+1.05,z+dz)))vy=7.65;
        else vy=max(water?-2.4:-28,vy-dt*(water?9:22));
        grounded=false;
        if(!collision(x,y+vy*dt,z))y+=vy*dt;
        else{if(vy<0){grounded=true;y=round(y);}vy=0;}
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
            if(id>0&&(id!=11||creative||item()==25)){
                if(!plant(id)||y+1.62+d*vy-j<(id==39?.22:id==25?.13:.86)&&abs(x+d*vx-i-.5)<.36&&abs(z+d*vz-k-.5)<.36)
                    return new Hit(i,j,k,id,a,b,c,d);
            }
            a=i;b=j;c=k;
        }
        return null;
    }
    String requirement(int b){
        if(creative)return "";
        if(b==17)return "Bedrock";
        if(b==11)return "Select a lily pad";
        if(b==3||b==12||b==13||b==14||b==37||b==55){
            if(item()!=28&&item()!=31&&item()!=34)return "Equip a pickaxe";
            if(b==13&&item()<31)return "Use a stone pickaxe";
            if(b==14&&item()<34)return "Use an iron pickaxe";
        }
        return "";
    }
    double duration(int b){
        if(creative)return .115;
        int type=item()>=28&&item()<=36?(item()-28)%3:-1,tier=1+(item()-28)/3;
        if(plant(b)||leaf(b))return .16;
        if(logBlock(b)||b==15||b==16)return type==1?.36/tier:1.02;
        if(b==1||b==2||b==4||b==38||b==26)return type==2?.16/tier:.42;
        return .85/max(1,tier);
    }
    boolean mine(Hit h){
        if(h==null||h.b<=0||get(h.a,h.b,h.c)!=h.id||!requirement(h.id).isEmpty())return false;
        set(h.a,h.b,h.c,0);add(h.id==39?48:h.id,1);
        int above=get(h.a,h.b+1,h.c);
        if(plant(above)){add(above==39?48:above,1);set(h.a,h.b+1,h.c,0);}
        return true;
    }
    boolean place(Hit h){
        if(h==null)return false;
        int id=item();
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
        if(plant(get(a,b,c)))add(get(a,b,c),1);
        set(a,b,c,id);add(id,-1);return true;
    }
    static double dist(double x,double y,double z){return sqrt(x*x+y*y+z*z);}
    static class Entity {
        int kind,hp; double x,y,z,vx,vy,vz,timer,flash,heading;
        Entity(int k,double x,double y,double z){kind=k;hp=k==1?6:8;this.x=x;this.y=y;this.z=z;timer=1.2;}
        double height(){return kind==2?1.85:.82;}
    }
    final List<Entity> entities=new ArrayList<>();
    boolean night(){return hour%24>=18.6||hour%24<5.7;}
    void shoot(double a,double b,double c,double vx,double vy,double vz,boolean player){
        Entity q=new Entity(player?4:3,a,b,c);q.vx=vx;q.vy=vy;q.vz=vz;q.timer=3;entities.add(q);
    }
    void strike(Entity m,int points){
        m.flash=.2;m.timer=.65;m.hp-=points;
        if(m.hp<=0){
            if(m.kind==1){add(47,2);message("+2 silk");}
            else{add(52,1);add(54,2);add(50,3);message("+1 bone   +2 feathers   +3 arrows");}
        }
    }
    boolean fight(Hit hit){
        if(creative)return false;
        if(attack>0)return true;
        if(item()==49){
            if(inv[50]==0){message("No arrows");return true;}
            shoot(x,y+1.62,z,dx()*24,dy()*24,dz()*24,true);add(50,-1);attack=.45;return true;
        }
        double near=hit==null?3.8:min(hit.d+.2,3.8);Entity best=null;
        for(Entity m:entities)if(m.kind==1||m.kind==2){
            double a=m.x-x,b=m.y+m.height()*.5-y-1.62,c=m.z-z,d=a*dx()+b*dy()+c*dz();
            if(d>0&&d<near&&hypot(a-dx()*d,c-dz()*d)<.7&&abs(b-dy()*d)<m.height()*.64){near=d;best=m;}
        }
        if(best==null)return false;
        strike(best,item()==51?5:item()==29||item()==32||item()==35?4:2);attack=.31;return true;
    }
    void hurt(int n){
        if(damage>0||creative||peaceful)return;
        damage=1;hp-=n;regen=7;
    }
    void wildlife(double dt){
        attack-=dt;notice-=dt;damage-=dt;regen-=dt;
        if(hp<16&&regen<=0){hp++;regen=3;}
        if(entities.isEmpty())entities.add(new Entity(0,65.5,26,73.5));
        boolean hostile=!creative&&!peaceful&&(night()||y<21);
        if(hostile&&(spawnTime-=dt)<0&&entities.size()<7){
            for(int i=0;i<30;i++){
                double angle=random()*PI*2;
                int a=(int)(x+sin(angle)*10),c=(int)(z+cos(angle)*10),b=(int)y+4;
                while(b>y-5&&!solid(get(a,b-1,c)))b--;
                if(b>y-5&&b>1&&get(a,b,c)!=11&&!collision(a+.5,b,c+.5)){
                    entities.add(new Entity(1+entities.size()%2,a+.5,b,c+.5));break;
                }
            }spawnTime=4.6;
        }
        int n=entities.size();
        for(int i=0;i<n;i++){
            Entity m=entities.get(i);m.timer-=dt;m.flash-=dt;
            double a=x-m.x,c=z-m.z,d=max(.01,hypot(a,c));
            if(m.kind>=3){
                m.x+=m.vx*dt;m.y+=m.vy*dt;m.z+=m.vz*dt;m.vy-=dt*(m.kind==4?3.5:.35);
                if(m.timer<=0||solid(get((int)m.x,(int)m.y,(int)m.z))){m.hp=0;continue;}
                if(m.kind==3&&d<.45&&m.y>y&&m.y<y+1.8){hurt(3);m.hp=0;}
                if(m.kind==4)for(Entity t:entities)if((t.kind==1||t.kind==2)&&t.hp>0&&hypot(t.x-m.x,t.z-m.z)<.58&&m.y>t.y-.09&&m.y<t.y+t.height()+.09){strike(t,5);m.hp=0;break;}
                continue;
            }
            if(m.kind!=0&&(!hostile||d>30)){m.hp=0;continue;}
            if(m.kind==0){if(m.timer<0){m.heading=random()*PI*2;m.timer=6+random()*5;}a=sin(m.heading);c=cos(m.heading);d=1;}
            else m.heading=atan2(a,c);
            if(m.kind==0?m.timer>5&&m.timer<7:d>(m.kind==2?7:1.05)){
                double speed=dt*(m.kind==0?.71:m.kind==1?1.74:1.05)/d;
                double nx=m.x+speed*a,nz=m.z+speed*c;
                if(!collision(nx,m.y,nz)){m.x=nx;m.z=nz;}
                else if(!collision(nx,m.y+1,nz)){m.x=nx;m.y++;m.z=nz;}
            }
            if(!collision(m.x,m.y-dt*6,m.z))m.y-=dt*6;else m.y=round(m.y);
            if(m.timer<=0&&m.kind==1&&d<1.5&&abs(m.y-y)<1.4){hurt(2);m.timer=1.6;}
            if(m.timer<=0&&m.kind==2&&d<14){shoot(m.x,m.y+1.32,m.z,8*a/d,8*(y-m.y-.35)/d+.022*d,8*c/d,false);m.timer=2.8;}
        }
        entities.removeIf(m->m.hp<=0);
        if(hp<=0){home();hp=16;spawnTime=9;entities.clear();message("Back home. Inventory kept.");}
    }
    void save(Path path)throws IOException{
        Files.createDirectories(path.getParent());
        Path tmp=path.resolveSibling(path.getFileName()+".tmp");
        try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))){
            out.writeInt(0x45564c31);out.writeBoolean(creative);out.writeBoolean(fly);out.writeBoolean(peaceful);
            for(double v:new double[]{x,y,z,yaw,pitch,hour})out.writeDouble(v);
            out.writeInt(slot);out.writeInt(hp);
            for(int n:inv)out.writeInt(n);for(int b:bar)out.writeInt(b);out.write(blocks);
        }
        try{Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}
    }
    static World load(Path path,boolean creative)throws IOException{
        World w=new World(creative);if(!Files.exists(path))return w;
        try(var in=new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))){
            if(in.readInt()!=0x45564c31||in.readBoolean()!=creative)throw new IOException("Invalid save "+path);
            w.fly=in.readBoolean();w.peaceful=in.readBoolean();
            w.x=in.readDouble();w.y=in.readDouble();w.z=in.readDouble();w.yaw=in.readDouble();w.pitch=in.readDouble();w.hour=in.readDouble();
            w.slot=in.readInt();w.hp=in.readInt();
            for(int i=0;i<64;i++)w.inv[i]=in.readInt();for(int i=0;i<7;i++)w.bar[i]=in.readInt();
            in.readFully(w.blocks);if(in.read()!=-1)throw new IOException("Unexpected data");
        }
        return w;
    }
}
