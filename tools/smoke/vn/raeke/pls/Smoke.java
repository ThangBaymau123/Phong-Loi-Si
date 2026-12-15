package vn.raeke.pls;

import java.io.File;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.gen.*;
import org.lwjgl.glfw.GLFW;

public class Smoke implements ClientModInitializer {
    public static int frame;
    public static Vec3d anchor;
    boolean started;
    int tick;
    String name="PlsTest"+System.currentTimeMillis();
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::step);
    }
    void snap(MinecraftClient c,String label){
        ScreenshotRecorder.saveScreenshot(new File("."),label+".png",c.getFramebuffer(),m->System.out.println("SHOT "+label));
    }
    void onServer(MinecraftClient c, Consumer<ServerPlayerEntity> run){
        var server=c.getServer();
        var uuid=c.player.getUuid();
        server.execute(()->run.accept(server.getPlayerManager().getPlayer(uuid)));
    }
    void press(int key){ KeyBinding.onKeyPressed(InputUtil.Type.KEYSYM.createFromCode(key)); }
    void step(MinecraftClient c){
        if(!started && c.currentScreen instanceof TitleScreen && c.getOverlay()==null) {
            started=true;
            c.getSoundManager().registerListener((sound,set,range)->{
                if(sound.getId().getNamespace().equals("phongloisi"))
                    System.out.println("CUE "+tick+" "+sound.getSound().getIdentifier().getPath()+" "+sound.getVolume()+" "+sound.getPitch());
            });
            c.options.pauseOnLostFocus=false;
            c.options.getViewDistance().setValue(8);
            c.options.getSimulationDistance().setValue(5);
            c.options.getFov().setValue(51);
            c.createIntegratedServerLoader().createAndStart(name,
                new LevelInfo(name,GameMode.SURVIVAL,false,Difficulty.PEACEFUL,true,new GameRules(),DataConfiguration.SAFE_MODE),
                new GeneratorOptions(164044L,false,false),WorldPresets::createDemoOptions,c.currentScreen);
            return;
        }
        if(c.player==null || c.getServer()==null || c.currentScreen!=null) return;
        var p=c.player;
        if(++tick%10==0)System.out.println("PLS tick "+tick+" flying="+p.getAbilities().flying+" allow="+p.getAbilities().allowFlying+" pos="+p.getPos()+" velocity="+p.getVelocity()+" trails="+Arcs.trails.size());
        frame=tick;
        var anim=Flight.rendered(p);
        if (tick%5==0 || tick>539 && tick<558) System.out.printf(java.util.Locale.ROOT,
            "TEST %d ground=%s equipped=%s flying=%s allow=%s sneak=%s boost=%s speed=%.3f y=%.2f dy=%.3f%n",
            tick,p.isOnGround(),PhongLoiSi.wearing(p),p.getAbilities().flying,p.getAbilities().allowFlying,p.isSneaking(),anim!=null && anim.boosting,p.getVelocity().horizontalLength(),p.getY(),p.getVelocity().y);
        if (tick==307 || tick==434) for(var trail:Arcs.trails) if(trail.flash().skill()==Packets.THUNDER)
            System.out.println("RIFT "+tick+" "+trail.flash().from()+" -> "+trail.flash().to()+" at "+p.getPos());
        if(anim!=null && anim.downstroke)
            System.out.println("BEAT "+tick+" "+anim.rig.volume());
        if(tick>=20 && tick<589) snap(c,String.format("final14-%04d",tick));
        if(tick%10==0) {
            var m=Flight.state(p);
            System.out.printf(java.util.Locale.ROOT,"POSE %d speed=%.3f tilt=%.2f bank=%.2f glide=%.2f%n",tick,p.getVelocity().length(),m.tilt,m.bank,m.extension);
        }
        if(anim!=null && (tick<78 || tick>370)) System.out.printf(java.util.Locale.ROOT,
            "CONTACT %d ground=%s y=%.2f coil=%.2f kick=%.2f flare=%.2f%n",tick,p.isOnGround(),p.getY(),
            anim.transition.coil(1),anim.transition.kick(1),anim.transition.flare(1));
        if(tick>20) {
            float pitch=tick<148?0:tick<191?(float)Math.sin((tick-148)*Math.PI/21)*17:0;
            p.setPitch(pitch);
            float yaw=tick<175?0:tick<=206?(tick-175)*3:tick<240?93:tick<277?93-(tick-240)*3:-18;
            p.setYaw(yaw);
        }
        switch(tick){
            case 8 -> {
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                c.options.hudHidden=true;
                onServer(c,sp->{
                    var world=sp.getServerWorld();
                    world.setTimeOfDay(12100);
                    int x=sp.getBlockX(),z=sp.getBlockZ();
                    for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)world.setBlockState(new BlockPos(x+i,105,z+j),Blocks.DEEPSLATE_TILES.getDefaultState());
                    sp.teleport(world,x+.5,106,z+.5,0,0);
                    sp.equipStack(EquipmentSlot.CHEST,new ItemStack(Items.LEATHER_CHESTPLATE));
                    sp.getInventory().setStack(10,new ItemStack(PhongLoiSi.WINGS));
                    var base=new BlockPos(x,106,z);
                    for(int i=0;i<4;i++) world.setBlockState(base.add(0,i,5),Blocks.STONE.getDefaultState());
                    Vec3d end=PhongLoiSi.destination(sp,new Vec3d(0,0,1));
                    double d=end.z-sp.getZ();
                    System.out.println("PLS WALL "+d+" "+(d>3.9&&d<4.3));
                    for(int i=0;i<4;i++)world.setBlockState(base.add(0,i,5),Blocks.AIR.getDefaultState());
                });
            }
            case 31,491,516,546,569,587 -> press(GLFW.GLFW_KEY_H);
            case 48,508,533,563,582,598 -> {
                var m=Flight.rendered(p);
                System.out.println("EQUIP "+tick+" chest="+p.getEquippedStack(EquipmentSlot.CHEST)+" inv="+p.getInventory().getStack(10)
                    +" reveal="+(m==null?0:m.reveal)+" flying="+p.getAbilities().flying);
            }
            case 51 -> press(GLFW.GLFW_KEY_G);
            case 62 -> c.options.jumpKey.setPressed(true);
            case 69 -> c.options.jumpKey.setPressed(false);
            case 77 -> c.options.forwardKey.setPressed(true);
            case 106,241,316,540 -> c.options.sneakKey.setPressed(true);
            case 148,273,335,549 -> c.options.sneakKey.setPressed(false);
            case 171 -> c.options.sprintKey.setPressed(false);
            case 314 -> c.options.setPerspective(Perspective.FIRST_PERSON);
            case 331 -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            case 222 -> {
                c.options.getFov().setValue(64);
                c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            }
            case 226 -> c.options.leftKey.setPressed(true);
            case 236 -> c.options.leftKey.setPressed(false);
            case 238 -> c.options.hudHidden=false;
            case 277 -> press(GLFW.GLFW_KEY_V);
            case 302,428 -> press(GLFW.GLFW_KEY_R);
            case 288 -> c.options.forwardKey.setPressed(false);
            case 289,347 -> c.options.backKey.setPressed(true);
            case 298,360 -> c.options.backKey.setPressed(false);
            case 366 -> press(GLFW.GLFW_KEY_V);
            case 378 -> c.options.backKey.setPressed(true);
            case 392 -> c.options.backKey.setPressed(false);
            case 379 -> {
                c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
                c.options.hudHidden=true;
                c.options.getFov().setValue(53);
                onServer(c,sp->{
                var w=sp.getServerWorld();
                int x=sp.getBlockX(),z=sp.getBlockZ();
                for(int i=-12;i<=26;i++)for(int j=-12;j<=53;j++)
                        w.setBlockState(new BlockPos(x+i,sp.getBlockY()-5,z+j),Blocks.DEEPSLATE_TILES.getDefaultState());
                });
            }
            case 393 -> c.options.forwardKey.setPressed(true);
            case 397,458 -> WingClient.DESCEND.setPressed(true);
            case 403 -> c.options.forwardKey.setPressed(false);
            case 414,475 -> WingClient.DESCEND.setPressed(false);

            case 421 -> {
                anchor=p.getPos().add(p.getRotationVec(1).multiply(3.6));
                onServer(c,sp->{
                    for (int x=-1;x<6;x++) for (int y=0;y<2;y++)
                        sp.getServerWorld().setBlockState(sp.getBlockPos().add(x,y,8),Blocks.DEEPSLATE_TILES.getDefaultState());
                });
            }
            case 439 -> c.options.jumpKey.setPressed(true);
            case 445 -> c.options.jumpKey.setPressed(false);
            case 532 -> press(GLFW.GLFW_KEY_G);
            case 534 -> c.options.jumpKey.setPressed(true);
            case 539 -> c.options.jumpKey.setPressed(false);
            case 566 -> onServer(c,sp->{
                sp.equipStack(EquipmentSlot.CHEST,ItemStack.EMPTY);
                for(int i=0;i<36;i++)if(i!=10)sp.getInventory().setStack(i,new ItemStack(Items.STONE));
            });
            case 583 -> onServer(c,sp->sp.getInventory().setStack(10,new ItemStack(Items.STONE)));
            case 601 -> System.out.println("SURVIVAL REVOKED "+!p.getAbilities().allowFlying);
            case 602 -> onServer(c,sp->{
                sp.changeGameMode(GameMode.CREATIVE);
                sp.getInventory().setStack(10,ItemStack.EMPTY);
                sp.teleport(sp.getServerWorld(),sp.getX(),sp.getY()+10,sp.getZ(),sp.getYaw(),0);
            });
            case 606 -> press(GLFW.GLFW_KEY_G);
            case 616 -> press(GLFW.GLFW_KEY_H);
            case 625 -> {
                System.out.println("CREATIVE DROP "+(!p.getAbilities().flying && p.getAbilities().allowFlying && p.getVelocity().y<0));
                c.scheduleStop();
            }
        }
    }
}
