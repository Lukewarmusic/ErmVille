import java.nio.file.*;
import java.util.*;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;
import static java.lang.Math.*;

/** Standalone hardware check. Never opens a player's save or writes player data. */
public final class PcCheck {
    static final StringBuilder report = new StringBuilder();
    static void log(String message) {
        System.out.println(message);
        report.append(message).append(System.lineSeparator());
    }
    public static void main(String[] args) throws Exception {
        boolean travel=Arrays.asList(args).contains("--travel");
        boolean stress=Arrays.asList(args).contains("--stress");
        boolean smoke = Arrays.asList(args).contains("--smoke");
        Files.createDirectories(Path.of("build"));
        Path out = Path.of("build",smoke?"smoke.txt":travel?"exploration.txt":stress?"stress.txt":"pc-check.txt");
        log(smoke?"Graphics validation only":ErmVille.TITLE+" desktop benchmark");
        log(System.getProperty("os.name")+" "+System.getProperty("os.arch")+" / Java "+Runtime.version());
        long window=0;
        try {
            Checks.main(new String[0]);
            log("Gameplay checks passed");
            GLFWErrorCallback.createPrint(System.err).set();
            ErmVille.initGraphics(smoke);
            int width=480,height=270;
            if(!smoke){
                var mode=Objects.requireNonNull(glfwGetVideoMode(glfwGetPrimaryMonitor()));
                log("Desktop "+mode.width()+" x "+mode.height()+" at "+mode.refreshRate()+" Hz");
                int unit=min(160,min(mode.width()/16,mode.height()/9));
                width=16*unit;height=9*unit;
                glfwWindowHint(GLFW_DECORATED,GLFW_FALSE);
            }
            window=glfwCreateWindow(width,height,ErmVille.TITLE+" hardware test - Esc to stop",0,0);
            if(window==0)throw new IllegalStateException("Requires OpenGL 3.3");
            if(!smoke)glfwSetWindowPos(window,0,0);
            glfwMakeContextCurrent(window);glfwSwapInterval(0);GL.createCapabilities();
            log("Renderer "+glGetString(GL_VENDOR)+" / "+glGetString(GL_RENDERER));
            log("OpenGL "+glGetString(GL_VERSION));
            var game=new ErmVille(window);
            log("Output "+game.ww+" x "+game.wh+" / requested VSync off / synchronized GPU completion");
            game.screen(Hud.PLAY);game.ui.debug=true;
            if(travel)game.ui.profile.distance=96;
            log("View distance "+game.ui.profile.distance+" blocks");
            if(travel)log("Exploration / seeded diagonal flight over generated terrain / 13 blocks per second");
            if(stress)log("Stress scene / 120 degree FOV / third person / creatures, drops and lamps");
            for(int pass=0;pass<2;pass++){
                if(pass==1)game.renderer.cycle();
                var r=game.renderer;
                var w=game.world=travel?new World(true,2269051):new World(false);
                if(travel){
                    w.y=61;w.yaw=-.84;w.pitch=-.76;w.frontier.prefetch();
                    w.message("Terrain flight");game.ui.profile.third=true;
                }
                w.wildlife(.01);
                if(stress){
                    game.ui.profile.third=true;game.ui.profile.fov=120;
                    for(int slot=0;slot<4;slot++){w.armor.owned[slot]=7;w.armor.worn[slot]=1;}
                    w.add(World.HAMMER,1);w.equip(World.HAMMER);
                    w.entities.add(new World.Entity(World.ZOMBIE,63,26,74));
                    w.entities.add(new World.Entity(World.GHOST,66,26.5,73));
                    for(int j=0;j<8;j++){
                        w.entities.add(new World.Entity(5+j%4,59+j,26,72-j%2));
                        w.set(59+j,26,70,j%2==0?24:37);
                    }
                    for(int j=0;j<42;j++)w.drop(1+j%10,1,58+j%12,26.25,73+j/12);
                }
                w.message(r.mode()+" graphics     Hardware test     Esc to stop");
                var samples=new ArrayList<Double>();
                double start=glfwGetTime(),last=start,interval=0;
                int count=0,shifts=0;
                double previousTime=0,slowestShift=0;
                for(int i=0;;i++){
                    glfwPollEvents();
                    if(glfwWindowShouldClose(window)||game.key(GLFW_KEY_ESCAPE)){
                        log("Stopped early");return;
                    }
                    double t=smoke?i*.3:glfwGetTime()-start;
                    long ox=w.frontier.ox,oz=w.frontier.oz;
                    if(travel){
                        double elapsed=smoke?1.1:Math.min(.25,t-previousTime);
                        int steps=Math.max(1,(int)Math.ceil(elapsed*100));
                        for(int k=0;k<steps;k++)w.move(elapsed/steps,0,1,false,false,true);
                    }else{
                        w.yaw=-.68+.98*cos(t*1.15);w.pitch=-.16+.12*sin(t*1.15);
                    }
                    if(stress){w.stride=t*9;w.gait=1;w.hour=8+14*t/20;}
                    w.travylew.tick(w,game.audio,min(.1,max(0,t-previousTime)));
                    previousTime=t;
                    game.target=w.aim();
                    game.draw(t);
                    glfwSwapBuffers(window);glFinish();
                    if(glGetError()!=GL_NO_ERROR)throw new IllegalStateException("OpenGL draw failed");
                    double now=glfwGetTime(),dt=now-last;last=now;
                    if(ox!=w.frontier.ox||oz!=w.frontier.oz){
                        shifts++;slowestShift=Math.max(slowestShift,dt*1000);
                    }
                    if(!smoke){
                        interval+=dt;count++;
                        if(interval>=1){
                            game.fps=(int)round(count/interval);r.adjust(interval/count);
                            interval=0;count=0;
                        }
                    }
                    if(!smoke&&t>=5)samples.add(dt*1000);
                    if(smoke?i>=2:t>=20)break;
                }
                if(travel){
                    log(r.mode()+" window shifts "+shifts+" / end X "+w.worldX()+" Z "+w.worldZ());
                    if(!smoke)log(String.format(Locale.ROOT,"Slowest frame during a shift %.2f ms",slowestShift));
                }
                if(smoke){log(r.mode()+" draw passed");continue;}
                samples.sort(null);
                double mean=samples.stream().mapToDouble(x->x).average().orElseThrow();
                double p99=samples.get((int)ceil(.99*samples.size())-1);
                double within=100.0*samples.stream().filter(x->x<=1000./60).count()/samples.size();
                log(String.format(Locale.ROOT,"%s | %.1f avg FPS | %.2f ms p99 | %.1f%% within 16.67 ms | final internal %dx%d Q%d | %d samples",
                    r.mode(),1000/mean,p99,within,r.rw,r.rh,r.quality,samples.size()));
            }
            log("Completed");
        } catch(Exception|LinkageError failure) {
            log("Test failed: "+failure);
            throw failure;
        } finally {
            Files.writeString(out,report);
            if(window!=0){Callbacks.glfwFreeCallbacks(window);glfwDestroyWindow(window);}
            glfwTerminate();
            var callback=glfwSetErrorCallback(null);
            if(callback!=null)callback.free();
        }
    }
}
