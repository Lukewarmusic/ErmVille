import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.lwjgl.glfw.*;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;
import static java.lang.Math.*;

public final class ErmVille {
    static final String TITLE="ErmVille 3D: Lukewarm Mine and Build Simulator";
    final long window;
    final Renderer renderer;
    final Hud ui;
    final Sound audio=new Sound();
    double walked;
    World world;
    World.Hit target;
    double progress,lastX,lastY,placeDelay,swing;
    boolean looking,mining,using;
    int fps,ww,wh;
    int[] width={0},height={0},winWidth={1},winHeight={1};
    int pending=-1;
    final Path saves=Path.of(System.getProperty("user.home"),".ermville");
    Path active;
    final Path settings=saves.resolve("player.dat");
    Profile previous;
    boolean dragging,dirty,toggleDisplay;
    int dragId;
    int[] oldX={0},oldY={0},oldW={1600},oldH={900};
    void fullscreen(){
        if(glfwGetWindowMonitor(window)==0){
            glfwGetWindowPos(window,oldX,oldY);glfwGetWindowSize(window,oldW,oldH);
            long monitor=glfwGetPrimaryMonitor();var mode=glfwGetVideoMode(monitor);
            if(mode!=null)glfwSetWindowMonitor(window,monitor,0,0,mode.width(),mode.height(),mode.refreshRate());
        }else glfwSetWindowMonitor(window,0,oldX[0],oldY[0],oldW[0],oldH[0],GLFW_DONT_CARE);
        looking=false;
    }
    int afterCreate=-1,returnScreen;
    void openEditor(int next){
        returnScreen=ui.screen;afterCreate=next;previous=ui.profile;
        ui.profile=previous.copy();screen(Hud.CREATE);
    }
    void view(){
        ui.profile.third=!ui.profile.third;dirty=true;
        world.message(ui.profile.third?"Third person":"First person");
    }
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
                if(dragging){ui.slider(dragId);dirty=true;}
            }
        });
        glfwSetMouseButtonCallback(win,(handle,button,state,mods)->{
            if(ui.screen==Hud.PLAY){
                if(button==GLFW_MOUSE_BUTTON_LEFT)mining=state==GLFW_PRESS;
                if(button==GLFW_MOUSE_BUTTON_MIDDLE&&state==GLFW_PRESS&&world.creative){
                    var h=world.aim();
                    if(h!=null&&h.id()<world.inv.length&&world.inv[h.id()]>0){world.equip(h.id());select(world.slot);}
                }
                if(button==GLFW_MOUSE_BUTTON_RIGHT){using=state==GLFW_PRESS;placeDelay=0;}
            }else if(button==GLFW_MOUSE_BUTTON_LEFT){
                dragId=ui.action();
                dragging=state==GLFW_PRESS&&(dragId==Hud.FOV||dragId==Hud.DISTANCE);
                if(dragging){ui.slider(dragId);dirty=true;}
                else if(state==GLFW_PRESS)pending=ui.action();
            }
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
    void scroll(int d){
        for(int j=1;j<=World.RECIPES.length;j++){
            int i=Math.floorMod(ui.recipe+d*j,World.RECIPES.length);
            if(!ui.ready||world.can(World.RECIPES[i])){ui.recipe=i;break;}
        }
    }
    void screen(int mode){
        audio.menu=mode==Hud.TITLE||mode==Hud.NEW_WORLD||mode==Hud.CREATE&&(returnScreen==Hud.TITLE||returnScreen==Hud.NEW_WORLD);
        ui.screen=mode;ui.recipe=0;ui.gear=ui.ready=dragging=false;ui.buttons.clear();ui.lastHash=-1;
        mining=using=looking=false;target=null;progress=0;
        glfwSetInputMode(window,GLFW_CURSOR,mode==Hud.PLAY?GLFW_CURSOR_DISABLED:GLFW_CURSOR_NORMAL);
    }
    int tour;
    boolean advanceTour;
    void nextStop()throws IOException{
        tour=tour%4+1;ui.tour=true;
        if(tour==4){
            world=World.training();
            world.entities.removeIf(m->m.kind!=World.GHOST);
            var ghost=world.entities.getFirst();
            ghost.x=world.x;ghost.z=world.z-4;ghost.stun=4;
            world.yaw=0;world.pitch=-.1;
        }else{
            world=new World(false,2269051);
            var lot=VaultChecks.visit(world,tour);
            world.z+=18;world.hour=10;world.peaceful=true;
            world.pitch=.135;
        }
        screen(Hud.PLAY);
        world.message((tour==4?"Ghost practice":Sites.names[tour])+"    F8   Next stop     M   Leave tour");
        world.notice=9;
    }
    void keyDown(int k){
        if(k==GLFW_KEY_O&&(ui.screen==Hud.PLAY||ui.screen==Hud.PAUSE)
                &&!world.creative&&!world.training&&tour==0){toggleObjectives();return;}
        if(k==GLFW_KEY_F8&&tour!=0&&ui.screen==Hud.PLAY){advanceTour=true;return;}
        if(k==GLFW_KEY_F6){world.message(audio.toggle()?"Sound on":"Sound off");return;}
        if(k==GLFW_KEY_F11){toggleDisplay=true;return;}
        if(ui.screen==Hud.CREATE){
            if(k==GLFW_KEY_ESCAPE)pending=Hud.CANCEL;
            if(k==GLFW_KEY_ENTER)pending=Hud.ACCEPT;
            return;
        }
        if(ui.screen==Hud.NEW_WORLD){
            if(k==GLFW_KEY_ESCAPE)pending=Hud.BACK;
            return;
        }
        if(k==GLFW_KEY_F5&&ui.screen!=Hud.TITLE)view();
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
        if(k==GLFW_KEY_T&&ui.screen==Hud.PLAY){world.travylew.talk(audio);return;}
        if(k==GLFW_KEY_F7&&ui.screen==Hud.PLAY)world.vault.locate(world);
        if(k==GLFW_KEY_R&&ui.screen==Hud.PLAY){
            world.ride.toggle(world);using=mining=false;target=null;progress=0;
        }
        if(k==GLFW_KEY_G&&world.creative&&world.ride.id==0){world.fly=!world.fly;world.vy=0;}
        if(k==GLFW_KEY_HOME&&world.creative)world.home();
        if(ui.screen==Hud.BAG){
            if(k==GLFW_KEY_DOWN)scroll(1);
            if(k==GLFW_KEY_UP)scroll(-1);
        }
    }
    void toggleObjectives(){
        ui.profile.objectives=!ui.profile.objectives;dirty=true;
        if(ui.screen==Hud.PLAY&&!ui.profile.objectives)world.message("Objectives hidden    O to show");
    }
    static World freshWorld(Path path,boolean creative)throws IOException{
        World fresh=new World(creative);
        if(Files.exists(path)){
            Path dir=Files.createDirectories(path.resolveSibling("backups"));
            Files.copy(path,dir.resolve((creative?"creative-":"survival-")+System.currentTimeMillis()+".evm"));
        }
        fresh.save(path);
        return fresh;
    }
    void action(int a)throws IOException{
        if(a>=0&&a!=Hud.MAKE)audio.play(Sound.Cue.CLICK);
        switch(a){
            case Hud.PRACTICE -> {world=World.training();active=null;screen(Hud.PLAY);}
            case Hud.OBJECTIVES -> toggleObjectives();
            case Hud.GEAR -> ui.gear=!ui.gear;
            case Hud.NEW -> {ui.saveFailed=false;screen(Hud.NEW_WORLD);}
            case Hud.BACK -> screen(Hud.TITLE);
            case Hud.SURVIVAL,Hud.CREATIVE,Hud.FRESH_SURVIVAL,Hud.FRESH_CREATIVE -> {
                if(!ui.profile.created){openEditor(a);return;}
                boolean creative=a==Hud.CREATIVE||a==Hud.FRESH_CREATIVE;
                Path path=saves.resolve(creative?"creative.evm":"survival.evm");
                if(a==Hud.FRESH_SURVIVAL||a==Hud.FRESH_CREATIVE){
                    try{world=freshWorld(path,creative);}
                    catch(IOException e){ui.saveFailed=true;ui.lastHash=-1;System.err.println(e);return;}
                }else world=World.load(path,creative);
                active=path;
                world.encounter(java.util.concurrent.ThreadLocalRandom.current().nextInt(100));
                screen(Hud.PLAY);
                world.frontier.prefetch();
                world.message(creative?"E   Blocks     G   Flight     Space / Shift   Up / Down":"Hold left to break a log     E   Craft     Right click   Place");
                world.notice=6;
            }
            case Hud.QUIT -> glfwSetWindowShouldClose(window,true);
            case Hud.SWITCH -> {
                tour=0;advanceTour=false;ui.tour=false;
                if(active!=null)world.save(active);active=null;
                world=new World(false);world.wildlife(.01);screen(Hud.TITLE);
            }
            case Hud.RESUME -> screen(Hud.PLAY);
            case Hud.QUALITY -> renderer.cycle();
            case Hud.HOME -> {world.home();screen(Hud.PLAY);}
            case Hud.PEACE -> world.peaceful=!world.peaceful;
            case Hud.EDIT -> openEditor(-1);
            case Hud.CANCEL -> {ui.profile=previous;screen(returnScreen);}
            case Hud.ACCEPT -> {
                ui.profile.created=true;dirty=true;screen(returnScreen);
                if(afterCreate!=-1)action(afterCreate);
            }
            case Hud.HAIR -> ui.profile.style=(ui.profile.style+1)%Profile.STYLES.length;
            case Hud.VIEW -> view();
            case Hud.FILTER -> {ui.ready=!ui.ready;if(ui.ready&&!world.can(World.RECIPES[ui.recipe]))scroll(1);}
            case Hud.MAKE -> {
                int[] r=World.RECIPES[ui.recipe];
                if(world.craft(r)){
                    audio.play(Sound.Cue.CRAFT);
                    if(Armor.piece(r[0]))ui.gear=true;
                    else world.message("Made "+ui.names[r[0]]);
                }
                if(ui.ready&&!world.can(r))scroll(1);
            }
            default -> {
                if(a>=Hud.PERK&&a<Hud.PERK+12){
                    int n=a-Hud.PERK;world.armor.toggle(n/3,1+n%3);
                    world.notice=0;
                }else if(a>=Hud.SWATCH){
                    int k=a-Hud.SWATCH;ui.profile.palette[k/10]=k%10;
                }else if(a>=Hud.CRAFT)ui.recipe=a-Hud.CRAFT;
                else if(a>=Hud.EQUIP){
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
        boolean up=key(GLFW_KEY_SPACE),shift=key(GLFW_KEY_LEFT_SHIFT)||key(GLFW_KEY_RIGHT_SHIFT);
        boolean ctrl=key(GLFW_KEY_LEFT_CONTROL)||key(GLFW_KEY_RIGHT_CONTROL);
        boolean down=w.fly?shift:ctrl,run=w.fly?ctrl:shift;
        double oldX=w.x,oldZ=w.z;int oldHP=w.hp;
        long oldOriginX=w.frontier.ox,oldOriginZ=w.frontier.oz;
        int n=max(1,(int)ceil(dt*100));
        for(int i=0;i<n;i++){
            w.move(dt/n,right,ahead,up,down,run);w.wildlife(dt/n);w.hour+=dt/(42*n);
        }
        if(w.frontier.ox!=oldOriginX||w.frontier.oz!=oldOriginZ){
            if(target!=null){
                int sx=(int)(oldOriginX-w.frontier.ox),sz=(int)(oldOriginZ-w.frontier.oz);
                target=new World.Hit(target.a()+sx,target.b(),target.c()+sz,target.id(),
                                     target.nx()+sx,target.ny(),target.nz()+sz,target.d());
            }
            oldX+=oldOriginX-w.frontier.ox;oldZ+=oldOriginZ-w.frontier.oz;
        }
        if(tour==0)w.travylew.tick(w,audio,dt);
        if(w.hp<oldHP)audio.play(Sound.Cue.HIT);
        if(w.grounded&&!w.fly&&w.ride.id==0){
            walked+=hypot(w.x-oldX,w.z-oldZ);
            if(walked>1.48){if(!w.wet(w.x,w.y+.1,w.z))audio.play(Sound.Cue.STEP);walked=0;}
        }
        if(w.picked!=0){w.message("+"+w.pickedCount+"  "+ui.names[w.picked]);w.picked=0;}
        swing-=dt;placeDelay-=dt;
        if(w.ride.id!=0){progress=0;target=null;return;}
        World.Hit h=w.aim();
        if(target==null||h==null||h.a()!=target.a()||h.b()!=target.b()||h.c()!=target.c())progress=0;
        target=h;
        if(using&&placeDelay<=0&&w.item()==Vault.TONIC){
            if(w.hp<16){
                w.hp=min(16,w.hp+6);w.add(Vault.TONIC,-1);w.message("Ember tonic   •   Health restored");
                audio.play(Sound.Cue.CRAFT);
            }else w.message("Health full");
            using=false;return;
        }
        if(using&&placeDelay<=0&&h!=null){
            if(Vault.open(w,h)){using=false;audio.play(Sound.Cue.CRAFT);return;}
            if(!w.creative&&(h.id()==16||h.id()==55)&&!down){
                screen(Hud.BAG);ui.recipe=h.id()==55?12:4;return;
            }
            if(w.place(h)){audio.play(Sound.Cue.PLACE);swing=.11;progress=0;}
            placeDelay=.185;
        }
        if(!mining||using){progress=0;return;}
        boolean ready=w.attack<=0;
        if(w.fight(h)){
            if(ready&&w.attack>0){
                audio.play(w.item()==49||w.item()==Vault.ARBALEST||w.item()==World.SLING?Sound.Cue.ARROW:Sound.Cue.HIT);
                swing=.18;
            }
            progress=0;return;
        }
        if(h==null)return;
        String reason=w.requirement(h.id());
        if(!reason.isEmpty()){w.message(reason);progress=0;return;}
        progress+=dt/w.duration(h.id());
        if(progress>=1){
            if(w.mine(h)){audio.breakBlock(h.id());swing=.16;}
            progress=0;
        }
    }
    void draw(double time){
        world.vault.prompt=target==null?"":Vault.label(target.id());
        var hud=ui.draw(world,renderer,logicalWidth(),fps,progress,swing>0);
        renderer.render(world,ww,wh,time,target,progress,hud,ui,swing);
    }
    void loop()throws Exception{
        audio.start();
        ui.profile=Profile.load(settings);
        double last=glfwGetTime(),since=last,saved=last;
        int frames=0;
        while(!glfwWindowShouldClose(window)){
            glfwPollEvents();
            if(advanceTour){advanceTour=false;nextStop();}
            if(toggleDisplay){toggleDisplay=false;fullscreen();}
            dimensions();
            if(pending!=-1){int a=pending;pending=-1;action(a);}
            if(dirty&&!dragging&&ui.screen!=Hud.CREATE){ui.profile.save(settings);dirty=false;}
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
        if(dirty)(ui.screen==Hud.CREATE?previous:ui.profile).save(settings);
        if(active!=null)world.save(active);
    }
    void test(Path dir)throws Exception{
        Files.createDirectories(dir);renderer.scale=1;
        draw(1);Renderer.snapshot(ww,wh,dir.resolve("main-menu.png"));
        action(Hud.NEW);draw(1);Renderer.snapshot(ww,wh,dir.resolve("new-world.png"));
        action(Hud.BACK);
        action(Hud.EDIT);action(Hud.SWATCH+24);action(Hud.HAIR);
        Checks.check(ui.profile.palette[2]==4&&ui.profile.style==2,"change appearance");
        action(Hud.CANCEL);Checks.check(ui.profile.style==1,"cancel appearance");
        ui.cx=640;ui.mx=900;ui.slider();Checks.check(ui.profile.fov==120,"max FOV");
        ui.mx=0;ui.slider();Checks.check(ui.profile.fov==60,"min FOV");
        ui.slider(Hud.DISTANCE);Checks.check(ui.profile.distance==32,"near horizon");
        ui.mx=980;ui.slider(Hud.DISTANCE);Checks.check(ui.profile.distance==96,"far horizon");
        ui.profile.distance=80;
        ui.profile.fov=96;
        for(String s:List.of("title","creator","survival","drops","backpack","third","pause","creative","night","water","animals","echo","underwater","practice","gear","combat","vision","sling","bat","frontier","ridge","farwest","near","panorama","cart","raft")){
            if(s.equals("creator"))screen(Hud.CREATE);
            if(s.equals("survival")){
                screen(Hud.PLAY);draw(1);
                Checks.check(ui.goal!=null,"objective visible");
                keyDown(GLFW_KEY_O);draw(1);
                Checks.check(ui.goal==null,"objective hidden");
                screen(Hud.PAUSE);action(Hud.OBJECTIVES);screen(Hud.PLAY);
                world.notice=0;
            }
            if(s.equals("drops")){
                world.drop(5,1,64.7,26.25,76);world.add(5,3);world.add(15,5);world.add(46,2);
                world.add(28,1);world.equip(28);world.pitch=-.35;
            }
            if(s.equals("third")){screen(Hud.PLAY);ui.profile.third=true;}
            if(s.equals("pause"))screen(Hud.PAUSE);
            if(s.equals("water")){world.hour=9;world.yaw=-.86;world.pitch=-.28;world.y+=2;ui.profile.third=false;}
            if(s.equals("animals")){
                world.home();world.entities.clear();world.pitch=-.24;world.slot=0;
                world.set(66,26,75,0);world.set(67,26,75,0);
                for(int i=0;i<4;i++)world.entities.add(new World.Entity(5+i,61.5+i*2,26,74));
            }
            if(s.equals("backpack"))screen(Hud.BAG);
            if(s.equals("creative")){world=new World(true);screen(Hud.BAG);}
            if(s.equals("night")){
                screen(Hud.PLAY);world.hour=22;world.set(62,26,76,24);
                world.wildlife(.01);
            }
            if(s.equals("echo")){
                world.echo=new World.Entity(9,64.5,26,73);world.pitch=-.07;world.hour=19;
            }
            if(s.equals("underwater")){
                world.echo=null;world.hour=12;
                for(int i=-3;i<=3;i++)for(int j=0;j<=2;j++)for(int k=-3;k<=1;k++)world.set(64+i,26+j,78+k,11);
            }
            if(s.equals("practice")){
                action(Hud.PRACTICE);
                Checks.check(active==null&&world.training,"practice is isolated");
                ui.profile.third=false;world.notice=0;
                world.entities.get(0).z=74.5;world.entities.get(1).z=74;world.entities.get(1).x=65.73;
                world.equip(World.HAMMER);
            }
            if(s.equals("gear")){
                screen(Hud.BAG);world.rolls.setSeed(57);
                for(int i=24;i<28;i++){
                    action(Hud.CRAFT+i);action(Hud.MAKE);
                }
                Checks.check(world.armor.protection()==40&&ui.gear,"equip by crafting");
                ui.mx=ui.my=0;
            }
            if(s.equals("combat")){
                screen(Hud.PLAY);ui.profile.third=true;world.notice=0;
                world.armor.worn[0]=0;
            }
            if(s.equals("vision")){
                world.armor.worn[0]=1;world.armor.owned[0]|=1;world.armor.revision++;
            }
            if(s.equals("sling")){ui.profile.third=false;world.equip(World.SLING);}
            if(s.equals("bat"))world.equip(World.BAT);
            if(s.equals("frontier")||s.equals("ridge")||s.equals("farwest")){
                world=new World(true,2269051);
                int i=s.equals("frontier")?1:s.equals("ridge")?3:-5;
                world.frontier.shift(world,i*128,48*i);
                world.x=64.5;world.z=64.5;world.y=45;world.pitch=-.52;world.yaw=.52;
                ui.debug=true;ui.profile.third=false;
                screen(Hud.PLAY);
            }
            if(s.equals("near")||s.equals("panorama")){
                world.slot=0;world.pitch=-.32;ui.debug=false;
                ui.profile.distance=s.equals("near")?32:96;
            }
            if(s.equals("cart")||s.equals("raft")){
                boolean raft=s.equals("raft");
                world=new World(true,2269051);world.hour=10;world.pitch=-.32;world.yaw=-.52;
                if(raft){
                    double best=0;
                    for(int a=40;a<=85;a++)for(int c=40;c<=85;c++){
                        for(int b=18;b<29;b++)if(world.get(a,b,c)==11&&world.get(a,b+1,c)==0){
                            int r=1;
                            while(r<20&&world.get(a+r,b,c)==11&&world.get(a-r,b,c)==11&&
                                 world.get(a,b,c+r)==11&&world.get(a,b,c-r)==11)r++;
                            if(r>best){best=r;world.x=a+.5;world.z=c+.5;world.y=b+1;}
                        }
                    }
                }
                int id=raft?World.RAFT:World.CART;
                action(Hud.EQUIP+id);keyDown(GLFW_KEY_R);
                Checks.check(world.ride.id==id,"ride "+s+" "+world.note);
            }
            draw(2);Renderer.snapshot(ww,wh,dir.resolve(s+".png"));
            if(glGetError()!=GL_NO_ERROR)throw new IllegalStateException("Render failed in "+s);
            if(s.equals("backpack")){
                action(Hud.FILTER);action(Hud.CRAFT);action(Hud.MAKE);
                Checks.check(world.inv[5]==2&&world.inv[15]==9,"craft selection");
            }
        }
        world=new World(false,2269051);
        screen(Hud.PLAY);ui.profile.third=false;ui.profile.objectives=false;
        var actor=world.travylew;
        actor.tick(world,audio,.01);
        Checks.check(actor.present,"meadow resident");
        System.out.println("TRAVYLEW mesh: "+renderer.portrait.count/3+" triangles");
        for(String name:List.of("travylew","portrait","profile","meadow","talk")){
            world.x=actor.x(world);world.z=actor.z(world)+(name.equals("travylew")?3.40:.68);
            world.pitch=name.equals("travylew")?-.201:.051;world.y=actor.y;
            actor.yaw=name.equals("profile")?-.88:0;
            if(name.equals("meadow")){world.home();actor.yaw=-.38;}
            if(name.equals("talk")){
                world.z=actor.z(world)+1.8;world.pitch=-.12;
                actor.tick(world,audio,.01);
                Checks.check(actor.line==1&&actor.speaking>0,"greeted near player");
                keyDown(GLFW_KEY_T);Checks.check(actor.line==1,"no dialogue overlap");
            }
            ui.profile.fov=name.equals("meadow")?96:name.equals("travylew")?70:60;
            ui.screen=name.equals("portrait")||name.equals("profile")?Hud.PAUSE:Hud.PLAY;
            if(ui.screen==Hud.PAUSE){
                renderer.render(world,ww,wh,2,null,0,new java.awt.image.BufferedImage(1,1,2),ui,0);
                ui.lastHash=-1;
            }else draw(2);
            Renderer.snapshot(ww,wh,dir.resolve(name+".png"));
            Checks.check(glGetError()==GL_NO_ERROR,"render "+name);
        }
        ui.profile.objectives=true;
        for(String name:List.of("hut","walmart","food","target","lodge","aisle","portal","gate","king","treasure")){
            world=VaultChecks.picture(name);screen(Hud.PLAY);ui.profile.third=false;
            target=world.aim();draw(2);Renderer.snapshot(ww,wh,dir.resolve(name+".png"));
            Checks.check(glGetError()==GL_NO_ERROR,"render "+name);
        }
        for(int i=1;i<=4;i++){
            nextStop();
            Checks.check(active==null&&tour==i&&!world.collision(world.x,world.y,world.z),"tour spawn "+i);
            draw(2);Renderer.snapshot(ww,wh,dir.resolve("tour"+i+".png"));
        }
        action(Hud.SWITCH);
        Checks.check(tour==0&&active==null,"tour exit");
        System.out.println("Graphics checks passed");
    }
    static void initGraphics(boolean test){
        // On Windows, use the same driver as the game without showing a test window.
        boolean headless=test&&!System.getProperty("os.name").startsWith("Windows");
        if(headless)glfwInitHint(GLFW_PLATFORM,GLFW_PLATFORM_NULL);
        if(!glfwInit())throw new IllegalStateException("Cannot start GLFW");
        if(headless)glfwWindowHint(GLFW_CONTEXT_CREATION_API,GLFW_EGL_CONTEXT_API);
        if(test)glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,3);
        glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
    }
    public static void main(String[] args)throws Exception{
        System.setProperty("java.awt.headless","true");
        if(args.length>0&&args[0].equals("--pc-check")){PcCheck.main(args);return;}
        boolean test=args.length>0&&args[0].equals("--test");
        if(args.length>0&&args[0].equals("--check")){Checks.main(new String[0]);return;}
        GLFWErrorCallback.createPrint(System.err).set();
        long win=0;
        try{
            initGraphics(test);
            win=glfwCreateWindow(test?1280:1600,test?720:900,TITLE,0,0);
            if(win==0)throw new IllegalStateException(TITLE+" requires OpenGL 3.3");
            if(!test)glfwMaximizeWindow(win);
            if(!test)glfwSetWindowSizeLimits(win,800,450,GLFW_DONT_CARE,GLFW_DONT_CARE);
            if(!test)glfwSetWindowAspectRatio(win,16,9);
            glfwMakeContextCurrent(win);glfwSwapInterval(1);GL.createCapabilities();
            System.out.println(TITLE+" on "+glGetString(GL_RENDERER));
            var game=new ErmVille(win);
            if(test)game.test(Path.of("build","screens"));
            else{
                if(args.length>0&&args[0].equals("--tour"))game.nextStop();
                game.loop();
            }
        }finally{
            if(win!=0){Callbacks.glfwFreeCallbacks(win);glfwDestroyWindow(win);}
            glfwTerminate();glfwSetErrorCallback(null).free();
        }
    }
}
