import java.awt.*;
import java.awt.image.BufferedImage;

/** The terrain sheet reuses these numbers for side faces. Keep equipment art separate. */
final class GearArt {
    static final int WHITE=0xf4f9ee, STEEL=0x9fb8c8, BLUE=0x54728b, EDGE=0x20323f,
        DARK=0x613425, WOOD=0xbf7137, GOLD=0xffc65a, CYAN=0x47e3ce;
    static final BufferedImage[] ICONS=new BufferedImage[76];
    static {
        for(int i:new int[]{41,42,43,44,64,65,66,67,68,69,70,71,72,73,74,75})ICONS[i]=draw(i);
    }
    static void rect(Graphics2D g,int color,int x,int y,int w,int h){
        g.setColor(new Color(color));g.fillRect(x,y,w,h);
    }
    static BufferedImage draw(int id){
        var image=new BufferedImage(20,20,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        switch(id){
            case Vault.STAR,Vault.CRYSTAL -> {
                for(int i=0;i<3;i++){
                    int y=i==1?1:7;
                    rect(g,EDGE,2+5*i,y,6,18-y);rect(g,id==Vault.STAR?CYAN:0xff6138,3+5*i,y+1,4,16-y);
                    rect(g,WHITE,4+5*i,y+2,1,6);
                }
            }
            case Vault.SABER,Vault.PICK -> {
                for(int i=0;i<15;i++){
                    rect(g,EDGE,i+1,15-i,4,4);
                    rect(g,i<5?WOOD:id==Vault.PICK?CYAN:0xff6732,i+1,15-i,3,3);
                    if(i>6)rect(g,WHITE,i+1,15-i,1,1);
                }
                for(int i=0;i<8;i++)rect(g,id==Vault.PICK?CYAN:GOLD,i+(id==Vault.PICK?9:3),i+(id==Vault.PICK?2:10),3,3);
            }
            case Vault.ARBALEST -> {
                for(int i=0;i<14;i++){
                    rect(g,BLUE,2+i,15-i,4,4);rect(g,CYAN,2+i,15-i,2,2);
                    rect(g,GOLD,4+i,2+i,3,3);
                }
                rect(g,WHITE,14,1,5,5);
            }
            case Vault.TONIC -> {
                rect(g,DARK,6,1,8,6);rect(g,GOLD,5,4,10,2);
                rect(g,STEEL,3,7,14,11);rect(g,0xf24d35,4,9,12,8);
                rect(g,WHITE,6,12,8,2);rect(g,WHITE,9,10,2,6);
            }
            case World.CART -> {
                rect(g,DARK,1,5,18,9);rect(g,WOOD,2,5,16,6);
                rect(g,GOLD,1,5,18,2);rect(g,CYAN,2,9,16,1);
                for(int x:new int[]{2,12}){
                    rect(g,EDGE,x,12,6,5);rect(g,EDGE,x+1,11,4,7);
                    rect(g,WOOD,x+1,12,4,5);rect(g,GOLD,x+2,13,2,3);
                }
            }
            case World.RAFT -> {
                for(int i=0;i<4;i++){
                    rect(g,DARK,1+i,8+2*i,15,4);rect(g,WOOD,1+i,8+2*i,14,2);
                    rect(g,GOLD,1+i,8+2*i,2,2);
                }
                rect(g,DARK,9,1,2,10);
                for(int i=0;i<6;i++)rect(g,i==4?CYAN:WHITE,11,i+2,i+1,1);
                rect(g,CYAN,3,18,14,1);
            }
            case World.ROCK -> {
                rect(g,EDGE,2,9,11,7);rect(g,BLUE,3,8,9,7);rect(g,STEEL,4,7,7,5);
                rect(g,WHITE,5,7,4,2);rect(g,EDGE,11,12,7,5);rect(g,STEEL,12,11,5,4);
                rect(g,BLUE,13,14,4,2);rect(g,WHITE,12,11,3,1);
            }
            case World.SLING -> {
                for(int i=0;i<5;i++)for(int sign:new int[]{1,-1}){
                    int x=8+sign*(5-i);
                    rect(g,DARK,x,3+i,4,5);rect(g,WOOD,x,3+i,3,4);
                    rect(g,GOLD,x,3+i,1,2);
                    rect(g,CYAN,x,4+i/2,3,1);
                }
                rect(g,DARK,8,10,4,9);rect(g,WOOD,8,10,3,8);rect(g,GOLD,7,11,6,2);
                rect(g,BLUE,8,5,4,3);rect(g,WHITE,8,5,3,1);
            }
            case World.BAT, World.HAMMER -> {
                for(int i=0;i<14;i++){
                    int w=id==World.BAT&&i>=7?5:3;
                    int x=1+i-(w-3)/2,y=16-i;
                    rect(g,DARK,x,y,w+1,w);rect(g,WOOD,x,y,w,w-1);
                    rect(g,i<5?CYAN:GOLD,x,y,2,2);
                }
                if(id==World.HAMMER)for(int i=0;i<10;i++){
                    int x=7+i,y=1+i;
                    rect(g,EDGE,x-1,y,5,6);rect(g,BLUE,x,y,4,5);
                    rect(g,STEEL,x,y,4,3);rect(g,i==4?GOLD:WHITE,x,y,2,2);
                }
            }
            case Armor.HELM -> {
                rect(g,BLUE,2,5,16,12);rect(g,STEEL,3,3,14,12);rect(g,WHITE,5,3,9,2);
                rect(g,EDGE,5,10,10,9);rect(g,BLUE,9,10,2,5);rect(g,CYAN,4,8,12,2);
                rect(g,GOLD,8,7,4,3);
            }
            case Armor.CHEST -> {
                rect(g,BLUE,4,6,12,12);rect(g,STEEL,5,4,10,11);rect(g,EDGE,7,3,6,4);
                rect(g,WHITE,1,3,5,6);rect(g,WHITE,14,3,5,6);
                rect(g,BLUE,1,7,5,4);rect(g,BLUE,14,7,5,4);
                rect(g,BLUE,9,7,2,8);rect(g,CYAN,8,9,4,4);rect(g,GOLD,5,15,10,2);
            }
            case Armor.LEGS -> {
                rect(g,BLUE,3,3,14,6);rect(g,GOLD,8,3,4,3);
                for(int x:new int[]{3,11}){
                    rect(g,BLUE,x,8,6,10);rect(g,STEEL,x,7,5,9);rect(g,WHITE,x,7,2,6);rect(g,CYAN,x,13,5,2);
                }
            }
            case Armor.BOOTS -> {
                for(int x:new int[]{1,11}){
                    rect(g,BLUE,x+2,4,6,13);rect(g,STEEL,x+2,5,5,10);rect(g,CYAN,x+1,5,7,2);
                    rect(g,STEEL,x,12,6,5);rect(g,WHITE,x,12,4,2);rect(g,GOLD,x,16,8,2);
                }
            }
        }
        g.dispose();return image;
    }
}
