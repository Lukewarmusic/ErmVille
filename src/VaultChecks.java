import java.nio.file.*;
import java.util.*;

final class VaultChecks {
    static void check(boolean ok,String name){Checks.check(ok,name);}
    static Sites.Lot visit(World w,int type){
        Sites.Lot lot=Sites.closest(w,type);
        check(lot!=null,"site "+type);
        w.frontier.shift(w,(lot.x()&-16L)-64,(lot.z()&-16L)-48);
        w.x=lot.x()-w.frontier.ox+.5;w.y=lot.y()+1;w.z=lot.door()-w.frontier.oz+.5;
        w.yaw=0;w.pitch=-.09;w.populated=true;w.grounded=true;
        return lot;
    }
    static void arena(World w,Sites.Lot lot){
        int c=(int)(lot.z()-w.frontier.oz);
        w.z=c+14.5;w.y=8;w.wildlife(.01);
        check(w.entities.stream().filter(e->e.bound).count()==3,"guards spawn");
        check(Objective.next(w).task().contains("guards"),"guard objective");
        for(var e:w.entities)if(e.bound)w.strike(e,50);
        w.wildlife(.01);check(w.get((int)w.x,8,c+8)==0,"guards open door");
        w.z=c+6.5;w.wildlife(.01);
        check(w.vault.boss!=null,"boss spawn");
        check(Objective.next(w).task().contains("King"),"boss objective");
    }
    static World picture(String name)throws Exception{
        World w=new World(false,2269051);w.hour=10;
        int kind=switch(name){case "hut"->5;case "walmart","aisle"->1;case "food"->2;case "target"->3;case "lodge"->4;default->0;};
        var lot=visit(w,kind);
        w.pitch=-.12;
        switch(name){
            case "hut"->{w.x+=1.6;w.z+=4.95;w.y+=.62;w.yaw=.30;}
            case "aisle"->{w.z-=2;w.pitch=-.05;}
            case "food","walmart","target"->{w.z+=15;w.y+=4;w.pitch=-.095;}
            case "gate"->{w.y=8;w.z=lot.z()-w.frontier.oz+15.6;w.wildlife(.01);w.notice=0;}
            case "king","treasure"->{
                arena(w,lot);w.pitch=-.19;w.notice=0;
                w.add(World.HAMMER,1);w.equip(World.HAMMER);
                if(name.equals("king")){
                    CombatChecks.step(w,185);
                }else{
                    w.strike(w.vault.boss,200);w.wildlife(.01);w.z=lot.z()-w.frontier.oz-2.5;w.pitch=-.24;
                    w.add(Vault.SABER,1);w.equip(Vault.SABER);w.notice=0;
                }
            }
            case "portal"->{w.z+=5;w.y+=1.8;w.pitch=-.17;}
            default->{w.z+=kind==4?7:8.85;w.y+=2.2;w.pitch=-.10;}
        }
        return w;
    }
    static void patches()throws Exception{
        World w=new World(false,784);
        Scenery s=new Scenery(),reference=new Scenery();
        for(int distance:new int[]{32,96}){
            s.rebuild(w,distance);
            for(int n=0;n<8;n++){
                int x=n==0?0:n==1?127:62+n;
                w.set(x,67,64,15);s.rebuild(w,distance);
                check(s.upload.remaining()<=27&&s.ceiling==67,"tiny upload");
                w.set(x,67,64,0);s.rebuild(w,distance);
                w.set(x,26,64,1);w.set(x,25,64,2);w.set(x,27,64,0);
                w.set(x,25,63,1);w.set(x,26,63,0);w.set(x,26,65,1);
                s.rebuild(w,distance);
            }
            reference.rebuild(w,distance);
            check(s.ceiling==reference.ceiling&&Arrays.equals(s.counts,reference.counts)
                &&Arrays.equals(s.shapes,reference.shapes),"partial uploads match full scene");
        }
    }
    static void battle()throws Exception{
        World w=new World(false,2269051);Sites.Lot lot=visit(w,0);arena(w,lot);
        w.add(World.HAMMER,1);w.equip(World.HAMMER);w.add(Vault.TONIC,3);
        for(int slot=0;slot<4;slot++){w.armor.owned[slot]=1;w.armor.worn[slot]=1;}
        // Fight at normal weapon cadence, prioritizing summoned ghosts.
        int strikes=0;
        for(int i=0;i<2400&&w.vault.boss!=null;i++){
            var target=w.vault.boss;
            for(var e:w.entities)if(e.kind==World.GHOST&&e.hp>0&&Math.hypot(e.x-w.x,e.z-w.z)<3)target=e;
            double a=target.x-w.x,c=target.z-w.z;
            w.yaw=Math.atan2(-a,-c);w.pitch=Math.atan2(target.y+target.height()*.5-w.y-1.62,Math.hypot(a,c));
            if(w.hp<=8&&w.inv[Vault.TONIC]>0){w.add(Vault.TONIC,-1);w.hp+=6;}
            w.move(.01,0,Math.hypot(a,c)>2.5?1:0,false,false,false);
            w.wildlife(.01);
            if(w.attack<=0&&Math.hypot(a,c)<3){w.fight(w.aim());strikes++;}
        }
        check(w.get((int)(lot.x()-w.frontier.ox),8,(int)(lot.z()-w.frontier.oz)-7)==Sites.RELIC
            &&strikes>=10&&w.hp>0,"winnable fight with combat controls");
    }
    static void oldMarket(Path save)throws Exception{
        World w=new World(false,2269051);
        var current=Sites.closest(w,Sites.WALMART);
        var region=new Terrain.Chunk(current.x()&-64L,current.z()&-64L);
        w.frontier.terrain=new Terrain(2269051,Set.of(),Set.of(region));
        var old=visit(w,Sites.WALMART);
        int x=(int)w.x,z=(int)(old.z()-w.frontier.oz)-4;
        check(old.compact()&&Vault.open(w,Checks.block(w,x,old.y()+1,z)),"old shop crate");
        w.home();w.save(save);
        // Recreate a Cinder Vaults file without the compact region list.
        byte[] bytes;
        try(var in=new java.util.zip.GZIPInputStream(Files.newInputStream(save))){bytes=in.readAllBytes();}
        bytes[bytes.length-49]=64;
        try(var out=new java.util.zip.GZIPOutputStream(Files.newOutputStream(save))){out.write(bytes,0,bytes.length-20);}
        w=World.load(save,false);
        check(w.oldStores,"detect earlier store version");
        w.save(save);
        w=World.load(save,false);
        check(visit(w,Sites.WALMART).equals(old)&&w.get(x,old.y()+1,z)==Sites.EMPTY,"old crate and site retained");
        check(!Sites.closest(w,Sites.TARGET).compact(),"new store elsewhere");
        Files.delete(save.resolveSibling(save.getFileName()+".pre-stores"));
        Files.delete(save);
    }
    static void guide()throws Exception{
        World w=new World(false,2269051);
        check(Objective.next(w).task().endsWith("0 / 3"),"start with three logs");
        w.add(7,1);w.add(9,2);
        check(Objective.next(w).icon()==15,"mixed logs");
        for(int i=0;i<3;i++)Checks.craft(w,0);
        check(Objective.next(w).icon()==16,"bench");
        Checks.craft(w,1);
        check(Objective.next(w).task().startsWith("Place"),"place bench");
        w.set(62,26,77,16);w.add(16,-1);
        check(Objective.next(w).icon()==46,"sticks");
        Checks.craft(w,2);
        check(Objective.next(w).icon()==28,"wood pick");
        Checks.craft(w,4);
        check(Objective.next(w).icon()==3,"stone");
        w.add(3,11);
        check(Objective.next(w).icon()==31,"stone pick");
        Checks.craft(w,7);
        check(Objective.next(w).icon()==13,"iron ore");
        w.add(13,3);
        check(Objective.next(w).icon()==12,"coal");
        w.add(12,3);
        check(Objective.next(w).icon()==55,"kiln");
        Checks.craft(w,11);w.set(63,26,77,55);w.add(55,-1);
        for(int i=0;i<3;i++){
            check(Objective.next(w).icon()==56,"smelt");
            Checks.craft(w,12);
        }
        w.add(46,4);
        check(Objective.next(w).icon()==34,"iron pick");
        Checks.craft(w,13);
        check(Objective.next(w).icon()==3,"hammer stone");w.add(3,5);
        check(Objective.next(w).icon()==World.HAMMER,"hammer");
        Checks.craft(w,23);
        check(Objective.next(w).task().startsWith("Find"),"survey advice");
        w.vault.locate(w);
        check(Objective.next(w).task().startsWith("Reach"),"survey route");
        w.peaceful=true;
        check(Objective.next(w).equals(Objective.peaceful()),"peaceful hint");
        check(Objective.next(new World(true))==null&&Objective.next(World.training())==null,"survival only");
    }
    static void run()throws Exception{
        guide();
        patches();battle();
        Path dir=Files.createTempDirectory("erm-vault"),save=dir.resolve("test.evm");
        oldMarket(save);
        World w=new World(false,2269051);
        check(w.get(56,28,78)==Sites.SIGN+17,"Amcor sign");
        for(int kind=1;kind<=4;kind++){
            var lot=visit(w,kind);
            int x=(int)w.x,z=(int)(lot.z()-w.frontier.oz);
            int d=lot.depth();
            check(w.get(x,lot.y()+1,z+d)==0,"store door");
            if(kind!=4){
                check(w.get(x,lot.y()+6,z+d+3)==Sites.SIGN+5*(kind-1)+2,"sign "+kind);
                for(int i=-lot.width();i<=lot.width();i++)for(int j=-d;j<=d;j++)
                    check(w.get(x+i,lot.y(),z+j)==59,"contiguous shop floor");
                for(int j=d+4;j>2-d;j--)for(int h=1;h<=2;h++)
                    check(w.get(x,lot.y()+h,z+j)==0,"walk to stockroom");
                check(w.get(x+lot.width()-2,lot.y()+1,z+1)==Sites.BOX,"side crate");
            }
            var box=Checks.block(w,x,lot.y()+1,z+2-d);
            check(box.id()==Sites.BOX&&Vault.open(w,box),"store loot");
            int n=Arrays.stream(w.inv).sum();
            check(n>0&&!Vault.open(w,box)&&Arrays.stream(w.inv).sum()==n,"single-use crate");
            w.save(save);w=World.load(save,false);
            check(w.get(x,lot.y()+1,z+2-d)==Sites.EMPTY&&Arrays.stream(w.inv).sum()==n,"persistent crate");
        }
        w=new World(false,2269051);var site=visit(w,0);
        long Z=site.z();
        for(int i=0;i<1100&&w.worldZ()>Z+13;i++)w.move(.01,0,1,false,false,false);
        check(w.worldZ()<=Z+13&&w.y==8,"walk down vault stairs");
        for(int i=0;i<1100&&w.worldZ()<site.door();i++)w.move(.01,0,-1,false,false,false);
        check(w.worldZ()>=site.door()&&w.y==site.y()+1,"walk back out");
        w=new World(false,2269051);site=visit(w,0);
        int x=(int)w.x,z=(int)(site.z()-w.frontier.oz);
        w.add(34,1);w.equip(34);
        var ore=Checks.block(w,x+2,8,z-7);
        check(!w.mine(ore)&&w.get(x,8,z-7)==Sites.LOCK,"boss loot protected");
        arena(w,site);
        CombatChecks.step(w,290);check(w.hp<16,"boss punishes standing still");
        w.strike(w.vault.boss,55);w.wildlife(.01);
        check(w.vault.enraged&&w.entities.stream().filter(e->e.bound).count()==3,"second phase");
        w.strike(w.vault.boss,100);w.wildlife(.01);
        check(w.get(x,8,z-7)==Sites.RELIC&&w.mine(ore),"veins unlocked");
        check(Objective.next(w).task().startsWith("Claim"),"chest objective");
        w.save(save);w=World.load(save,false);
        check(Objective.next(w).task().startsWith("Claim"),"unclaimed relic after reload");
        var chest=Checks.block(w,x,8,z-7);
        check(Vault.open(w,chest)&&!Vault.open(w,chest),"claim once");
        int weapon=w.item();check(weapon==Vault.SABER||weapon==Vault.ARBALEST,"rare item");
        w.save(save);w=World.load(save,false);w.wildlife(.01);
        check(Objective.next(w)==Objective.COMPLETE,"relic completion after reload");
        check(w.item()==weapon&&w.vault.boss==null&&w.get(x,8,z-7)==Sites.EMPTY&&w.get(x+2,8,z-7)==0,"clear persisted");
        check(w.inv[Vault.STAR]==2&&w.inv[Vault.CRYSTAL]==2,"ore persisted");
        w.add(23,1);Checks.craft(w,31);check(w.inv[Vault.TONIC]>=2,"tonic");
        w.add(Vault.STAR,1);w.add(46,2);w.set(x+1,8,z+6,16);Checks.craft(w,30);
        check(w.item()==Vault.PICK&&w.requirement(14).isEmpty(),"pick upgrade");
        Files.delete(save);Files.delete(dir);
        w=CombatChecks.scene();w.add(Vault.SABER,1);w.equip(Vault.SABER);
        var m=CombatChecks.spawn(w,World.GHOST,2);m.y+=.6;w.hp=9;w.fight(null);
        check(m.hp<=0&&w.hp==11,"saber life steal");
        w.add(Vault.ARBALEST,1);w.add(50,1);w.equip(Vault.ARBALEST);w.attack=0;
        m=CombatChecks.spawn(w,World.ZOMBIE,4);w.fight(null);CombatChecks.step(w,13);
        check(m.hp==2&&m.stun>0&&w.inv[50]==0,"arbalest");
        w=new World(false,2269051);site=visit(w,0);arena(w,site);CombatChecks.step(w,169);
        w.x+=5;CombatChecks.step(w,108);check(w.hp==16,"escape telegraphed hit");
        w.peaceful=true;w.wildlife(.01);check(w.vault.boss==null,"peaceful");
        System.out.println("Retail, crates, vault stairway, guards, boss, dodge, gear and reload passed");
    }
}
