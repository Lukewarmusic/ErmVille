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
    // 11 is a source. 64..70 encode progressively shallower flowing cells.
    int raw(int a,int b,int c){return in(a,b,c)?blocks[idx(a,b,c)]:0;}
    int get(int a,int b,int c){int v=raw(a,b,c);return v>=64?11:v;}
    boolean wet(double a,double b,double c){
        int v=raw((int)floor(a),(int)floor(b),(int)floor(c));
        return v==11||v>=64&&b-floor(b)<(71-v)/8.;
    }
    final LinkedHashSet<Integer> flow=new LinkedHashSet<>();
    double flowTimer;
    void queue(int a,int b,int c){
        if(in(a,b,c)&&b>0)flow.add(idx(a,b,c));
    }
    void set(int a,int b,int c,int t){
        if(!in(a,b,c)||b==0||raw(a,b,c)==t)return;
        blocks[idx(a,b,c)]=(byte)t;revision++;
        queue(a,b,c);queue(a,b-1,c);queue(a,b+1,c);
        queue(a-1,b,c);queue(a+1,b,c);queue(a,b,c-1);queue(a,b,c+1);
    }
    static final int[][] SIDES={{1,0},{-1,0},{0,1},{0,-1}};
    void flowStep(){
        int budget=min(flow.size(),160);
        for(int i=0;i<budget;i++){
            var it=flow.iterator();int p=it.next();it.remove();
            int a=p%N,b=p/S,c=p/N%N,v=blocks[p];
            if(v!=0&&v<64)continue;
            int level=71;
            if(get(a,b+1,c)==11)level=64;
            else for(var off:SIDES){
                int u=a+off[0],r=c+off[1],source=raw(u,b,r);
                if(source==11)level=64;
                else if(source>=64&&solid(get(u,b-1,r)))level=min(level,source+1);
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
            boolean water=wet(d.x,d.y,d.z);
            d.vy=water?min(2.,d.vy+(12-5*d.vy)*dt):max(-20,d.vy-dt*19);
            double ny=d.y+d.vy*dt;
            int b=(int)floor(ny+(d.vy>0?.13:-.13));
            if(solid(get((int)d.x,b,(int)d.z))){
                if(solid(get((int)d.x,(int)d.y,(int)d.z)))d.y=floor(d.y)+1.14;
                else d.y=d.vy>0?b-.131:b+1.131;
                d.vy=d.vy< -2?-d.vy*.23:0;
            }else d.y=ny;
            double dx=x-d.x,dy=y+.83-d.y,dz=z-d.z,r=dist(dx,dy,dz);
            if(d.age<.55||r>1.65||!clear(d.x,d.y,d.z,dx,dy,dz))continue;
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
        for(int i=1;i<n;i++)if(solid(get((int)(a+dx*i/n),(int)(b+dy*i/n),(int)(c+dz*i/n))))return false;
        return true;
    }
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
        swimming=!fly&&wet(x,y+.55,z);submerged=wet(x,y+1.62,z);
        double speed=(fly?fast?13:7:swimming?fast?3.35:2.55:fast?6.3:4.55)*dt/max(1,hypot(right,fwd));
        double dx=(cos(yaw)*right-sin(yaw)*fwd)*speed,dz=(-cos(yaw)*fwd-sin(yaw)*right)*speed;
        double ox=x,oz=z;
        if(!collision(x+dx,y,z))x+=dx;
        if(!collision(x,y,z+dz))z+=dz;
        double distance=hypot(x-ox,z-oz);
        stride+=distance*2.56;
        gait+=(min(1,distance/max(.0001,dt*3))-gait)*min(1,dt*12);
        if(fly)vy=((up?1:0)-(down?1:0))*6;
        else if(swimming){
            double target=up?4.5:down?-4.2:submerged?.95:-.85;
            vy+=(target-vy)*(1-exp(-dt*6.8));
            if(up&&!submerged&&(abs(x-ox-dx)>.0001||abs(z-oz-dz)>.0001))vy=9.65;
        }else if(grounded&&up)vy=9.65;
        else vy=max(-45,vy-dt*(vy>0?36:43));
        grounded=false;
        if(!collision(x,y+vy*dt,z))y+=vy*dt;
        else{
            if(vy<0){grounded=true;y=round(y);}
            else y=floor(y+1.8+.5)-1.8;
            vy=0;
        }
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
        set(h.a,h.b,h.c,0);drop(h.id==39?48:h.id,1,h.a+.5,h.b+.42,h.c+.5);
        int above=get(h.a,h.b+1,h.c);
        if(plant(above)){drop(above==39?48:above,1,h.a+.5,h.b+1.42,h.c+.5);set(h.a,h.b+1,h.c,0);}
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
        if(plant(get(a,b,c)))drop(get(a,b,c),1,a+.5,b+.5,c+.5);
        set(a,b,c,id);add(id,-1);return true;
    }
    static double dist(double x,double y,double z){return sqrt(x*x+y*y+z*z);}
    static class Entity {
        int kind,hp; double x,y,z,vx,vy,vz,timer,flash,heading;
        Entity(int k,double x,double y,double z){kind=k;hp=k==1?6:8;this.x=x;this.y=y;this.z=z;timer=1.2;}
        double walk;
        double height(){return switch(kind){case 2,9->1.85;case 5->1.43;case 7->.25;case 8->.65;default->.82;};}
        boolean enemy(){return kind==1||kind==2||kind==8;}
        boolean targetable(){return hp>0&&(enemy()||kind>=5&&kind<=7);}
    }
    final List<Entity> entities=new ArrayList<>();
    boolean night(){return hour%24>=18.6||hour%24<5.7;}
    void shoot(double a,double b,double c,double vx,double vy,double vz,boolean player){
        Entity q=new Entity(player?4:3,a,b,c);q.vx=vx;q.vy=vy;q.vz=vz;q.timer=3;entities.add(q);
    }
    void strike(Entity m,int points){
        m.flash=.2;m.timer=.65;m.hp-=points;
        if(m.hp<=0){
            if(m.kind==1||m.kind==8)drop(47,2,m.x,m.y+.35,m.z);
            else if(m.kind==2){
                drop(52,1,m.x,m.y+.5,m.z);drop(54,2,m.x+.19,m.y+.48,m.z);drop(50,3,m.x-.22,m.y+.5,m.z);
            }else drop(m.kind==7?53:52,1,m.x,m.y+.25,m.z);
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
        for(Entity m:entities)if(m.targetable()){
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
        herd(0,65,73);herd(5,60,71);herd(6,67,75);herd(7,63,75);
        herd(5,78,59);herd(6,47,63);herd(7,73,84);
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
        attack-=dt;notice-=dt;damage-=dt;regen-=dt;
        if(hp<16&&regen<=0){hp++;regen=3;}
        if(!populated)populate();
        boolean hostile=!creative&&!peaceful&&(night()||y<21);
        if(hostile&&(spawnTime-=dt)<0&&entities.size()<14){
            for(int i=0;i<30;i++){
                double angle=random()*PI*2;
                int a=(int)(x+sin(angle)*10),c=(int)(z+cos(angle)*10),b=(int)y+4;
                while(b>y-5&&!solid(get(a,b-1,c)))b--;
                if(b>y-5&&b>1&&get(a,b,c)!=11&&!collision(a+.5,b,c+.5)){
                    entities.add(new Entity(switch(entities.size()%3){case 1->8;case 2->1;default->2;},a+.5,b,c+.5));break;
                }
            }spawnTime=4.6;
        }
        int n=entities.size();
        for(int i=0;i<n;i++){
            Entity m=entities.get(i);m.timer-=dt;m.flash-=dt;
            double a=x-m.x,c=z-m.z,d=max(.01,hypot(a,c));
            if(m.kind==3||m.kind==4){
                m.x+=m.vx*dt;m.y+=m.vy*dt;m.z+=m.vz*dt;m.vy-=dt*(m.kind==4?3.5:.35);
                if(m.timer<=0||solid(get((int)m.x,(int)m.y,(int)m.z))){m.hp=0;continue;}
                if(m.kind==3&&d<.45&&m.y>y&&m.y<y+1.8){hurt(3);m.hp=0;}
                if(m.kind==4)for(Entity t:entities)if(t.targetable()&&hypot(t.x-m.x,t.z-m.z)<.58&&m.y>t.y-.09&&m.y<t.y+t.height()+.09){strike(t,5);m.hp=0;break;}
                continue;
            }
            if(m.enemy()&&(!hostile||d>30)){m.hp=0;continue;}
            if(!m.enemy()){if(m.timer<0){m.heading=random()*PI*2;m.timer=6+random()*5;}a=sin(m.heading);c=cos(m.heading);d=1;}
            else m.heading=atan2(a,c);
            if(!m.enemy()?m.timer>4&&m.timer<7:d>(m.kind==2?7:1.05)){
                double speed=dt*(m.kind==7?.32:m.kind==8?2.65:m.kind==1?1.74:m.enemy()?1.05:.71)/d;
                double nx=m.x+speed*a,nz=m.z+speed*c;
                if(!m.enemy()&&(wet(nx,m.y-.2,nz)||wet(nx,m.y-1.2,nz))){m.heading+=PI;m.timer=2;}
                else if(!collision(nx,m.y,nz)){m.x=nx;m.z=nz;m.walk+=speed*d*5;}
                else if(!collision(nx,m.y+1,nz)){m.x=nx;m.y++;m.z=nz;}
            }
            if(wet(m.x,m.y+.45,m.z)&&!collision(m.x,m.y+dt*2,m.z))m.y+=dt*2;
            else if(!collision(m.x,m.y-dt*6,m.z))m.y-=dt*6;else m.y=round(m.y);
            if(m.timer<=0&&(m.kind==1||m.kind==8)&&d<1.5&&abs(m.y-y)<1.4){hurt(2);m.timer=1.6;}
            if(m.timer<=0&&m.kind==2&&d<14){shoot(m.x,m.y+1.32,m.z,8*a/d,8*(y-m.y-.35)/d+.022*d,8*c/d,false);m.timer=2.8;}
        }
        entities.removeIf(m->m.hp<=0);
        if(hp<=0){home();hp=16;spawnTime=9;entities.clear();populated=false;message("Back home. Inventory kept.");}
    }
    void save(Path path)throws IOException{
        Files.createDirectories(path.getParent());
        Path tmp=path.resolveSibling(path.getFileName()+".tmp");
        try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))){
            out.writeInt(0x45564c31);out.writeBoolean(creative);out.writeBoolean(fly);out.writeBoolean(peaceful);
            for(double v:new double[]{x,y,z,yaw,pitch,hour})out.writeDouble(v);
            out.writeInt(slot);out.writeInt(hp);
            for(int n:inv)out.writeInt(n);for(int b:bar)out.writeInt(b);out.write(blocks);
            out.writeInt(drops.size());
            for(Drop d:drops){
                out.writeByte(d.id);out.writeInt(d.amount);
                out.writeDouble(d.x);out.writeDouble(d.y);out.writeDouble(d.z);out.writeDouble(d.age);
            }
            out.writeInt(flow.size());
            for(int p:flow)out.writeInt(p);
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
            in.readFully(w.blocks);
            // Original worlds end after the terrain array.
            int first=in.read();
            if(first!=-1){
                int n=(first<<24)|(in.readUnsignedByte()<<16)|in.readUnsignedShort();
                if(n<0||n>S*H)throw new IOException("Invalid drop count");
                for(int i=0;i<n;i++){
                    Drop d=new Drop(in.readUnsignedByte(),in.readInt(),in.readDouble(),in.readDouble(),in.readDouble());
                    d.age=in.readDouble();d.vy=0;
                    if(d.id<1||d.id>=64||d.amount<=0)throw new IOException("Invalid drop");
                    w.drops.add(d);
                }
                int next=in.readInt();
                if(next<0||next>S*H)throw new IOException("Invalid flow count");
                for(int i=0;i<next;i++){
                    int p=in.readInt();if(p<0||p>=S*H)throw new IOException("Invalid flow");
                    w.flow.add(p);
                }
                if(in.read()!=-1)throw new IOException("Unexpected data");
            }
        }
        return w;
    }
}
