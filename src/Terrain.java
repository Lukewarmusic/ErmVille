import java.util.*;
import java.util.concurrent.*;
import static java.lang.Math.*;

/** Immutable base terrain. All samples use absolute coordinates, including tree roots outside a chunk. */
final class Terrain {
    static final int SIZE=16, AREA=SIZE*SIZE;
    record Chunk(long x,long z) {
        boolean original(){return x>=0&&z>=0&&x<World.N&&z<World.N;}
    }
    final long seed;
    final Set<Chunk> protectedRegions,compactStores;
    int capacity=160;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("ErmVille terrain").factory());
    // Only the game thread touches this map. Workers receive immutable coordinates and seed.
    private final Map<Chunk,CompletableFuture<byte[]>> cache=new LinkedHashMap<>(192,.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Chunk,CompletableFuture<byte[]>> e){
            return size()>capacity;
        }
    };
    Terrain(long seed){this(seed,Set.of());}
    Terrain(long seed,Set<Chunk> keep){this(seed,keep,Set.of());}
    Terrain(long seed,Set<Chunk> keep,Set<Chunk> compact){
        this.seed=seed;protectedRegions=Set.copyOf(keep);compactStores=Set.copyOf(compact);
    }
    static int index(int x,int y,int z){return x+SIZE*z+AREA*y;}
    void resize(int limit){
        capacity=limit;
        var it=cache.keySet().iterator();
        while(cache.size()>capacity){it.next();it.remove();}
    }
    void prepare(Chunk c){
        if(!c.original()&&!cache.containsKey(c))
            cache.put(c,CompletableFuture.supplyAsync(()->generate(c),worker));
    }
    byte[] base(Chunk c){
        var future=cache.get(c);
        if(future!=null)return future.join();
        byte[] bytes=generate(c);
        cache.put(c,CompletableFuture.completedFuture(bytes));
        return bytes;
    }
    int cached(){return cache.size();}
    long mix(long x,long z,long salt){
        long n=seed+salt*0x9e3779b97f4a7c15L+x*0xd6e8feb86659fd93L+z*0xa0761d6478bd642fL;
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    double unit(long x,long z,long salt){return (mix(x,z,salt)>>>11)*0x1.0p-53;}
    static double ease(double a){return a*a*(3-2*a);}
    static double blend(double a,double b,double t){return a+(b-a)*t;}
    double noise(long x,long z,int step,long salt){
        long i=floorDiv(x,step),k=floorDiv(z,step);
        double u=ease(floorMod(x,step)/(double)step),v=ease(floorMod(z,step)/(double)step);
        return blend(blend(unit(i,k,salt),unit(i+1,k,salt),u),
                     blend(unit(i,k+1,salt),unit(i+1,k+1,salt),u),v);
    }
    int height(long x,long z){
        long edge=max(max(-x,x-127),max(-z,z-127));
        double ridge=max(0,noise(x,z,58,3)-.53);
        double h=16+noise(x,z,49,1)*13+noise(x,z,16,2)*7+noise(x,z,6,4)*2
                 +ridge*ridge*93;
        // Continue the sandy shelf surrounding the hand-built island.
        double coast=19.5+noise(x,z,6,22)*1.5;
        return (int)clamp(floor(blend(coast,h,ease(clamp(edge/17.,0,1)))),12,51);
    }
    byte[] generate(Chunk c){
        byte[] out=new byte[AREA*World.H];
        for(int dz=0;dz<SIZE;dz++)for(int dx=0;dx<SIZE;dx++){
            long x=c.x+dx,z=c.z+dz;
            int surface=height(x,z);
            double biome=noise(x,z,75,5),plant=unit(x,z,8);
            boolean sand=surface<=24||biome<.21&&surface<35;
            int top=sand?4:surface>=39?26:surface>=35?3:1;
            // Two winding cave bands. Their roofs can open on dry slopes.
            double low=5+noise(x,z,12,10)*8,high=14+noise(x,z,17,11)*13;
            double tunnel=abs(noise(x,z,14,12)-.5)*24;
            double hollow=abs(noise(x,z,18,13)-.5)*32;
            boolean mouth=surface>=26&&high+2.4>surface&&hollow<2.2;
            out[index(dx,0,dz)]=17;
            for(int y=1;y<=surface;y++){
                double a=y-low,b=y-high;
                if(y>1&&(y<surface-3||mouth)&&(a*a+tunnel*tunnel<5||b*b+hollow*hollow<7))continue;
                int id=y==surface?top:y>surface-3?(sand?4:2):3;
                if(id==3&&y<surface-3){
                    long cluster=mix(floorDiv(x,2),floorDiv(z,2),300+y/2);
                    if((cluster&15)==0&&unit(x,z,y+105)>.35)
                        id=y<13&&(cluster&96)==0?14:y<22&&(cluster&32)!=0?13:12;
                }
                out[index(dx,y,dz)]=(byte)id;
            }
            for(int y=surface+1;y<=23;y++)out[index(dx,y,dz)]=11;
            if(surface<=22&&plant<.016)out[index(dx,24,dz)]=25;
            if(surface==24&&plant<.09)out[index(dx,25,dz)]=22;
            if(top==1&&!mouth&&plant<.21){
                out[index(dx,surface+1,dz)]=(byte)(plant<.014?39:plant<.028?23:
                    plant<.07?19+(int)(unit(x,z,20)*3):plant<.1?40:18);
            }
        }
        // One possible tree per six-block cell. Evaluate a halo so canopies cross seams.
        for(long gx=floorDiv(c.x-2,6);gx<=floorDiv(c.x+17,6);gx++)
            for(long gz=floorDiv(c.z-2,6);gz<=floorDiv(c.z+17,6);gz++){
                long wx=gx*6+1+(mix(gx,gz,61)&3),wz=gz*6+1+(mix(gx,gz,62)&3);
                int ax=(int)(wx-c.x),az=(int)(wz-c.z);
                if(ax< -2||az< -2||ax>17||az>17)continue;
                double biome=noise(wx,wz,75,5);
                if(biome<.21||unit(wx,wz,42)>(biome>.55?.69:.17))continue;
                int ground=height(wx,wz);
                if(ground<25||ground>36||ground>=26&&14+noise(wx,wz,17,11)*13+2.4>ground&&
                        abs(noise(wx,wz,18,13)-.5)*32<2.2)continue;
                int wood=ground>=32||biome>.73?9:unit(wx,wz,49)<.26?7:5;
                int high=ground+4+(int)(unit(wx,wz,44)*3)+(wood==9?1:0);
                if(ax>=0&&ax<SIZE&&az>=0&&az<SIZE)
                    for(int y=ground+1;y<=high;y++)out[index(ax,y,az)]=(byte)wood;
                int leaf=wood==5&&unit(wx,wz,48)<.12?27:wood+1;
                for(int h=-2;h<=(wood==9?2:1);h++){
                    int r=wood==9?(h==2?0:h==0||h==-2?2:1):h<0?2:1;
                    for(int u=-r;u<=r;u++)for(int v=-r;v<=r;v++){
                        if(ax+u<0||ax+u>=SIZE||az+v<0||az+v>=SIZE||r>0&&abs(u)+abs(v)==2*r)continue;
                        int p=index(ax+u,high+h,az+v);
                        if(out[p]==0)out[p]=(byte)leaf;
                    }
                }
            }
        Sites.generate(this,c,out);
        return out;
    }
}
