import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.io.*;

final class TerrainChecks {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static void flight(World w,int right,int forward,int frames){
        double startX=w.frontier.ox+w.x,startZ=w.frontier.oz+w.z;
        for(int i=0;i<frames;i++){
            w.move(.01,right,forward,false,false,true);
            check(w.x>=48&&w.x<80&&w.z>=48&&w.z<80,"render window bounds");
        }
        double step=frames*.13/Math.hypot(right,forward);
        check(Math.abs(w.frontier.ox+w.x-startX-step*right)<1e-5,"X continuity");
        check(Math.abs(w.frontier.oz+w.z-startZ+step*forward)<1e-5,"Z continuity");
    }
    static void run()throws Exception{
        long seed=170722;
        World w=new World(true,seed);
        w.y=63;w.yaw=0;
        byte[] home=w.blocks.clone();
        w.set(62,60,77,63);
        w.frontier.prefetch();
        flight(w,-1,0,1800);
        check(w.worldX()<0,"negative coordinates");
        int x=(int)w.x,z=(int)w.z;
        long gx=w.worldX(),gz=w.worldZ();
        w.set(x,60,z,37);w.set(x,1,z,0);
        byte[] view=w.blocks.clone();
        long ox=w.frontier.ox,oz=w.frontier.oz;
        flight(w,0,1,2600);flight(w,1,0,3400);flight(w,0,-1,4500);
        check(w.worldX()>128&&w.worldZ()>128,"positive coordinates");
        flight(w,-1,1,5000);
        check(w.frontier.terrain.cached()<=160,"bounded cache");
        check(w.frontier.edits.size()==1,"unmodified terrain stays out of saves");
        var dir=Files.createTempDirectory("frontier-test");
        var file=dir.resolve("creative.evm");
        w.save(file);var copy=World.load(file,true);
        check(copy.frontier.terrain.seed==seed&&copy.worldX()==w.worldX()&&copy.worldZ()==w.worldZ(),"saved seed and coordinates");
        check(Arrays.equals(copy.blocks,w.blocks),"distant window regenerates identically");
        copy.frontier.shift(copy,ox,oz);
        copy.x=gx-ox+.5;copy.z=gz-oz+.5;
        check(Arrays.equals(copy.blocks,view),"return after cache eviction and reload");
        check(copy.get((int)copy.x,60,(int)copy.z)==37&&copy.get((int)copy.x,1,(int)copy.z)==0,"placed lamp and removed rock");
        copy.home();home[World.idx(62,60,77)]=63;
        check(Arrays.equals(copy.blocks,home),"island and player edits survive");
        Files.delete(file);
        // Save and reload a dropped item and pending water across an origin shift.
        var s=new World(false,seed);
        s.drop(12,4,81.25,26,78.4);
        s.entities.add(new World.Entity(World.GHOST,86,27,79));
        s.set(81,44,80,11);s.set(3,35,6,11);
        s.frontier.shift(s,16,0);
        check(s.drops.getFirst().x==65.25&&s.entities.getFirst().x==70,"entity and loot continuity");
        check(!s.frontier.pending.isEmpty(),"pause offscreen water");
        s.save(file);s=World.load(file,false);
        check(!s.frontier.pending.isEmpty()&&s.drops.getFirst().amount==4,"offscreen queue and loot reload");
        s.frontier.shift(s,0,0);s.flowStep();
        check(s.get(3,34,6)==11&&s.get(81,43,80)==11,"resume water");
        Files.delete(file);
        // A save from before the first desktop expansion ends immediately after the island.
        s=new World(false,seed);
        try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))){
            out.writeInt(0x45564c31);out.writeBoolean(false);out.writeBoolean(false);out.writeBoolean(false);
            for(double v:new double[]{126.5,26,1.5,0,0,8})out.writeDouble(v);
            out.writeInt(0);out.writeInt(16);for(int i=0;i<71;i++)out.writeInt(0);out.write(home);
        }
        s=World.load(file,false);s.move(.01,0,0,false,false,false);
        check(s.worldX()==126&&s.worldZ()==1&&s.legacy,"legacy world edge");
        s.home();check(Arrays.equals(s.blocks,home),"legacy island intact");
        Files.delete(file);Files.delete(dir);
        // Independent generation order, distant chunks, caves, ores and plants.
        Terrain a=new Terrain(seed),b=new Terrain(seed+1);var chunk=new Terrain.Chunk(-1056,1408);
        check(!Arrays.equals(a.generate(chunk),b.generate(chunk)),"different seeds");
        int[] histogram=new int[128];int voids=0;
        for(int i=0;i<64;i++){
            byte[] data=a.generate(new Terrain.Chunk(160+i*16,-512));
            for(int j=0;j<data.length;j++){
                histogram[data[j]]++;
                if(j>=512&&j<2560&&data[j]==0)voids++;
            }
            for(int j=0;j<256;j++)check(data[j]==17,"bedrock");
        }
        check(voids>0&&histogram[12]*histogram[13]!=0&&histogram[14]>0&&histogram[5]+histogram[7]+histogram[9]>0,"ores, trees and caves");
        System.out.println("Streaming, cache eviction, reload, island migration and water passed");
    }
    public static void main(String[] args)throws Exception{run();}
}
