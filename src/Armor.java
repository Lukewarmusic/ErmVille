import java.io.*;
import java.util.*;
import java.util.random.RandomGenerator;

/** Each row holds up to three distinct crafted variants. Zero means unequipped. */
final class Armor {
    static final int HELM=64, CHEST=65, LEGS=66, BOOTS=67;
    static final String[] NAMES={"Iron helm","Breastplate","Greaves","Iron boots"};
    enum Perk {
        VISION("Night vision","Brightens caves and the night sky."),
        MAGNET("Magnet","Pulls in loose items from 4 blocks."),
        HUNTER("Sharpshooter","Rocks and arrows deal +2 damage."),
        MEND("Mending","Recover health twice as fast."),
        THORNS("Thorns","Returns 3 damage to attackers."),
        WARD("Ward","Blocks one hit every 12 seconds."),
        HASTE("Quick draw","Ranged attacks recover 30% faster."),
        POWER("Heavy blow","Melee attacks deal +2 damage."),
        MINER("Quarry","Mine stone and ores 35% faster."),
        JUMP("Double jump","Tap Space again while airborne."),
        DASH("Trail runner","Sprint 25% faster on land."),
        FINS("Fins","Swim 60% faster.");
        final String label,tip;
        Perk(String label,String tip){this.label=label;this.tip=tip;}
    }
    static final Perk[] ALL=Perk.values();
    final int[] owned=new int[4], worn=new int[4];
    int revision;
    static boolean piece(int id){return id>=HELM&&id<=BOOTS;}
    static Perk perk(int slot,int variant){return ALL[3*slot+variant-1];}
    boolean has(Perk p){return worn[p.ordinal()/3]==p.ordinal()%3+1;}
    boolean unlocked(int slot,int variant){return (owned[slot]&(1<<(variant-1)))!=0;}
    int protection(){
        int n=0;
        for(int v:worn)if(v!=0)n++;
        return n*10;
    }
    boolean complete(int id){return owned[id-HELM]==7;}
    Perk forge(int id,RandomGenerator rng){
        int slot=id-HELM;
        int options=7^owned[slot];
        if(options==0)throw new IllegalStateException("All variants already forged");
        int pick=rng.nextInt(Integer.bitCount(options));
        for(int i=0;i<pick;i++)options&=options-1;
        int bit=Integer.lowestOneBit(options);
        owned[slot]|=bit;
        worn[slot]=Integer.numberOfTrailingZeros(bit)+1;
        revision++;
        return perk(slot,worn[slot]);
    }
    void toggle(int slot,int variant){
        if(!unlocked(slot,variant))return;
        worn[slot]=worn[slot]==variant?0:variant;
        revision++;
    }
    void write(DataOutputStream out)throws IOException{
        out.writeInt(0x41524d31);
        for(int i=0;i<4;i++){out.writeByte(owned[i]);out.writeByte(worn[i]);}
    }
    void read(DataInputStream in)throws IOException{
        if(in.readInt()!=0x41524d31)throw new IOException("Unknown armor format");
        for(int i=0;i<4;i++){
            owned[i]=in.readUnsignedByte();worn[i]=in.readUnsignedByte();
            if(owned[i]>7||worn[i]>3||worn[i]!=0&&!unlocked(i,worn[i]))throw new IOException("Invalid gear");
        }
        revision++;
    }
}
