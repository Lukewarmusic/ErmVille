import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Isolated test fixtures. No player profile, world or user settings are opened. */
final class CombatChecks {
    static void require(boolean condition,String name){if(!condition)throw new AssertionError(name);}
    static int[] recipe(int id){return Arrays.stream(World.RECIPES).filter(r->r[0]==id).findFirst().orElseThrow();}
    static World scene()throws IOException{
        World w=new World(false);
        w.x=w.z=64.5;w.y=57;w.pitch=w.yaw=0;w.grounded=true;
        w.hour=23;w.populated=true;w.spawnTime=500;
        for(int a=48;a<=80;a++)for(int c=48;c<=80;c++)w.blocks[World.idx(a,56,c)]=3;
        return w;
    }
    static World.Entity spawn(World w,int kind,double dist){
        var e=new World.Entity(kind,w.x,w.y,w.z-dist);
        w.entities.add(e);return e;
    }
    static void step(World w,int frames){for(int i=0;i<frames;i++)w.wildlife(.01);}
    static void perk(World w,Armor.Perk p){
        int s=p.ordinal()/3;
        w.armor.owned[s]=7;w.armor.worn[s]=p.ordinal()%3+1;
    }
    static void movement()throws Exception{
        World w=scene();
        for(int i=0;i<100;i++)w.move(.01,0,1,false,false,false);
        require(Math.abs(w.z-59.95)<.01,"walk");
        for(int i=0;i<120;i++){
            w.z=64.5;
            for(int j=0;j<100;j++)w.move(.01,0,1,false,false,true);
            require(Math.abs(w.z-58.2)<.01,"sprint without fatigue");
        }
        perk(w,Armor.Perk.DASH);
        for(int j=0;j<100;j++)w.move(.01,0,1,false,false,true);
        require(Math.abs(w.z-50.325)<.01,"sprint upgrade");
        for(int j=0;j<26;j++)w.move(.01,0,0,j==0,false,false);
        w.move(.01,0,0,true,false,false);require(w.vy<1,"unarmored jump limit");
        w=scene();perk(w,Armor.Perk.JUMP);
        for(int j=0;j<27;j++)w.move(.01,0,0,true,false,false);
        require(w.vy<1&&w.airJump,"holding jump does not spend extra jump");
        w.move(.01,0,0,false,false,false);w.move(.01,0,0,true,false,false);
        require(w.vy>9&&!w.airJump,"double jump");
        w.move(.01,0,0,false,false,false);w.move(.01,0,0,true,false,false);
        require(w.vy<9.1,"no third jump");
        for(int j=0;j<90;j++)w.move(.01,0,0,false,false,false);
        require(w.grounded,"land after double jump");
        w=scene();w.y=57.2;w.set(64,57,64,11);perk(w,Armor.Perk.FINS);w.move(.01,0,1,false,true,false);
        require(w.vy<0&&64.5-w.z>.04,"fins and dive");
    }
    static void battle()throws Exception{
        for(int kind:new int[]{World.ZOMBIE,World.GHOST}){
            var w=scene();var m=spawn(w,kind,6);step(w,420);
            require(m.z>59&&w.hp<16,"pursue and hit "+kind);
            w.peaceful=true;step(w,1);require(w.entities.isEmpty(),"peaceful");
            w=scene();m=spawn(w,kind,1.4);m.timer=0;
            w.set(64,57,63,3);w.set(64,58,63,3);
            w.pursue(m,.01,0,1.4,1.4);
            require(m.wind==0,"no attack from inside wall");
        }
        World w=scene();w.spawnTime=0;step(w,550);
        require(w.entities.stream().filter(World.Entity::enemy).map(e->e.kind).distinct().count()==2,"both spawns");
        w.hour=12;step(w,1);require(w.entities.isEmpty(),"sunrise");
        w=scene();w.add(3,9);w.add(46,7);w.add(47,1);w.add(15,3);
        require(w.craft(recipe(World.ROCK))&&w.inv[41]==8&&w.inv[3]==8,"one stone to eight rocks");
        require(!w.craft(recipe(World.SLING)),"station gate");
        w.set(66,57,64,16);
        for(int id:new int[]{World.BAT,World.HAMMER,World.SLING}){
            require(w.craft(recipe(id))&&!w.craft(recipe(id))&&!World.placeable(id),"weapon recipe "+id);
        }
        var z=spawn(w,World.ZOMBIE,4);int hp=z.hp;
        require(w.fight(null)&&w.inv[41]==7,"fire");
        w.fight(null);require(w.inv[41]==7,"cooldown");
        step(w,21);require(z.hp==hp-4,"projectile hit");
        step(w,14);w.set(64,58,63,3);w.fight(null);step(w,13);
        require(z.hp==hp-4,"projectile respects walls");
        w.attack=0;w.inv[41]=0;int n=w.entities.size();
        require(w.fight(null)&&w.entities.size()==n,"empty sling");
        w=scene();z=spawn(w,World.ZOMBIE,2);
        w.add(World.BAT,1);w.equip(World.BAT);
        require(w.fight(null)&&z.hp==10,"bat damage");
        step(w,20);require(z.z<61.25,"bat pushes");
        w=scene();z=spawn(w,World.ZOMBIE,2);
        var other=spawn(w,World.GHOST,2);other.x+=1.15;other.y+=.4;
        w.add(World.HAMMER,1);w.equip(World.HAMMER);w.fight(null);
        require(z.hp==6&&other.hp==5&&other.stun>0&&w.attack>.8,"hammer splash");
        w.strike(other,10);w.strike(z,10);
        require(w.drops.stream().anyMatch(d->d.id==47)&&w.drops.stream().anyMatch(d->d.id==52),"loot");
        var training=World.training();step(training,950);require(training.hp<16,"practice encounter");
        var creative=new World(true);creative.hour=23;step(creative,600);
        require(creative.entities.stream().noneMatch(World.Entity::enemy),"creative safe");
    }
    static void gear()throws Exception{
        World w=scene();w.add(56,60);w.rolls.setSeed(27);
        require(!w.can(recipe(64)),"armor needs a bench");w.set(66,57,64,16);
        for(int i=0;i<4;i++){
            int[] r=recipe(64+i);
            for(int j=1;j<=3;j++){
                require(w.craft(r)&&Integer.bitCount(w.armor.owned[i])==j,"unique armor roll");
                require(w.armor.unlocked(i,w.armor.worn[i]),"equipped");
            }
            int bars=w.inv[56];require(!w.craft(r)&&w.inv[56]==bars,"no duplicate costs");
            int v=w.armor.worn[i];w.armor.toggle(i,v);require(w.armor.worn[i]==0,"take off");w.armor.toggle(i,v);
        }
        require(w.armor.protection()==40&&w.inv[56]==18,"full set");
        perk(w,Armor.Perk.MEND);w.hurt(null,4);require(w.hp==13&&w.regen==3.5,"armor and mending");
        perk(w,Armor.Perk.WARD);w.damage=0;w.hurt(null,4);require(w.hp==13&&w.wardTimer==12,"ward");
        perk(w,Armor.Perk.THORNS);var z=spawn(w,World.ZOMBIE,2);w.damage=0;w.hurt(z,4);require(z.hp==12,"thorns");
        perk(w,Armor.Perk.POWER);w.fight(null);require(z.hp==8,"melee upgrade");
        perk(w,Armor.Perk.HUNTER);perk(w,Armor.Perk.HASTE);w.attack=0;
        w.add(42,1);w.add(41,1);w.equip(42);w.fight(null);
        require(w.attack<.23&&w.entities.getLast().power==6,"ranged upgrades");
        w.add(28,1);w.equip(28);perk(w,Armor.Perk.MINER);require(w.duration(3)<.65,"quarry");
        perk(w,Armor.Perk.MAGNET);w.drop(14,1,w.x-3,w.y+.5,w.z);
        for(int i=0;i<140;i++)w.updateDrops(.01);require(w.inv[14]==1,"magnet");
        perk(w,Armor.Perk.VISION);
        Path tmp=Files.createTempDirectory("gear-check"),file=tmp.resolve("survival.evm");
        w.save(file);World copy=World.load(file,false);
        require(Arrays.equals(copy.armor.owned,w.armor.owned)&&Arrays.equals(copy.armor.worn,w.armor.worn)
            &&copy.armor.has(Armor.Perk.VISION)&&copy.wardTimer==12,"gear persists");
        byte[] bytes;
        try(var in=new GZIPInputStream(Files.newInputStream(file))){bytes=in.readAllBytes();}
        try(var out=new GZIPOutputStream(Files.newOutputStream(file))){out.write(bytes,0,bytes.length-60-29);}
        byte[] old=Files.readAllBytes(file);copy=World.load(file,false);
        require(copy.legacy&&copy.armor.protection()==0&&copy.inv[56]==18,"old save");
        copy.save(file);Path backup=tmp.resolve("survival.evm.pre-armor");
        require(Arrays.equals(old,Files.readAllBytes(backup))&&!World.load(file,false).legacy,"legacy backup");
        Files.delete(backup);Files.delete(file);Files.delete(tmp);
    }
    static void run()throws Exception{
        movement();battle();gear();
        System.out.println("Sprint, combat, upgrades and world migration passed");
    }
}
