import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;
import static java.lang.Math.*;

public final class ErmVille {
    final long window;
    final Renderer renderer;
    final Hud ui;
    World world;
    World.Hit target;
    double progress,lastX,lastY,placeDelay,swing;
    boolean looking,mining,using;
    int fps,ww,wh;
    int[] width={0},height={0},winWidth={1},winHeight={1};
    int pending=-1;
    final Path saves=Path.of(System.getProperty("user.home"),".ermville");
    Path active;
    ErmVille(long win)throws Exception{
        window=win;
        renderer=new Renderer();ui=new Hud();
        world=new World(false);world.wildlife(.01);
        dimensions();
        glfwSetCursorPosCallback(win,(handle,x,y)->{
            if(ui.screen==Hud.PLAY){
                if(looking){
                    world.yaw-=(x-lastX)*.0027;
                    world.pitch=clamp(world.pitch-(y-lastY)*.0027,-1.56,1.56);
                }
                looking=true;lastX=x;lastY=y;
            }else{
                ui.mx=(int)(x*logicalWidth()/max(1,winWidth[0]));
                ui.my=(int)(y*720/max(1,winHeight[0]));
            }
        });
        glfwSetMouseButtonCallback(win,(handle,button,state,mods)->{
            if(ui.screen==Hud.PLAY){
                if(button==GLFW_MOUSE_BUTTON_LEFT)mining=state==GLFW_PRESS;
                if(button==GLFW_MOUSE_BUTTON_RIGHT){using=state==GLFW_PRESS;placeDelay=0;}
            }else if(button==GLFW_MOUSE_BUTTON_LEFT&&state==GLFW_PRESS)pending=ui.action();
        });
        glfwSetScrollCallback(win,(handle,x,y)->{
            int d=(int)signum(y);
            if(ui.screen==Hud.PLAY)select((world.slot+7-d)%7);
            else if(ui.screen==Hud.BAG)scroll(-d);
        });
        glfwSetKeyCallback(win,(handle,key,code,state,mods)->{if(state==GLFW_PRESS)keyDown(key);});
        glfwSetWindowFocusCallback(win,(handle,focus)->{
            if(!focus&&ui.screen==Hud.PLAY)screen(Hud.PAUSE);
        });
    }
    void dimensions(){
        glfwGetFramebufferSize(window,width,height);ww=width[0];wh=height[0];
        glfwGetWindowSize(window,winWidth,winHeight);
    }
    int logicalWidth(){return max(960,(int)round(720.*ww/max(1,wh)));}
    void select(int i){world.slot=i;progress=0;world.message(ui.names[world.item()]);}
    void scroll(int d){ui.scroll=clamp(ui.scroll+d,0,World.RECIPES.length-8);}
    void screen(int mode){
        ui.screen=mode;ui.scroll=0;
        mining=using=looking=false;target=null;progress=0;
        glfwSetInputMode(window,GLFW_CURSOR,mode==Hud.PLAY?GLFW_CURSOR_DISABLED:GLFW_CURSOR_NORMAL);
    }
    void keyDown(int k){
        if(k==GLFW_KEY_F4){renderer.cycle();world.message("Graphics   "+renderer.mode());}
        if(k==GLFW_KEY_F3)ui.debug=!ui.debug;
        if(ui.screen==Hud.TITLE){
            if(k==GLFW_KEY_1||k==GLFW_KEY_ENTER)pending=Hud.SURVIVAL;
            if(k==GLFW_KEY_2)pending=Hud.CREATIVE;
            if(k==GLFW_KEY_ESCAPE)pending=Hud.QUIT;
            return;
        }
        if(k==GLFW_KEY_ESCAPE){screen(ui.screen==Hud.PLAY?Hud.PAUSE:Hud.PLAY);return;}
        if(k==GLFW_KEY_M){pending=Hud.SWITCH;return;}
        if(ui.screen==Hud.PAUSE)return;
        if(k==GLFW_KEY_E){screen(ui.screen==Hud.BAG?Hud.PLAY:Hud.BAG);return;}
        if(k>=GLFW_KEY_1&&k<=GLFW_KEY_7)select(k-GLFW_KEY_1);
        if(k==GLFW_KEY_G&&world.creative){world.fly=!world.fly;world.vy=0;}
        if(k==GLFW_KEY_HOME&&world.creative)world.home();
        if(ui.screen==Hud.BAG){
            if(k==GLFW_KEY_DOWN)scroll(1);
            if(k==GLFW_KEY_UP)scroll(-1);
        }
    }
    void action(int a)throws IOException{
        switch(a){
            case Hud.SURVIVAL,Hud.CREATIVE -> {
                boolean creative=a==Hud.CREATIVE;
                Path path=saves.resolve(creative?"creative.evm":"survival.evm");
                world=World.load(path,creative);active=path;
                screen(Hud.PLAY);
                world.message(creative?"E   Blocks     G   Flight     Space / Shift   Up / Down":"Hold left to break a log     E   Craft     Right click   Place");
                world.notice=6;
            }
            case Hud.QUIT -> glfwSetWindowShouldClose(window,true);
            case Hud.SWITCH -> {
                world.save(active);active=null;
                world=new World(false);world.wildlife(.01);screen(Hud.TITLE);
            }
            case Hud.RESUME -> screen(Hud.PLAY);
            case Hud.QUALITY -> renderer.cycle();
            case Hud.HOME -> {world.home();screen(Hud.PLAY);}
            case Hud.PEACE -> world.peaceful=!world.peaceful;
            case Hud.BACK -> scroll(-1);
            case Hud.NEXT -> scroll(1);
            default -> {
                if(a>=Hud.CRAFT){
                    int[] r=World.RECIPES[a-Hud.CRAFT];
                    if(world.craft(r))world.message("Made "+ui.names[r[0]]);
                }else if(a>=Hud.EQUIP){
                    world.equip(a-Hud.EQUIP);select(world.slot);screen(Hud.PLAY);
                }
            }
        }
    }
    boolean key(int k){return glfwGetKey(window,k)==GLFW_PRESS;}
    int axis(int pos,int neg){return (key(pos)?1:0)-(key(neg)?1:0);}
    void tick(double dt){
        var w=world;
        int right=axis(GLFW_KEY_D,GLFW_KEY_A),ahead=axis(GLFW_KEY_W,GLFW_KEY_S);
        boolean up=key(GLFW_KEY_SPACE),down=key(GLFW_KEY_LEFT_SHIFT),run=key(GLFW_KEY_LEFT_CONTROL);
        int n=max(1,(int)ceil(dt*100));
        for(int i=0;i<n;i++){
            w.move(dt/n,right,ahead,up,down,run);w.wildlife(dt/n);w.hour+=dt/(42*n);
        }
        swing-=dt;placeDelay-=dt;
        World.Hit h=w.aim();
        if(target==null||h==null||h.a()!=target.a()||h.b()!=target.b()||h.c()!=target.c())progress=0;
        target=h;
        if(using&&placeDelay<=0&&h!=null){
            if(!w.creative&&(h.id()==16||h.id()==55)&&!down){
                screen(Hud.BAG);ui.scroll=h.id()==55?11:4;return;
            }
            if(w.place(h)){swing=.11;progress=0;}
            placeDelay=.185;
        }
        if(!mining||using){progress=0;return;}
        if(w.fight(h)){swing=w.attack-.19;progress=0;return;}
        if(h==null)return;
        String reason=w.requirement(h.id());
        if(!reason.isEmpty()){w.message(reason);progress=0;return;}
        progress+=dt/w.duration(h.id());
        if(progress>=1){
            if(w.mine(h)){swing=.09;if(!w.creative)w.message("+1 "+ui.names[h.id()==39?48:h.id()]);}
            progress=0;
        }
    }
    void draw(double time){
        var hud=ui.draw(world,renderer,logicalWidth(),fps,progress,swing>0);
        renderer.render(world,ww,wh,time,target,progress,hud);
    }
    void loop()throws Exception{
        double last=glfwGetTime(),since=last,saved=last;
        int frames=0;
        while(!glfwWindowShouldClose(window)){
            glfwPollEvents();dimensions();
            if(pending!=-1){int a=pending;pending=-1;action(a);}
            if(ww<1||wh<1||glfwGetWindowAttrib(window,GLFW_ICONIFIED)!=0){glfwWaitEventsTimeout(.25);continue;}
            double now=glfwGetTime(),dt=min(.1,now-last);last=now;
            if(ui.screen==Hud.PLAY)tick(dt);
            if(active!=null&&now-saved>20){world.save(active);saved=now;}
            draw(now);glfwSwapBuffers(window);
            frames++;
            if(now-since>=1){
                fps=(int)round(frames/(now-since));
                if(ui.screen==Hud.PLAY)renderer.adjust((now-since)/frames);
                since=now;frames=0;
            }
        }
        if(active!=null)world.save(active);
    }
    void test(Path dir)throws Exception{
        Files.createDirectories(dir);renderer.scale=1;
        for(String s:List.of("title","survival","backpack","creative","night")){
            if(s.equals("survival"))screen(Hud.PLAY);
            if(s.equals("backpack"))screen(Hud.BAG);
            if(s.equals("creative"))world=new World(true);
            if(s.equals("night")){
                screen(Hud.PLAY);world.hour=22;world.set(62,26,76,24);
                world.wildlife(.01);
            }
            draw(2);Renderer.snapshot(ww,wh,dir.resolve(s+".png"));
            if(glGetError()!=GL_NO_ERROR)throw new IllegalStateException("Render failed in "+s);
        }
        System.out.println("Graphics checks passed");
    }
    public static void main(String[] args)throws Exception{
        System.setProperty("java.awt.headless","true");
        boolean test=args.length>0&&args[0].equals("--test");
        if(args.length>0&&args[0].equals("--check")){Checks.main(new String[0]);return;}
        GLFWErrorCallback.createPrint(System.err).set();
        if(test)glfwInitHint(GLFW_PLATFORM,GLFW_PLATFORM_NULL);
        if(!glfwInit())throw new IllegalStateException("Cannot start GLFW");
        long win=0;
        try{
            if(test)glfwWindowHint(GLFW_CONTEXT_CREATION_API,GLFW_EGL_CONTEXT_API);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            win=glfwCreateWindow(test?960:1280,test?540:720,"ErmVille",0,0);
            if(win==0)throw new IllegalStateException("ErmVille requires OpenGL 3.3");
            glfwSetWindowSizeLimits(win,800,450,GLFW_DONT_CARE,GLFW_DONT_CARE);
            glfwSetWindowAspectRatio(win,16,9);
            glfwMakeContextCurrent(win);glfwSwapInterval(1);GL.createCapabilities();
            System.out.println("ErmVille on "+glGetString(GL_RENDERER));
            var game=new ErmVille(win);
            if(test)game.test(Path.of("build","screens"));else game.loop();
        }finally{
            if(win!=0){Callbacks.glfwFreeCallbacks(win);glfwDestroyWindow(win);}
            glfwTerminate();glfwSetErrorCallback(null).free();
        }
    }
}
