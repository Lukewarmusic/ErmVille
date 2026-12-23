import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;

/** Additional terrain for sight lines only. Simulation, water and AI keep their smaller window. */
final class Scenery {
    static final int MAX=256;
    final ByteBuffer upload=BufferUtils.createByteBuffer(MAX*MAX*World.H);
    int pad,side,ceiling,revision;
    int x0,y0,z0,width,layers,depth;
    final int[] counts=new int[World.H];
    byte[] cells,shapes;
    long ox,oz,generation;
    World source;
    static int padding(int distance){return Math.max(0,(distance-42+15)/16)*16;}
    void rebuild(World w,int distance){
        Frontier f=w.frontier;
        int margin=padding(distance);

        boolean moved=w!=source||generation!=f.generation||margin!=pad;
        if(!moved&&revision==w.drawn&&w.maxX>=0){
            // Only re-evaluate the edited box plus the one-cell stencil used by Slopes.
            x0=Math.max(0,pad+w.minX-1);z0=Math.max(0,pad+w.minZ-1);y0=Math.max(0,w.minY-1);
            width=Math.min(side,pad+w.maxX+2)-x0;
            depth=Math.min(side,pad+w.maxZ+2)-z0;
            layers=Math.min(World.H,w.maxY+2)-y0;
            int plane=side*side;
            for(int y=w.minY;y<=w.maxY;y++)for(int z=w.minZ;z<=w.maxZ;z++){
                int start=y*plane+(z+pad)*side+pad;
                for(int x=w.minX;x<=w.maxX;x++){
                    int i=start+x;
                    byte next=w.blocks[World.idx(x,y,z)];
                    counts[y]+=(next==0?0:1)-(cells[i]==0?0:1);
                    cells[i]=next;
                }
            }
            ceiling=Math.max(ceiling,w.maxY);
            while(ceiling>0&&counts[ceiling]==0)ceiling--;
            upload.clear();
            for(int y=y0;y<y0+layers;y++)for(int z=z0;z<z0+depth;z++){
                int start=y*plane+z*side;
                for(int x=x0;x<x0+width;x++){
                    int i=start+x;
                    byte b=cells[i];
                    if((b==1||b==4)&&y>0&&y<World.H-1&&x>0&&x<side-1&&z>0&&z<side-1){
                        int d=Slopes.direction(cells,i,side);
                        if(d>=0)b=(byte)(Slopes.FIRST+(b==4?4:0)+d);
                    }
                    shapes[i]=b;
                }
                upload.put(shapes,start+x0,width);
            }
            upload.flip();revision=w.revision;w.drawn();return;
        }
        f.terrain.resize(Math.max(160,(12+margin/8)*(12+margin/8)));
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
        x0=y0=z0=0;width=depth=side;layers=World.H;
        ceiling=0;
        for(int y=0;y<World.H;y++){
            int count=0;
            for(int i=y*plane;i<(y+1)*plane;i++)if(cells[i]!=0)count++;
            counts[y]=count;
            if(count>0)ceiling=y;
        }
        System.arraycopy(cells,0,shapes,0,cells.length);
        for(int y=1;y<=Math.min(ceiling,World.H-2);y++)for(int z=1;z<side-1;z++){
            int start=y*plane+z*side;
            for(int x=1;x<side-1;x++){
                int i=start+x,b=cells[i];
                if(b!=1&&b!=4)continue;
                int d=Slopes.direction(cells,i,side);
                if(d>=0)shapes[i]=(byte)(Slopes.FIRST+(b==4?4:0)+d);
            }
        }
        upload.clear();upload.put(shapes).flip();revision=w.revision;w.drawn();
    }
}
