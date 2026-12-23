import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import javax.sound.sampled.*;
import static java.lang.Math.*;

/** Synthesized effects. The mixer runs outside the render loop and is optional. */
final class Sound {
    enum Cue { GRASS, STONE, WOOD, PLACE, CRAFT, HIT, ARROW, STEP, CLICK }
    static final int RATE=24000;
    private final ArrayBlockingQueue<Cue> queue=new ArrayBlockingQueue<>(16);
    private volatile boolean enabled=true;

    void start(){
        Thread.ofPlatform().daemon().name("ErmVille audio").start(this::mix);
    }
    void play(Cue cue){if(enabled)queue.offer(cue);}
    boolean toggle(){enabled=!enabled;queue.clear();return enabled;}
    void breakBlock(int b){
        if(World.logBlock(b)||b==15||b==16||b==61)play(Cue.WOOD);
        else if(b==3||b>=12&&b<=14||b==55||b>=57)play(Cue.STONE);
        else play(Cue.GRASS);
    }
    static float[] synth(Cue effect){
        var random=new Random(51+effect.ordinal());
        float[] samples=new float[effect==Cue.CRAFT?8800:5200];
        double low=0;
        for(int i=0;i<samples.length;i++){
            double t=i/(double)RATE,n=2*random.nextDouble()-1;
            low+=.24*(n-low);
            double v=switch(effect){
                case GRASS -> (low+.28*n)*exp(-20*t)*(.7+.3*sin(t*255));
                case STONE -> .52*n*exp(-38*t)+.22*sin(8120*t)*exp(-25*t)+.32*sin(1520*t)*exp(-43*t);
                case WOOD -> (.8*sin(1020*t)+.52*sin(1740*t)+.48*low)*exp(-34*t);
                case PLACE -> (sin(t*(950-1300*t))+.7*low)*exp(-37*t);
                case CRAFT -> .45*sin(2*PI*659*t)*exp(-14*t)+(t>.07?.43*sin(2*PI*988*(t-.07))*exp(-13*(t-.07)):0);
                case HIT -> (.9*sin(630*t)+n)*exp(-24*t);
                case ARROW -> (n-low)*exp(-22*t)+.3*sin(t*(4100-4200*t))*exp(-17*t);
                case STEP -> (.37*low+.18*sin(604*t))*exp(-36*t);
                case CLICK -> .48*sin(3250*t)*exp(-85*t);
            };
            samples[i]=(float)(v*min(1,i/32.)*min(1,(samples.length-i)/128.));
        }
        return samples;
    }
    private void mix(){
        var format=new AudioFormat(RATE,16,1,true,false);
        try(SourceDataLine line=AudioSystem.getSourceDataLine(format)){
            line.open(format,2048);
            var sounds=new EnumMap<Cue,float[]>(Cue.class);
            for(var c:Cue.values())sounds.put(c,synth(c));
            float[] ring=new float[16384];
            byte[] bytes=new byte[512];
            int head=0;
            line.start();
            while(true){
                for(Cue c;(c=queue.poll())!=null;){
                    float[] sample=sounds.get(c);
                    for(int i=0;i<sample.length;i++)ring[(head+i)&16383]+=sample[i];
                }
                for(int i=0;i<bytes.length;i+=2){
                    int s=enabled?clamp((int)(ring[head]*9700),-32767,32767):0;
                    bytes[i]=(byte)s;bytes[i+1]=(byte)(s>>8);
                    ring[head]=0;head=(head+1)&16383;
                }
                line.write(bytes,0,bytes.length);
            }
        }catch(LineUnavailableException|IllegalArgumentException|SecurityException e){
            enabled=false;
            System.err.println("Audio unavailable. Continuing silently.");
        }
    }
}
