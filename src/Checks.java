import java.nio.file.*;
import java.util.*;

final class Checks {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static void craft(World w,int i){check(w.craft(World.RECIPES[i]),"recipe "+i);}
    static World.Hit block(World w,int a,int b,int c){return new World.Hit(a,b,c,w.get(a,b,c),a,b+1,c,2);}
    static void collect(World w,int id){
        check(!w.drops.isEmpty(),"missing drop");
        for(int i=0;i<65;i++)w.updateDrops(.01);
        check(w.inv[id]==0,"distant pickup");
        double x=w.x,y=w.y,z=w.z;
        World.Drop d=w.drops.getFirst();
        w.x=d.x;w.y=d.y;w.z=d.z;
        for(int i=0;i<25;i++)w.updateDrops(.01);
        w.x=x;w.y=y;w.z=z;
        check(w.inv[id]>0,"proximity pickup");
    }
    static void resident()throws Exception{
        World w=new World(false);
        Travylew t=w.travylew;Sound audio=new Sound();
        t.tick(w,audio,.01);
        check(t.present&&!t.near,"initial resident");
        w.x=t.x(w);w.z=t.z(w)+2;
        w.set((int)w.x,27,76,3);
        t.tick(w,audio,.01);
        check(!t.near,"no greeting through wall");
        w.set((int)w.x,27,76,0);
        t.tick(w,audio,.01);
        for(int i=0;i<3;i++){
            check(t.caption().contains(Travylew.LINES[i]),"spoken line "+i);
            t.talk(audio);check(t.line==(i+1)%3,"no audio overlap");
            float[] clip=Sound.clip("travylew"+i);
            check(clip.length>Sound.RATE&&clip.length<=Sound.RATE*Travylew.LENGTH[i],"voice duration");
            for(int k=0;k<450;k++)t.tick(w,audio,.01);
            check(t.caption().startsWith("[T]"),"replay prompt");
            t.talk(audio);
        }
        for(int i=0;i<6;i++)check(Sound.clip("walk"+i).length>5000,"step "+i);
        if(Sound.class.getResource("/audio/menu.wav")!=null)try(var menu=new Sound.Music()){
            byte[] block=new byte[4096];int peak=0;
            for(int i=0;i<720;i++){
                menu.render(block,true);
                for(int j=0;j<block.length;j+=2)peak=Math.max(peak,Math.abs(Sound.pcm(block,j)));
            }
            check(peak>50&&peak<=3277,"music level");
            for(int i=0;i<24;i++)menu.render(block,false);
            check(menu.in==null&&menu.gain==0,"menu fade out");
            System.out.println("Menu WAV verified at 10% gain. Peak sample "+peak+" / 32768");
        }
        System.out.println("TRAVYLEW, interaction and sample checks passed");
    }
    static void physics()throws Exception{
        World w=new World(false);
        w.x=64.5;w.y=50;w.z=64.5;
        w.set(64,49,64,3);
        double peak=50;
        for(int i=0;i<65;i++){
            w.move(.01,0,0,i==1,false,false);
            peak=Math.max(peak,w.y);
        }
        check(peak>51&&peak<51.5&&w.grounded&&w.y==50,"jump and landing");
        w.set(64,50,64,11);w.set(64,51,64,11);
        for(int i=0;i<4;i++)w.flowStep();
        check(w.get(65,50,64)==11,"flow");
        w.y=50.2;w.move(.01,0,0,true,false,false);check(w.vy>0&&w.submerged,"swim");
        w.move(.04,0,0,false,true,false);check(w.vy<0,"dive");
        w.set(64,51,64,0);w.set(64,50,64,0);
        for(int i=0;i<150;i++)w.flowStep();
        check(w.get(65,50,64)==0,"drain");
        w.home();w.encounter(1);check(w.echo==null,"rare roll");
        w.encounter(0);check(w.echo!=null,"rare spawn");
        w.echo=new World.Entity(9,64.5,50,58.5);
        w.y=50;w.x=w.z=64.5;w.yaw=w.pitch=0;
        w.set(64,51,60,3);w.haunt(.4);check(w.echo!=null,"hidden");
        w.set(64,51,60,0);w.haunt(.3);check(w.echo==null,"seen");
        w.populate();
        for(int kind:new int[]{5,6,7})check(w.entities.stream().anyMatch(m->m.kind==kind),"wildlife "+kind);
        w.home();w.hour=23;
        for(int i=0;i<3;i++){w.spawnTime=0;w.wildlife(.01);}
        check(w.entities.stream().anyMatch(m->m.kind==8),"spider");
    }
    public static void main(String[] args)throws Exception{
        resident(); physics(); CombatChecks.run(); TerrainChecks.run(); TravelChecks.run();VaultChecks.run();
        World w=new World(false);
        check(!w.collision(w.x,w.y,w.z),"spawn");
        check(!w.fly&&w.hp==16,"survival");
        for(int i=0;i<3;i++){
            w.set(63,26+i,76,5);
            check(w.mine(block(w,63,26+i,76)),"log");
            check(w.inv[5]==0,"log was gifted");collect(w,5);craft(w,0);
        }
        craft(w,1);craft(w,2);
        check(!w.can(World.RECIPES[4]),"workbench required");
        w.equip(16);check(w.place(block(w,64,25,76)),"place workbench");
        craft(w,4);
        w.set(65,25,76,3);w.equip(0);
        check(!w.mine(block(w,65,25,76)),"no hand mining");
        w.equip(28);check(w.mine(block(w,65,25,76))&&w.inv[3]==0,"pickaxe");collect(w,3);
        check(!w.requirement(13).isEmpty(),"ore tier");
        w.add(3,10);craft(w,7);check(w.requirement(13).isEmpty(),"stone pickaxe");
        craft(w,11);check(w.place(block(w,63,25,77)),"place kiln");
        w.add(13,3);w.add(12,3);w.add(46,2);
        for(int i=0;i<3;i++)craft(w,12);
        craft(w,13);check(w.requirement(14).isEmpty(),"iron pickaxe");
        var c=new World(true);
        check(c.fly&&World.CATALOG.length==39,"creative");
        for(int id:World.CATALOG){c.equip(id);check(c.item()==id&&World.placeable(id),"palette "+id);}
        double y=c.y;c.move(.01,0,0,true,false,false);check(c.y>y,"flight");
        c.equip(63);check(c.place(block(c,64,25,76))&&c.inv[63]==1,"free placement");
        check(w.get(64,26,76)==16,"world separation");
        w.drop(14,2,44,50,41);
        Path tmp=Files.createTempDirectory("ermville");
        Path profile=tmp.resolve("player.dat");
        var avatar=new Profile();
        avatar.fov=120;avatar.style=3;avatar.palette[1]=4;avatar.created=avatar.third=true;
        avatar.save(profile);
        var restored=Profile.load(profile);
        check(restored.third&&restored.created&&restored.style==3&&restored.fov==120
            &&Arrays.equals(avatar.palette,restored.palette),"profile round trip");
        Files.delete(profile);
        for(var game:List.of(w,c)){
            var path=tmp.resolve(game.creative?"creative.evm":"survival.evm");
            game.save(path);var copy=World.load(path,game.creative);
            check(copy.drops.size()==game.drops.size()&&copy.flow.equals(game.flow)&&Arrays.equals(copy.blocks,game.blocks)&&Arrays.equals(copy.inv,game.inv)
               &&Arrays.equals(copy.bar,game.bar)&&copy.fly==game.fly&&copy.y==game.y,"round trip");
            if(!game.creative)check(copy.drops.getFirst().id==14&&copy.drops.getFirst().amount==2,"saved loot");
            Files.delete(path);
        }
        Files.delete(tmp);
        System.out.println("Movement, water, wildlife, encounter, drops, crafting, Creative and saves passed");
    }
}
