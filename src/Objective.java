/** A suggested Survival route. Nothing here gates crafting, survey or combat. */
record Objective(int icon,String task,String hint){
    static final Objective COMPLETE=new Objective(Vault.SABER,"Cinder Vault conquered","Explore freely or find another vault");
    static Objective gather(int icon,String name,int count,int total,String tip){
        return new Objective(icon,name+"   "+count+" / "+total,tip);
    }
    static Objective wood(World w,int amount){
        int logs=(amount-w.inv[15]+3)/4;
        if(w.count(-1)<logs)return gather(5,"Collect logs",w.count(-1),logs,"Hold left click on a trunk. Pick up logs.");
        return gather(15,"Make planks",w.inv[15],w.inv[15]+4*logs,"E   Craft 4 planks from each log");
    }
    static Objective bench(World w){
        if(w.near(16))return null;
        if(w.inv[16]>0)return new Objective(16,"Place your workbench","Select it and right-click the ground");
        if(w.inv[15]<4&&w.count(-1)==0)return new Objective(16,"Return to a workbench","Or make another from one log");
        if(w.inv[15]<4)return wood(w,4);
        return new Objective(16,"Craft a workbench","E   Use 4 planks or return to a bench");
    }
    static Objective tool(World w,int id,String name,int sticks){
        int planks=(id==28?3:0)+(w.inv[46]<sticks?2:0);
        if(w.inv[15]<planks)return wood(w,planks);
        if(w.inv[46]<sticks)return new Objective(46,"Make sticks","E   Turn 2 planks into 4 sticks");
        Objective station=bench(w);
        return station!=null?station:new Objective(id,"Craft "+name,"E   Craft beside the workbench");
    }
    static Objective next(World w){
        if(w.creative||w.training)return null;
        Vault v=w.vault;
        if(w.inv[Vault.SABER]>0||w.inv[Vault.ARBALEST]>0)return COMPLETE;
        if(v.boss!=null)return new Objective(World.HAMMER,"Defeat the Cinder King",
            v.enraged?"Dodge the ring and watch for wisps":"Leave the red ring before it hits");
        if(v.guards){
            int left=0;
            for(var e:w.entities)if(e.bound&&e.hp>0)left++;
            return gather(51,"Defeat the guards",3-left,3,"Clear the hall to open the gate");
        }
        // The unopened purple chest is a persistent world edit, even after leaving.
        if(!v.checkedLoot){
            v.checkedLoot=true;
            for(var entry:w.frontier.edits.entrySet()){
                if(!entry.getValue().containsValue((byte)Sites.RELIC))continue;
                var key=entry.getKey();
                v.lootSite=Sites.lot(w.frontier.terrain,Math.floorDiv(key.x(),64),Math.floorDiv(key.z(),64),true);
                if(v.lootSite!=null)break;
            }
        }
        if(v.lootSite!=null){
            var lot=v.lootSite;
            long dx=lot.x()-w.worldX(),dz=lot.door()-w.worldZ();
            if(w.y<16&&Math.abs(dx)<12&&Math.abs(lot.z()-w.worldZ())<23)
                return new Objective(Vault.SABER,"Claim the relic","Right-click the purple chest at the back");
            if(Math.abs(dx)+Math.abs(dz)<5)return new Objective(Vault.SABER,"Return for the relic","Descend to the purple chest");
            return new Objective(Vault.SABER,"Return for the relic",
                "Entrance   "+Math.abs(dx)+(dx<0?" W   ":" E   ")+Math.abs(dz)+(dz<0?" N":" S"));
        }
        var lot=v.nearby(w);
        if(lot!=null&&Math.abs(w.worldX()-lot.x())<=4&&w.worldZ()>=lot.z()-7&&w.worldZ()<=lot.door()+5
                &&Math.abs(w.y-Math.max(8,Math.min(lot.y()+1,w.worldZ()-lot.z()-8)))<4){
            if(w.peaceful)return peaceful();
            if(w.y<=12&&w.worldZ()<=lot.z()+17){
                if(w.get((int)(lot.x()-w.frontier.ox),8,(int)(lot.z()-w.frontier.oz)+8)==Sites.GATE)
                    return new Objective(51,"Enter the guard hall","Defeat the three vault guards");
                return new Objective(World.HAMMER,"Enter the throne room","Go through the open gate");
            }
            return new Objective(24,"Descend into the vault","Follow the blue lights to the guards");
        }
        int[] bag=w.inv;
        boolean iron=bag[34]+bag[Vault.PICK]>0;
        boolean armed=bag[World.HAMMER]+bag[51]>0||bag[49]>0&&bag[50]>0;
        int bars=iron?0:3;
        if(bag[56]<bars){
            if(bag[28]+bag[31]==0){
                int woodNeeded=bag[46]<2?9:7;
                if(bag[16]==0&&bag[15]<woodNeeded&&!w.near(16))return wood(w,woodNeeded);
                Objective station=bench(w);
                return station!=null?station:tool(w,28,"a wood pickaxe",2);
            }
            if(bag[31]==0){
                if(bag[3]<3)return gather(3,"Mine stone",bag[3],3,"Equip your wood pickaxe");
                return tool(w,31,"a stone pickaxe",2);
            }
            int need=bars-bag[56];
            if(bag[13]<need)return gather(13,"Mine iron ore",bag[13],need,"Use a stone pickaxe or better");
            if(bag[12]<need)return gather(12,"Mine coal",bag[12],need,"Each iron bar needs one coal");
            if(!w.near(55)){
                if(bag[55]>0)return new Objective(55,"Place the kiln","Right-click the ground with the kiln");
                if(bag[3]<8)return gather(3,"Stone for a kiln",bag[3],8,"Mine stone or return to your kiln");
                Objective station=bench(w);
                return station!=null?station:new Objective(55,"Craft a kiln","E   Use 8 stone at the workbench");
            }
            return gather(56,"Smelt iron bars",bag[56],bars,"E   Use iron ore and coal at the kiln");
        }
        if(!iron)return tool(w,34,"an iron pickaxe",2);
        if(!armed){
            if(bag[3]<5)return gather(3,"Stone for a hammer",bag[3],5,"Use a pickaxe on stone");
            return tool(w,World.HAMMER,"a hammer",2);
        }
        if(w.peaceful)return peaceful();
        if(v.track!=Sites.VAULT||v.waypoint==null)
            return new Objective(24,"Find a Cinder Vault","F7   Cycle to a vault. Bring armor.");
        return new Objective(24,"Reach the lit arch","Follow the survey. Use a raft on water.");
    }
    static Objective peaceful(){
        return new Objective(51,"Enable vault combat","Esc   Turn Peaceful off when ready");
    }
}
