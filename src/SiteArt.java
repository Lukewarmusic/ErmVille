import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** 8 x 5 tiles. Each shop fascia spans five adjacent voxels. */
final class SiteArt {
    final BufferedImage image=new BufferedImage(640,400,BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g=image.createGraphics();
    final Random rng=new Random(775);
    static final int GOLD=0xfbc254,DARK=0x20222e,ICE=0x5beeff,HEAT=0xff632d;
    void rect(int color,int x,int y,int w,int h){GearArt.rect(g,color,x,y,w,h);}
    void outline(int color,int x,int y,int w,int h){g.setColor(new Color(color));g.drawRect(x,y,w,h);}
    void type(String label,int center,int y,int size){
        g.setFont(new Font("SansSerif",Font.BOLD,size));g.setColor(Color.WHITE);
        g.drawString(label,center-g.getFontMetrics().stringWidth(label)/2,y);
    }
    void paint(int b){
        int oak=0xab6436;
        switch(b){
            case Sites.BOX,Sites.EMPTY,Sites.LOCK,Sites.RELIC->{
                boolean shut=b!=Sites.EMPTY,rare=b>=Sites.LOCK;
                int band=rare?GOLD:0x503324;
                rect(rare?0x42255d:oak,0,0,80,80);
                for(int i=0;i<80;i+=10)rect(rare?DARK:0x813f26,0,i,80,2);
                for(int i:new int[]{1,69}){rect(band,i,0,10,80);rect(band,0,i,80,9);}
                rect(DARK,0,25,80,5);
                if(shut){
                    rect(DARK,29,19,22,28);rect(rare?(b==Sites.LOCK?HEAT:ICE):GOLD,32,22,16,22);
                    rect(DARK,38,29,5,8);
                }else rect(DARK,8,8,64,24);
                for(int x:new int[]{4,72})for(int y:new int[]{4,71})rect(0xede3be,x,y,4,4);
            }
            case Sites.WALL,Sites.STEP,Sites.GATE,Sites.SEAL,Sites.STEEL,Sites.EMBER->{
                rect(0x292739,0,0,80,80);
                for(int y=0;y<80;y+=20)for(int x=-y%40;x<80;x+=40){
                    rect(b==Sites.STEP?0x967666:0x524d63,x+1,y+1,38,18);
                    rect(0x7b7783,x+2,y+1,36,2);
                }
                if(b==Sites.SEAL||b==Sites.GATE){
                    rect(DARK,0,0,80,80);
                    for(int i=0;i<4;i++){rect(GOLD,6+i*20,0,4,80);rect(HEAT,0,6+i*20,80,3);}
                    g.rotate(Math.PI/4,40,40);rect(DARK,15,15,50,50);rect(HEAT,20,20,40,40);rect(DARK,25,25,30,30);rect(GOLD,33,33,14,14);
                }
                if(b==Sites.STEEL||b==Sites.EMBER)for(int i=0;i<15;i++){
                    int a=rng.nextInt(68),c=rng.nextInt(69);
                    rect(DARK,a,c,14,12);rect(b==Sites.STEEL?ICE:HEAT,a+2,c+2,10,8);
                    rect(0xfff3cb,a+3,c+3,6,3);
                }
            }
            case Sites.SHELF->{
                rect(DARK,0,0,80,80);
                int[] jars={0xe45347,0xffc251,0x28ac83,0x398ae3,0xc15588};
                for(int y=0;y<80;y+=40){
                    for(int x=1;x<80;x+=16){
                        int h=19+rng.nextInt(10);
                        rect(jars[rng.nextInt(5)],x,y+34-h,13,h);
                        rect(0xffe7ad,x,y+18,13,7);rect(0xfff8d3,x+2,y+34-h,10,3);
                    }
                    rect(0xced3cb,0,y+34,80,6);rect(GOLD,14,y+34,14,5);
                }
            }
            case Sites.CARTON->{
                rect(0xba854e,0,0,80,80);rect(0xd5ab6c,32,0,16,80);
                rect(0xeee8d0,8,18,29,26);
                for(int i=10;i<33;i+=3)rect(DARK,i,23,rng.nextInt(2)+1,14);
                for(int i=0;i<3;i++)outline(0x764824,i,i,79-2*i,79-2*i);
            }
            default->{
                int[] colors={0x135eb3,0xdd2637,0xeceae0,0x163468};
                rect(colors[b-90],0,0,80,80);outline(0x364558,0,0,79,79);
            }
        }
    }
    SiteArt(){
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        var base=g.getTransform();
        for(int i=0;i<16;i++){
            g.translate(i%8*80,i/8*80);g.setClip(0,0,80,80);paint(80+i);
            g.setTransform(base);g.setClip(null);
        }
        int[] colors={0x105cb7,0x17356f,0xd51b34,0x183668};
        for(int k=0;k<20;k++){
            int x=k%8*80,y=160+k/8*80,i=k/5;
            g.setClip(x,y,80,80);
            g.translate(x-k%5*80,y);
            rect(colors[i],0,0,400,80);
            if(i==0){type("Walmart",160,59,58);
                g.setColor(new Color(GOLD));
                for(int j=0;j<6;j++){g.fillRoundRect(344,9,8,20,7,7);g.rotate(Math.PI/3,348,40);}
            }else if(i==1){type("FOOD LION",200,59,56);rect(ICE,14,69,372,3);}
            else if(i==2){type("TARGET",228,59,58);
                g.setColor(Color.WHITE);g.fillOval(24,10,60,60);g.setColor(new Color(colors[i]));g.fillOval(34,20,40,40);
                g.setColor(Color.WHITE);g.fillOval(44,30,20,20);
            }else{type("Amcor",200,38,40);type("SPECIALTY CARTONS",200,69,25);rect(ICE,0,0,8,80);rect(ICE,392,0,8,80);}
            g.setTransform(base);g.setClip(null);
        }
        g.dispose();
    }
}
