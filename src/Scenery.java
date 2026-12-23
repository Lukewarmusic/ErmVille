import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;

/** Additional terrain for sight lines only. Simulation, water and AI keep their smaller window. */
final class Scenery {
    static final int MAX=256;
    final ByteBuffer upload=BufferUtils.createByteBuffer(MAX*MAX*World.H);
    int pad,side,ceiling;
    byte[] cells,shapes;
    long ox,oz,generation;
    World source;
    static int padding(int distance){return Math.max(0,(distance-42+15)/16)*16;}
    void rebuild(World w,int distance){
        Frontier f=w.frontier;
        int margin=padding(distance);
        f.terrain.resize(Math.max(160,(12+margin/8)*(12+margin/8)));
        boolean moved=w!=source||generation!=f.generation||margin!=pad;
        if(cells==null||pad!=margin){
            pad=margin;side=128+2*pad;
            cells=new byte[side*side*World.H];shapes=new byte[cells.length];
        }
        if(moved){
            source=w;generation=f.generation;ox=f.ox;oz=f.oz;
            for(int z=-pad;z<128+pad;z+=16)for(int x=-pad;x<128+pad;x+=16){
                if(x>=0&&x<128&&z>=0&&z<128)continue;
                f.copyChunk(cells,side,x+pad,z+pad,new Terrain.Chunk(ox+x,oz+z));
            }
            int lo=-pad-16,hi=128+pad;
            for(int i=lo;i<=hi;i+=16){
                f.terrain.prepare(new Terrain.Chunk(ox+i,oz+lo));
                f.terrain.prepare(new Terrain.Chunk(ox+i,oz+hi));
                f.terrain.prepare(new Terrain.Chunk(ox+lo,oz+i));
                f.terrain.prepare(new Terrain.Chunk(ox+hi,oz+i));
            }
        }
        int plane=side*side;
        for(int y=0;y<World.H;y++)for(int z=0;z<128;z++)
            System.arraycopy(w.blocks,World.idx(0,y,z),cells,y*plane+(z+pad)*side+pad,128);
        int top=cells.length-1;
        while(top>0&&cells[top]==0)top--;
        ceiling=top/plane;
        int first=moved?1:Math.max(1,pad-1),last=side-first;
        if(moved)System.arraycopy(cells,0,shapes,0,cells.length);
        for(int y=0;y<World.H;y++)for(int z=first;z<last;z++){
            int start=y*plane+z*side;
            for(int x=first;x<last;x++){
                int i=start+x,b=cells[i];
                if((b==1||b==4)&&y>0&&y<World.H-1){
                    int d=Slopes.direction(cells,i,side);
                    if(d>=0)b=Slopes.FIRST+(b==4?4:0)+d;
                }
                shapes[i]=(byte)b;
            }
        }
        // With no halo the outer rows are also live simulation data.
        if(pad==0)for(int y=0;y<World.H;y++)for(int j=0;j<side;j++){
            int p=y*plane;
            shapes[p+j]=cells[p+j];shapes[p+plane-1-j]=cells[p+plane-1-j];
            shapes[p+j*side]=cells[p+j*side];shapes[p+j*side+side-1]=cells[p+j*side+side-1];
        }
        upload.clear();upload.put(shapes).flip();
    }
}
