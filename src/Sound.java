import java.io.*;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import javax.sound.sampled.*;
import static java.lang.Math.*;

/** Stereo menu stream, recorded clips and game effects. The mixer runs outside the render loop and is optional. */
final class Sound {
    enum Cue { GRASS, STONE, WOOD, PLACE, CRAFT, HIT, ARROW, STEP, CLICK, HEY, INTRO, JOKE }
    static final int RATE=24000, OUTPUT=44100;
    static final float MUSIC_GAIN=.10f;
    volatile boolean menu=true;
    volatile long framesPlayed;
    void voice(int i){play(switch(i){case 0->Cue.HEY;case 1->Cue.INTRO;default->Cue.JOKE;});}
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
                case STEP, HEY, INTRO, JOKE -> throw new IllegalArgumentException("Recorded cue");
                case CLICK -> .48*sin(3250*t)*exp(-85*t);
            };
            samples[i]=(float)(v*min(1,i/32.)*min(1,(samples.length-i)/128.));
        }
        return samples;
    }
    static AudioInputStream open(String name,int rate,int channels)throws Exception{
        var in=AudioSystem.getAudioInputStream(new BufferedInputStream(World.asset("audio/"+name+".wav")));
        if(!in.getFormat().matches(new AudioFormat(rate,16,channels,true,false))){
            in.close();throw new IOException("Unexpected WAV format: "+name);
        }
        return in;
    }
    static int pcm(byte[] a,int i){return (a[i]&255)|(a[i+1]<<8);}
    static float[] clip(String name){
        try(var in=open(name,RATE,1)){
            byte[] bytes=in.readAllBytes();
            float[] sample=new float[bytes.length/2];
            for(int i=0;i<sample.length;i++)sample[i]=pcm(bytes,2*i)/32768f;
            return sample;
        }catch(Exception e){
            System.err.println("Skipping "+name+" ("+e+")");
            return new float[0];
        }
    }
    // Resample once at load so dialogue, footsteps and the stereo WAV share one output.
    static float[] convert(float[] sample){
        float[] out=new float[(int)(sample.length*(double)OUTPUT/RATE)];
        for(int i=0;i<out.length;i++){
            double p=i*(double)RATE/OUTPUT;
            int j=(int)p;
            out[i]=sample[j]+(float)(p-j)*(sample[min(j+1,sample.length-1)]-sample[j]);
        }
        return out;
    }
    static final class Music implements Closeable {
        AudioInputStream in;
        long position;
        float gain;
        boolean failed=Sound.class.getResource("/audio/menu.wav")==null;
        void render(byte[] bytes,boolean play){
            Arrays.fill(bytes,(byte)0);
            if(failed||!play&&gain==0)return;
            try{
                if(in==null){in=open("menu",OUTPUT,2);position=0;}
                int size=in.readNBytes(bytes,0,bytes.length);
                for(int i=0;i<size;i+=4,position++){
                    gain=play?min(MUSIC_GAIN,gain+MUSIC_GAIN/OUTPUT):max(0,gain-MUSIC_GAIN/(OUTPUT*.48f));
                    double scale=gain*min(1.,min(position,in.getFrameLength()-position)/(OUTPUT*.12));
                    for(int j=i;j<i+4;j+=2){
                        int v=(int)(pcm(bytes,j)*scale);
                        bytes[j]=(byte)v;bytes[j+1]=(byte)(v>>8);
                    }
                }
                if(position>=in.getFrameLength()||gain==0)close();
            }catch(Exception e){failed=true;System.err.println("Menu music unavailable: "+e);}
        }
        public void close()throws IOException{if(in!=null)in.close();in=null;}
    }
    private void mix(){
        var format=new AudioFormat(OUTPUT,16,2,true,false);
        try(SourceDataLine line=AudioSystem.getSourceDataLine(format);Music music=new Music()){
            line.open(format,8192);
            var sounds=new EnumMap<Cue,float[]>(Cue.class);
            for(var c:Cue.values())if(c!=Cue.STEP)sounds.put(c,convert(switch(c){
                case HEY -> clip("travylew0");
                case INTRO -> clip("travylew1");
                case JOKE -> clip("travylew2");
                default -> synth(c);
            }));
            float[][] steps=new float[6][];
            for(int i=0;i<steps.length;i++)steps[i]=convert(clip("walk"+i));
            var rng=new Random();
            float[] ring=new float[1<<18];
            byte[] bytes=new byte[1024];
            int head=0,step=0;
            line.start();
            boolean wasEnabled=enabled;
            while(true){
                if(wasEnabled&&!enabled)Arrays.fill(ring,0);
                wasEnabled=enabled;
                for(Cue c;(c=queue.poll())!=null;){
                    if(c==Cue.STEP)step=(step+1+rng.nextInt(steps.length-1))%steps.length;
                    float[] sample=c==Cue.STEP?steps[step]:sounds.get(c);
                    for(int i=0;i<sample.length;i++)ring[(head+i)&(ring.length-1)]+=sample[i];
                }
                music.render(bytes,enabled&&menu);
                for(int i=0;i<bytes.length;i+=4){
                    for(int j=i;j<i+4;j+=2){
                        int s=enabled?clamp(pcm(bytes,j)+(int)(ring[head]*9700),-32767,32767):0;
                        bytes[j]=(byte)s;bytes[j+1]=(byte)(s>>8);
                    }
                    ring[head]=0;head=(head+1)&(ring.length-1);
                }
                line.write(bytes,0,bytes.length);
                framesPlayed=line.getLongFramePosition();
            }
        }catch(IOException|LineUnavailableException|IllegalArgumentException|SecurityException e){
            enabled=false;
            System.err.println("Audio unavailable. Continuing silently. "+e);
        }
    }
}
