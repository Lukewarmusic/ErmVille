import java.io.*;
import java.nio.file.*;
import java.util.*;

final class Profile {
    static final String[] LABELS={"Skin","Hair","Jacket","Trousers","Eyes"};
    static final String[] STYLES={"Crop","Fringe","Long","Bun","Shaved"};
    static final int[][] COLORS={
        {0xffd7b8,0xeeb58c,0xd49567,0xba7650,0x955538,0x693c2a,0x48291f},
        {0x281f23,0x583422,0xa44626,0xe1ae60,0xded5c7,0x644494,0x227e76},
        {0x26867b,0xa0ae49,0xc14837,0xe9a540,0x497faa,0x785693,0x383c47},
        {0x283344,0x486688,0x52402f,0x526349,0x27252e,0xab835a,0xd4c9b4},
        {0x32221b,0x644230,0x36867e,0x4b77b8,0x714992,0x738547,0x555767}
    };
    final int[] palette={2,1,0,0,2};
    int style=1,fov=96,distance=80;
    boolean third,created,objectives=true;
    int color(int i){return COLORS[i][palette[i]];}
    Profile copy(){
        Profile p=new Profile();
        System.arraycopy(palette,0,p.palette,0,palette.length);
        p.style=style;p.fov=fov;p.distance=distance;p.third=third;p.created=created;p.objectives=objectives;return p;
    }
    static Profile load(Path file)throws IOException{
        Profile p=new Profile();
        if(Files.exists(file))try(var in=new DataInputStream(Files.newInputStream(file))){
            p.created=in.readBoolean();p.third=in.readBoolean();p.fov=Math.clamp(in.readUnsignedByte(),60,120);
            p.style=in.readUnsignedByte()%STYLES.length;
            for(int i=0;i<p.palette.length;i++)p.palette[i]=in.readUnsignedByte()%COLORS[i].length;
            int saved=in.read();
            if(saved>=0)p.distance=Math.clamp(saved,32,96);
            p.objectives=in.read()!=0; // Earlier profiles end here and default to enabled.
        }
        return p;
    }
    void save(Path file)throws IOException{
        Files.createDirectories(file.getParent());
        Path tmp=file.resolveSibling("profile.tmp");
        try(var out=new DataOutputStream(Files.newOutputStream(tmp))){
            out.writeBoolean(created);out.writeBoolean(third);out.writeByte(fov);out.writeByte(style);
            for(int n:palette)out.writeByte(n);
            out.writeByte(distance);out.writeBoolean(objectives);
        }
        Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
    }
}
