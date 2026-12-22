import java.nio.file.*;
import java.util.*;

final class Checks {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static void craft(World w,int i){check(w.craft(World.RECIPES[i]),"recipe "+i);}
    static World.Hit block(World w,int a,int b,int c){return new World.Hit(a,b,c,w.get(a,b,c),a,b+1,c,2);}
    public static void main(String[] args)throws Exception{
        World w=new World(false);
        check(!w.collision(w.x,w.y,w.z),"spawn");
        check(!w.fly&&w.hp==16,"survival");
        for(int i=0;i<3;i++){
            w.set(63,26+i,76,5);
            check(w.mine(block(w,63,26+i,76)),"log");
            craft(w,0);
        }
        craft(w,1);craft(w,2);
        check(!w.can(World.RECIPES[4]),"workbench required");
        w.equip(16);check(w.place(block(w,64,25,76)),"place workbench");
        craft(w,4);
        w.set(65,25,76,3);w.equip(0);
        check(!w.mine(block(w,65,25,76)),"no hand mining");
        w.equip(28);check(w.mine(block(w,65,25,76))&&w.inv[3]==1,"pickaxe");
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
        Path tmp=Files.createTempDirectory("ermville");
        for(var game:List.of(w,c)){
            var path=tmp.resolve(game.creative?"creative.evm":"survival.evm");
            game.save(path);var copy=World.load(path,game.creative);
            check(Arrays.equals(copy.blocks,game.blocks)&&Arrays.equals(copy.inv,game.inv)
               &&Arrays.equals(copy.bar,game.bar)&&copy.fly==game.fly&&copy.y==game.y,"round trip");
            Files.delete(path);
        }
        Files.delete(tmp);
        System.out.println("Survival, stations, tools, Creative, flight and saves passed");
    }
}
