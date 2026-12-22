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
        boolean smoke = Arrays.asList(args).contains("--smoke");
        Files.createDirectories(Path.of("build"));
        Path out = Path.of("build",smoke?"smoke.txt":"pc-check.txt");
        log(smoke?"Headless validation only":"ErmVille desktop benchmark");
        log(System.getProperty("os.name")+" "+System.getProperty("os.arch")+" / Java "+Runtime.version());
        long window=0;
        try {
            Checks.main(new String[0]);
            log("Gameplay checks passed");
            GLFWErrorCallback.createPrint(System.err).set();
            if(smoke)glfwInitHint(GLFW_PLATFORM,GLFW_PLATFORM_NULL);
            if(!glfwInit())throw new IllegalStateException("Cannot start GLFW");
            if(smoke)glfwWindowHint(GLFW_CONTEXT_CREATION_API,GLFW_EGL_CONTEXT_API);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            int width=480,height=270;
            if(!smoke){
                var mode=Objects.requireNonNull(glfwGetVideoMode(glfwGetPrimaryMonitor()));
                log("Desktop "+mode.width()+" x "+mode.height()+" at "+mode.refreshRate()+" Hz");
                int unit=min(160,min(mode.width()/16,mode.height()/9));
                width=16*unit;height=9*unit;
                glfwWindowHint(GLFW_DECORATED,GLFW_FALSE);
            }
            window=glfwCreateWindow(width,height,"ErmVille hardware test - Esc to stop",0,0);
            if(window==0)throw new IllegalStateException("Requires OpenGL 3.3");
            if(!smoke)glfwSetWindowPos(window,0,0);
            glfwMakeContextCurrent(window);glfwSwapInterval(0);GL.createCapabilities();
            log("Renderer "+glGetString(GL_VENDOR)+" / "+glGetString(GL_RENDERER));
            log("OpenGL "+glGetString(GL_VERSION));
            var game=new ErmVille(window);
            log("Output "+game.ww+" x "+game.wh+" / requested VSync off / synchronized GPU completion");
            game.screen(Hud.PLAY);game.ui.debug=true;
            for(int pass=0;pass<2;pass++){
                if(pass==1)game.renderer.cycle();
                var r=game.renderer;
                var w=game.world=new World(false);
                w.wildlife(.01);
                w.message(r.mode()+" graphics     Hardware test     Esc to stop");
                var samples=new ArrayList<Double>();
                double start=glfwGetTime(),last=start,interval=0;
                int count=0;
                for(int i=0;;i++){
                    glfwPollEvents();
                    if(glfwWindowShouldClose(window)||game.key(GLFW_KEY_ESCAPE)){
                        log("Stopped early");return;
                    }
                    double t=smoke?i*.3:glfwGetTime()-start;
                    w.yaw=-.68+.98*cos(t*1.15);w.pitch=-.16+.12*sin(t*1.15);
                    game.target=w.aim();
                    game.draw(t);
                    glfwSwapBuffers(window);glFinish();
                    if(glGetError()!=GL_NO_ERROR)throw new IllegalStateException("OpenGL draw failed");
                    double now=glfwGetTime(),dt=now-last;last=now;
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
