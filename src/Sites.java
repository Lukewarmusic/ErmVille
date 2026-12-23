import java.util.*;
import static java.lang.Math.*;

/** Each 64x64 region owns two separate lots. Rebuild only the slice in this chunk. */
final class Sites {
    static final int BOX=80,EMPTY=81,LOCK=82,RELIC=83,SEAL=84,STEEL=85,EMBER=86,
        GATE=87,WALL=88,STEP=89,BLUE=90,RED=91,WHITE=92,NAVY=93,SHELF=94,CARTON=95,SIGN=96;
    static final int VAULT=0,WALMART=1,FOOD=2,TARGET=3,LODGE=4;
    static final String[] names={"Cinder Vault","Walmart","Food Lion","Target","Ranger lodge","Amcor Specialty Cartons"};
    record Lot(long x,long z,int y,int type){
        int stairs(){return 16+y-7;}
        long door(){return z+(type==VAULT?stairs()+2:type==LODGE?4:type==5?2:6);}
    }
    static Lot lot(Terrain t,long x,long z,boolean vault){
        long a=x*64,c=z*64;
        if(a>=0&&a<128&&c>=0&&c<128||t.protectedRegions.contains(new Terrain.Chunk(a,c)))return null;
        if(vault){
            long px=a+12+(t.mix(x,z,301)&7),pz=c+9+(t.mix(x,z,302)&3);
            int y=t.height(px,pz+36);
            if(y<23||y>35||t.unit(x,z,303)>.62)return null;
            return new Lot(px,pz,max(24,y),VAULT);
        }
        long px=a+41+(t.mix(x,z,401)&7),pz=c+13+(t.mix(x,z,402)&31);
        int y=t.height(px,pz);
        if(y<23||y>35||t.unit(x,z,403)>.59)return null;
        return new Lot(px,pz,max(24,y),1+(int)(t.mix(x,z,404)&3));
    }
    static Lot closest(World w,int kind){
        long x=w.worldX(),z=w.worldZ();
        if(kind==5)return w.frontier.island[World.idx(56,28,78)]==SIGN+17?new Lot(56,76,25,5):null;
        Lot best=null;double dist=Double.MAX_VALUE;
        for(int i=-8;i<=8;i++)for(int j=-8;j<=8;j++){
            Lot b=lot(w.frontier.terrain,floorDiv(x,64L)+i,floorDiv(z,64L)+j,kind==0);
            if(b==null||b.type!=kind)continue;
            double d=hypot(b.x-x,b.door()-z);
            if(d<dist){best=b;dist=d;}
        }
        return best;
    }
    final byte[] blocks;
    final int side,ox,oz;
    Sites(byte[] data,int side,int x,int z){blocks=data;this.side=side;ox=x;oz=z;}
    void box(int x,int y,int z,int endX,int endY,int endZ,int id){
        int lo=max(0,ox+x),hi=min(side,ox+endX+1);
        if(lo>=hi)return;
        for(int k=max(0,oz+z);k<=min(side-1,oz+endZ);k++)
            for(int j=y;j<=endY;j++){
                int offset=side*(k+side*j);
                Arrays.fill(blocks,offset+lo,offset+hi,(byte)id);
            }
    }
    void put(int x,int y,int z,int id){box(x,y,z,x,y,z,id);}
    void sign(int y,int z,int family){
        for(int i=0;i<5;i++)put(i-2,y,z,SIGN+5*family+i);
    }
    static void hut(byte[] blocks){
        Sites b=new Sites(blocks,128,56,76);
        b.box(-3,26,-2,3,34,8,0);
        b.box(-1,25,3,1,25,7,38);
        b.box(2,25,4,3,25,5,38);
        b.put(-2,26,3,19);b.put(2,26,3,21);
        b.box(-3,22,-2,3,25,2,57);
        b.box(-3,26,-2,3,28,2,WHITE);
        b.box(-2,26,-1,2,28,1,0);
        b.box(-3,29,-2,3,29,2,NAVY);
        for(int i:new int[]{-1,1}){
            b.box(i*2,27,2,i*2,27,2,58);
            b.box(i*3,26,2,i*3,28,2,BLUE);
            b.box(i*3,27,-1,i*3,27,1,58);
        }
        b.box(0,26,2,0,27,2,0);b.sign(28,2,3);
        b.put(0,29,0,37);b.put(-2,26,-1,CARTON);b.put(-2,27,-1,CARTON);
        b.put(-1,26,-1,CARTON);b.put(2,26,-1,61);b.put(2,27,-1,CARTON);
    }
    static void generate(Terrain t,Terrain.Chunk chunk,byte[] data){
        long a=floorDiv(chunk.x(),64L),c=floorDiv(chunk.z(),64L);
        for(int k=0;k<2;k++){
            Lot lot=lot(t,a,c,k==0);
            if(lot==null)continue;
            int x=(int)(lot.x-chunk.x()),z=(int)(lot.z-chunk.z());
            if(x< -12||x>27||z>24||z<(k==0?-48:-15))continue;
            Sites b=new Sites(data,16,x,z);
            if(k==0)b.vault(lot);else b.shop(lot);
        }
    }
    void shop(Lot lot){
        int y=lot.y,t=lot.type;
        boolean cabin=t==LODGE;
        int w=cabin?5:9,d=cabin?4:6,trim=switch(t){case WALMART->BLUE;case FOOD->NAVY;case TARGET->RED;default->5;};
        box(-w-1,y+1,-d-1,w+1,61,d+9,0);
        box(-3,y-1,d+4,3,y,d+9,0);
        box(-w,y-6,-d,w,y-1,d+3,3);
        box(-w,y,-d,w,y,d+3,cabin?15:59);
        box(-w,y+1,-d,w,y+5,d,cabin?61:WHITE);
        box(1-w,y+1,1-d,w-1,y+5,d-1,0);
        box(-w,y+1,d,w,y+1,d,trim);
        box(-w,y+2,d,w,y+3,d,58);
        box(-w,y+4,d,w,y+5,d,trim);
        box(-w-1,y+6,-d-1,w+1,y+6,d+1,62);
        box(-1,y+1,d,1,y+3,d,0);
        box(-3,y+4,d+1,3,y+4,d+2,trim);
        box(-3,y+5,d+1,3,y+5,d+1,trim);
        if(t==TARGET){
            box(-10,y+6,-7,10,y+6,7,WHITE);
            box(-4,y+6,6,4,y+7,7,RED);
            box(-9,y+4,d,9,y+4,d,WHITE);
            box(-2,y+1,d+3,2,y+1,d+3,0);
            for(int x:new int[]{-6,-4,4,6})put(x,y+1,d+3,RED);
        }else if(t==FOOD){
            for(int x=-9;x<=9;x++)box(x,y+4,d+1,x,y+4,d+2,x%2==0?WHITE:BLUE);
            box(-9,y+6,6,9,y+6,7,NAVY);
        }else if(t==WALMART){
            box(-5,y+6,d,5,y+6,d+1,BLUE);
            box(-4,y+7,d,4,y+7,d+1,BLUE);
            box(-3,y+4,d+2,3,y+4,d+2,WHITE);
        }
        if(!cabin)sign(y+5,d+1,t-1);
        else{
            for(int i=1;i<=3;i++)box(-6+i*2,y+6+i,-5,6-i*2,y+6+i,5,5);
            put(0,y+5,d+1,37);
        }
        for(int s:new int[]{-1,1}){
            box(s*w,y+1,d,s*w,y+5,d,trim);
            box(s*3,y+1,d+2,s*3,y+3,d+2,trim);
            box(s*w,y+2,-2,s*w,y+3,2,58);
            put(s*2,y+6,0,37);put(s*2,y+4,d+2,37);
            put(s*(w-1),y+1,2,BOX);
            if(!cabin){
                box(s*5,y+1,d,s*5,y+3,d,trim);
                box(s*3,y+1,-3,s*3,y+2,1,SHELF);
                box(s*6,y+1,-3,s*6,y+2,1,SHELF);
                box(s*2,y+1,3,s*2,y+1,4,trim);
                put(s*2,y+2,3,CARTON);
                put(s*5,y+6,-3,37);
            }
        }
        box(-w+1,y+1,1-d,w-1,y+2,1-d,cabin?5:SHELF);
        put(0,y+1,2-d,BOX);put(1,y+1,2-d,CARTON);
        if(cabin)put(-2,y+1,0,16);
        // A short flight of steps at the street edge.
        for(int i=0;i<3;i++)box(-2,y-5,d+4+i,2,y-1-i,d+4+i,STEP);
    }
    void vault(Lot lot){
        // Slate-lined sanctum, hall and a descending, three-wide stair.
        box(-8,7,-8,8,14,8,WALL);
        box(-7,8,-7,7,13,7,0);
        box(-5,7,8,5,12,16,WALL);
        box(-4,8,9,4,11,15,0);
        box(-1,8,8,1,10,8,GATE);
        box(-1,8,16,1,11,16,0);
        for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
            int r=x*x+z*z;
            if(r>=17&&r<27||x==0||z==0)put(x,7,z,63);
        }
        put(0,7,0,SEAL);put(0,8,-7,LOCK);
        for(int s:new int[]{-1,1}){
            for(int z:new int[]{-5,5}){
                box(5*s,8,z,5*s,13,z,WALL);
                put(5*s,10,z,37);put(5*s,12,z,57);
                put(4*s,8,z,24);
            }
            put(2*s,8,-7,STEEL);put(3*s,8,-7,EMBER);put(2*s,9,-7,STEEL);
            put(7*s,8,1,24);put(s*4,9,11,37);put(s*2,8,9,24);
            put(s*4,8,14,BOX);
        }
        put(0,14,0,37);put(0,12,13,37);
        int end=lot.stairs(),h=lot.y;
        for(int z=17;z<=end;z++){
            int y=z-9;
            box(-2,y-1,z,2,y+5,z,WALL);
            box(-1,y+1,z,1,y+4,z,0);
            box(-1,y,z,1,y,z,STEP);
            if(z%5==0)put(0,y+5,z,37);
        }
        box(-4,h+1,end-2,4,61,end+6,0);
        box(-1,h-1,end-2,1,h+5,end,0);
        for(int z=end-2;z<=end;z++)box(-1,z-9,z,1,z-9,z,STEP);
        box(-4,h-5,end+1,4,h,end+6,62);
        for(int s:new int[]{-1,1}){
            box(2*s,h+1,end-2,2*s,h+4,end,WALL);
            box(s*3,h+1,end+1,s*3,h+3,end+1,57);
            put(s*3,h+4,end+1,24);
            put(s*2,h+3,end,37);
        }
        box(-3,h+5,end-2,3,h+5,end,WALL);
        box(-1,h+5,end,1,h+5,end,RED);put(0,h+5,end,SEAL);
    }
}
