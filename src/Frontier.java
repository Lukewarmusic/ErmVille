import java.io.*;
import java.util.*;
import static java.lang.Math.*;

/** A moving 8 by 8 chunk window. The original island and sparse edits survive eviction. */
final class Frontier {
    static final int D=Terrain.SIZE,N=World.N,H=World.H;
    final byte[] island;
    Terrain terrain;
    long ox,oz,generation;
    final Map<Terrain.Chunk,Map<Integer,Byte>> edits=new HashMap<>();
    record Water(long x,int y,long z){}
    final Set<Water> pending=new LinkedHashSet<>();
    Frontier(byte[] island,long seed){this.island=island;terrain=new Terrain(seed);}
    void record(int x,int y,int z,int block){
        long a=ox+x,c=oz+z;
        if(a>=0&&a<N&&c>=0&&c<N){island[World.idx((int)a,y,(int)c)]=(byte)block;return;}
        var key=new Terrain.Chunk(a&-16L,c&-16L);
        int local=Terrain.index(x&15,y,z&15);
        var chunk=edits.computeIfAbsent(key,k->new HashMap<>());
        if(terrain.base(key)[local]==block){
            chunk.remove(local);
            if(chunk.isEmpty())edits.remove(key);
        }else chunk.put(local,(byte)block);
    }
    void prefetch(){
        for(int i=-D;i<=N;i+=D){
            terrain.prepare(new Terrain.Chunk(ox+i,oz-D));
            terrain.prepare(new Terrain.Chunk(ox+i,oz+N));
            terrain.prepare(new Terrain.Chunk(ox-D,oz+i));
            terrain.prepare(new Terrain.Chunk(ox+N,oz+i));
        }
    }
    void copyChunk(byte[] dst,int width,int x,int z,Terrain.Chunk key){
        boolean home=key.original();
        byte[] from=home?island:terrain.base(key);
        for(int y=0;y<H;y++)for(int v=0;v<D;v++){
            int source=home?World.idx((int)key.x(),y,(int)key.z()+v):Terrain.index(0,y,v);
            System.arraycopy(from,source,dst,x+(z+v+y*width)*width,D);
        }
        var patch=edits.get(key);
        if(patch!=null)for(var entry:patch.entrySet()){
            int i=entry.getKey();
            dst[x+(i&15)+(z+(i/16&15)+(i/256)*width)*width]=entry.getValue();
        }
    }
    void fill(World w){
        for(int z=0;z<N;z+=D)for(int x=0;x<N;x+=D)
            copyChunk(w.blocks,N,x,z,new Terrain.Chunk(ox+x,oz+z));
        generation++;w.revision++;prefetch();
    }
    void follow(World w){
        if(w.x>=48&&w.x<80&&w.z>=48&&w.z<80)return;
        shift(w,ox+16L*(long)floor((w.x-56)/16),oz+16L*(long)floor((w.z-56)/16));
    }
    void shift(World w,long nx,long nz){
        if(nx==ox&&nz==oz)return;
        for(int i:w.flow)pending.add(new Water(ox+i%N,i/World.S,oz+i/N%N));
        w.flow.clear();
        long dx=nx-ox,dz=nz-oz;
        ox=nx;oz=nz;
        w.x-=dx;w.z-=dz;
        for(var d:w.drops){d.x-=dx;d.z-=dz;}
        for(var e:w.entities){e.x-=dx;e.z-=dz;}
        w.entities.removeIf(e->e.x<1||e.z<1||e.x>=N-1||e.z>=N-1);
        if(w.echo!=null){w.echo.x-=dx;w.echo.z-=dz;}
        fill(w);
        for(var it=pending.iterator();it.hasNext();){
            Water p=it.next();long a=p.x-ox,c=p.z-oz;
            if(a>0&&a<N-1&&c>0&&c<N-1){w.queue((int)a,p.y,(int)c);it.remove();}
        }
        if(w.populated&&!w.training){
            int count=0;
            for(var e:w.entities)if(!e.enemy()&&e.kind!=4&&e.kind!=World.SHOT)count++;
            if(count<8){
                for(int j=-1;j<=1;j+=2){
                    int a=(int)w.x+(dx==0?j*12:Long.signum(dx)*32);
                    int c=(int)w.z+(dz==0?j*12:Long.signum(dz)*32);
                    int kind=5+(int)(terrain.mix(ox+a,oz+c,57)&3);
                    w.herd(kind,a,c);
                }
            }
        }
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(0x45585431);out.writeLong(terrain.seed);
        out.writeLong(ox);out.writeLong(oz);
        out.writeInt(edits.size());
        for(var chunk:edits.entrySet()){
            out.writeLong(chunk.getKey().x());out.writeLong(chunk.getKey().z());
            out.writeInt(chunk.getValue().size());
            for(var block:chunk.getValue().entrySet()){
                out.writeShort(block.getKey());out.writeByte(block.getValue());
            }
        }
        out.writeInt(pending.size());
        for(Water p:pending){out.writeLong(p.x);out.writeByte(p.y);out.writeLong(p.z);}
    }
    void read(DataInputStream in)throws IOException{
        if(in.readInt()!=0x45585431)throw new IOException("Unknown terrain format");
        terrain=new Terrain(in.readLong());ox=in.readLong();oz=in.readLong();
        if((ox&15)!=0||(oz&15)!=0)throw new IOException("Invalid origin");
        int n=in.readInt();
        if(n<0)throw new IOException("Invalid chunk count");
        for(int i=0;i<n;i++){
            var key=new Terrain.Chunk(in.readLong(),in.readLong());
            int size=in.readInt();
            if(key.original()||(key.x()&15)!=0||(key.z()&15)!=0||size<1||size>D*D*H)throw new IOException("Invalid chunk");
            var patch=new HashMap<Integer,Byte>();
            for(int j=0;j<size;j++){
                int index=in.readUnsignedShort();byte id=in.readByte();
                if(index<256||index>=D*D*H||id<0||id>70&&id!=Sites.EMPTY&&id!=Sites.RELIC)throw new IOException("Invalid edit");
                patch.put(index,id);
            }
            edits.put(key,patch);
        }
        int count=in.readInt();
        if(count<0)throw new IOException("Invalid water queue");
        for(int i=0;i<count;i++){
            var cell=new Water(in.readLong(),in.readUnsignedByte(),in.readLong());
            if(cell.y<=0||cell.y>=H)throw new IOException("Invalid water level");
            pending.add(cell);
        }
    }
}
