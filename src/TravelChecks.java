import java.nio.file.*;
import java.util.Arrays;
import static java.lang.Math.*;

/** Synthetic high-altitude runway, wall and lake. No player saves are opened. */
final class TravelChecks {
    static void check(boolean ok,String why){Checks.check(ok,why);}
    static void drive(World w,int frames,int direction){
        for(int i=0;i<frames;i++)w.move(.01,0,direction,false,false,false);
    }
    static World track()throws Exception{
        World w=new World(false,9342);
        for(int z=60;z<69;z++)for(int x=48;x<81;x++){
            w.set(x,55,z,x<64?1:2);
            if(x>=64)w.set(x,56,z,1);
            if(x==77)w.set(x,57,z,3);
        }
        w.x=61.5;w.z=64.5;w.y=56;w.yaw=-PI/2;w.grounded=true;
        return w;
    }
    static void run()throws Exception{
        World w=track();
        check(Slopes.at(w,64,56,64)==0,"grass slope");
        check(!Slopes.inside(w,64.25,56.5,64)&&Slopes.inside(w,64.75,56.5,64),"wedge hit");
        check(Slopes.at(w,77,57,64)<0,"square wall");
        drive(w,60,1);
        check(w.y>56&&w.y<57&&w.grounded,"walking up");
        drive(w,60,1);check(w.y==57,"crest");
        drive(w,120,-1);check(w.y==56&&w.grounded,"walking down");
        w.add(15,8);w.add(46,6);w.add(5,3);
        check(!w.can(World.RECIPES[28]),"needs workbench");w.set(61,56,67,16);
        Checks.craft(w,28);Checks.craft(w,29);
        check(w.inv[15]+w.inv[46]+w.inv[5]==0,"vehicle materials");
        w.ride.toggle(w);check(w.ride.id==0,"raft needs water");
        w.equip(World.CART);w.ride.toggle(w);drive(w,140,1);
        check(w.ride.id==World.CART&&w.ride.speed>9&&w.y==57,"cart climbs");
        for(int i=0;i<40;i++)w.move(.01,0,1,true,false,false);
        check(w.ride.speed==0,"brake");
        drive(w,140,1);check(w.x<77&&w.x>75&&w.ride.speed<.1,"cart stops at wall");
        w.ride.toggle(w);check(w.ride.id==0&&w.inv[World.CART]==1,"pack cart");
        w.x=60.5;w.y=59.5;
        for(int a=57;a<=73;a++)for(int c=61;c<=68;c++)w.set(a,59,c,11);
        w.equip(World.RAFT);w.ride.toggle(w);drive(w,110,1);
        check(w.ride.id==World.RAFT&&w.y==60&&w.x>63,"paddling");
        drive(w,200,1);check(w.x<74&&w.x>=72&&w.ride.speed<.1,"shoreline");
        Path dir=Files.createTempDirectory("erm-travel"),save=dir.resolve("w"),profile=dir.resolve("p");
        try{
            World old=new World(false,42);
            old.set(54,28,76,57);old.save(save);
            // Simulate a Hills and Wheels save without the new inventory extension.
            byte[] raw;
            try(var stream=new java.util.zip.GZIPInputStream(Files.newInputStream(save))){raw=stream.readAllBytes();}
            try(var stream=new java.util.zip.GZIPOutputStream(Files.newOutputStream(save))){stream.write(raw,0,raw.length-33);}
            World migrated=World.load(save,false);
            check(migrated.get(54,28,76)==57,"keep modified hut footprint");
            migrated.add(World.CART,1);migrated.save(save);
            Path backup=dir.resolve("w.pre-vaults");
            check(World.load(backup,false).inv[World.CART]==0,"earlier vehicle-free save");
            Files.delete(backup);
            w.save(save);World loaded=World.load(save,false);
            check(loaded.ride.id==0&&loaded.item()==World.RAFT&&Arrays.equals(w.inv,loaded.inv),"packed on reload");
            Profile p=new Profile();p.distance=96;p.save(profile);
            check(Profile.load(profile).copy().distance==96,"saved horizon");
            p.objectives=false;p.save(profile);
            check(!Profile.load(profile).copy().objectives,"objectives stay hidden");
            Files.write(profile,Arrays.copyOf(Files.readAllBytes(profile),10));
            check(Profile.load(profile).objectives&&Profile.load(profile).distance==96,"old profile guide default");
            Files.write(profile,Arrays.copyOf(Files.readAllBytes(profile),9));
            check(Profile.load(profile).distance==80,"old profile default");
        }finally{Files.deleteIfExists(save);Files.deleteIfExists(profile);Files.deleteIfExists(dir);}
        w.home();check(w.ride.id==0,"home packs vehicle");
        Scenery scene=new Scenery();
        scene.rebuild(w,96);
        check(scene.side==256&&scene.shapes[128+256*(128+56*256)]==Slopes.FIRST,"slope encoding");
        w.set(64,57,64,15);scene.rebuild(w,96);
        check(scene.shapes[128+256*(128+56*256)]==1,"building flattens grass");
        w.frontier.shift(w,112,0);w.set(42,61,60,57);w.frontier.shift(w,0,0);
        scene.rebuild(w,96);
        check(scene.shapes[(154+64)+256*(60+64+61*256)]==57,"distant building");
        scene.rebuild(w,32);check(scene.side==128&&w.frontier.terrain.cached()<=160,"shrink view");
        System.out.println("Slopes, vehicles, distance, distant edits and old profiles passed");
    }
}
