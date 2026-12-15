package vn.raeke.pls;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;
import static vn.raeke.pls.Packets.*;

public final class WingClient implements ClientModInitializer {
    private static final String[] ACTIONS={"flight","wind","thunder","equip"};
    private static final KeyBinding[] KEYS=new KeyBinding[ACTIONS.length];
    static final KeyBinding DESCEND=new KeyBinding("key.phongloisi.descend",GLFW.GLFW_KEY_C,"key.categories.phongloisi");
    private static Energy energy=new Energy(3,0,0,0);
    private static long lastSync;

    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(DESCEND);
        int[] defaults={GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_V,GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_H};
        for (int i=0;i<KEYS.length;i++) {
            KEYS[i]=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.phongloisi."+ACTIONS[i],
                    InputUtil.Type.KEYSYM,defaults[i],"key.categories.phongloisi"));
        }
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type,renderer,helper,ctx)->{
            if (renderer instanceof PlayerEntityRenderer player) helper.register(new WingRenderer(player));
        });
        ClientPlayNetworking.registerGlobalReceiver(Energy.ID,(data,ctx)->{
            energy=data;
            lastSync=ctx.player().age;
        });
        ClientPlayNetworking.registerGlobalReceiver(Flash.ID,(data,ctx)->
            Arcs.trails.add(new Arcs.Trail(data,ctx.player().getWorld().getTime())));
        ClientPlayNetworking.registerGlobalReceiver(Airborne.ID,(data,ctx)->{
            if (ctx.player().getWorld().getEntityById(data.player()) instanceof net.minecraft.client.network.AbstractClientPlayerEntity player) {
                var motion=Flight.state(player);
                if (data.windup()) motion.transition.anticipate();
                else motion.remoteFlying=data.flying();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->{
            Arcs.trails.clear();
            Flight.clear();
            energy=new Energy(3,0,0,0);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            var p=client.player;
            if (p==null) return;
            boolean canUse=PhongLoiSi.wearing(p) && !p.isSpectator();
            Flight.tick(client);
            Arcs.trails.removeIf(t->p.getWorld().getTime()-t.start()>=t.duration() || p.getWorld().getTime()<t.start());
            for (int i=0;i<KEYS.length;i++) {
                while (KEYS[i].wasPressed()) {
                    if ((canUse || i==EQUIP) && client.currentScreen==null && ClientPlayNetworking.canSend(Cast.ID))
                        ClientPlayNetworking.send(new Cast(i));
                }
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(Arcs::render);
        HudRenderCallback.EVENT.register((ctx,tick)->hud(ctx));
        ItemTooltipCallback.EVENT.register((stack,ctx,type,lines)->{
            if (!stack.isOf(PhongLoiSi.WINGS)) return;
            lines.add(Text.translatable("phongloisi.tip").formatted(Formatting.GRAY));
            for (int i=0;i<KEYS.length;i++) lines.add(Text.literal("["+KEYS[i].getBoundKeyLocalizedText().getString()+"] ")
                    .append(Text.translatable("key.phongloisi."+ACTIONS[i])).formatted(i==2 ? Formatting.GOLD : Formatting.AQUA));
        });
    }

    private static void hud(DrawContext ctx) {
        var c=MinecraftClient.getInstance();
        var p=c.player;
        if (p==null || p.isSpectator() || c.options.hudHidden || c.getDebugHud().shouldShowDebugHud()) return;
        boolean equipped=PhongLoiSi.wearing(p);
        if (!equipped && p.getInventory().main.stream().noneMatch(s->s.isOf(PhongLoiSi.WINGS))) return;
        var motion=Flight.rendered(p);
        boolean turbo=motion!=null && motion.boosting;
        int elapsed=(int)Math.max(0,p.age-lastSync);
        int wind=Math.max(0,energy.wind()-elapsed);
        int refill=Math.max(0,energy.refill()-elapsed);
        int y=ctx.getScaledWindowHeight()-(equipped?69:21);
        String toggle=KEYS[EQUIP].getBoundKeyLocalizedText().getString()+"  "+Text.translatable(equipped?"phongloisi.store":"phongloisi.wear").getString();
        int[] colors={p.getAbilities().flying?0x8effdf:0xc2ccc9,wind>0?0x8d969f:0x6fe6ff,
            energy.charges()==0 || energy.blink()>elapsed ?0x948c80:0xffd780};
        int w=Math.max(78,c.textRenderer.getWidth(toggle)+10);
        for (int i=0;i<3;i++) {
            w=Math.max(w,c.textRenderer.getWidth(KEYS[i].getBoundKeyLocalizedText().getString()+"  "+
                    Text.translatable("key.phongloisi."+ACTIONS[i]).getString())+10);
        }
        if (turbo) w=Math.max(w,c.textRenderer.getWidth(c.options.sneakKey.getBoundKeyLocalizedText().getString()+"  "+
                Text.translatable("phongloisi.turbo").getString())+10);
        if (ctx.getScaledWindowWidth()<2*(w+100)) y-=55;
        ctx.fill(ctx.getScaledWindowWidth()-w-6,y,ctx.getScaledWindowWidth()-6,y+14,0x96091220);
        ctx.drawTextWithShadow(c.textRenderer,toggle,ctx.getScaledWindowWidth()-w-1,y+3,0xe6cbff);
        if (!equipped) return;
        y+=15;
        for (int i=0;i<3;i++) {
            String key=KEYS[i].getBoundKeyLocalizedText().getString();
            String label=i==0 && turbo ? Text.translatable("phongloisi.turbo").getString()
                    : Text.translatable("key.phongloisi."+ACTIONS[i]).getString();
            if (i==0 && turbo) {
                key=c.options.sneakKey.getBoundKeyLocalizedText().getString();
                colors[0]=0x68eaff;
            }
            int x=ctx.getScaledWindowWidth()-w-6;
            ctx.fill(x,y,x+w,y+14,0x96091220);
            ctx.fill(x,y,x+2,y+14,0xff000000|colors[i]);
            ctx.drawTextWithShadow(c.textRenderer,key,x+5,y+3,colors[i]);
            ctx.drawTextWithShadow(c.textRenderer,label,x+w-4-c.textRenderer.getWidth(label),y+3,colors[i]);
            if (i==1 && wind>0) ctx.fill(x,y+13,x+w-w*wind/PhongLoiSi.WIND_TIME,y+14,0xff6fe6ff);
            if (i==2) for (int j=0;j<3;j++) {
                int left=x+j*(w+1)/3, right=x+(j+1)*(w+1)/3-1;
                float fraction=j<energy.charges()?1:j==energy.charges()?1-refill/(float)PhongLoiSi.RECHARGE:0;
                ctx.fill(left,y+14,right,y+16,0x990b1520);
                ctx.fill(left,y+14,left+(int)((right-left)*fraction),y+16,0xffffce71);
            }
            y+=15;
        }
    }
}
