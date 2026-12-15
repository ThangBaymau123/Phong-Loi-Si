package vn.raeke.pls;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import static vn.raeke.pls.Packets.*;

public final class PhongLoiSi implements ModInitializer {
    public static Identifier id(String path) { return Identifier.of("phongloisi", path); }
    public static final Item WINGS = new Wings();
    static final SoundEvent UNFURL=SoundEvent.of(id("unfurl")), FOLD=SoundEvent.of(id("fold")),
            FLAP=SoundEvent.of(id("flap")), BLINK=SoundEvent.of(id("blink")),
            LAND=SoundEvent.of(id("land")), LIFT=SoundEvent.of(id("lift")), RUMBLE=SoundEvent.of(id("rumble")), SURGE=SoundEvent.of(id("surge"));
    static final int RECHARGE = 60, WIND_TIME = 32, MAX_CHARGES = 3;
    private static final String GRANT = "phongloisi.temporaryFlight";
    private static final Map<UUID, State> STATES = new HashMap<>();

    private static final class Wings extends Item implements Equipment {
        Wings() { super(new Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()); }
        public EquipmentSlot getSlotType() { return EquipmentSlot.CHEST; }
        @Override public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand h) {
            return equipAndSwap(this,w,p,h);
        }
    }

    static boolean wearing(PlayerEntity player) {
        return player.getEquippedStack(EquipmentSlot.CHEST).isOf(WINGS);
    }

    private static class State {
        int charges = MAX_CHARGES, refill, wind, blink, toggle, grace;
        boolean equipped, airborne;
        int launch, swapDelay, soundDelay, previousSlot=-1;
        ItemStack previousArmor=ItemStack.EMPTY;
        void sync(ServerPlayerEntity p) {
            ServerPlayNetworking.send(p, new Energy(charges, refill, wind, blink));
        }
    }

    public void onInitialize() {
        for (var sound:List.of(UNFURL,FOLD,RUMBLE,SURGE,FLAP,BLINK,LIFT,LAND))
            Registry.register(Registries.SOUND_EVENT,sound.getId(),sound);
        Registry.register(Registries.ITEM, id("phong_loi_si"), WINGS);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(WINGS));
        PayloadTypeRegistry.playC2S().register(Cast.ID, Cast.CODEC);
        PayloadTypeRegistry.playS2C().register(Flash.ID, Flash.CODEC);
        PayloadTypeRegistry.playS2C().register(Energy.ID, Energy.CODEC);
        PayloadTypeRegistry.playS2C().register(Airborne.ID, Airborne.CODEC);
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayerEntity p && wearing(p) && p.getAbilities().flying)
                ServerPlayNetworking.send(viewer, new Airborne(p.getId(),true));
        });
        ServerPlayNetworking.registerGlobalReceiver(Cast.ID, (packet, context) -> cast(context.player(), packet.skill()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var p : server.getPlayerManager().getPlayerList()) tick(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            revoke(handler.player);
            STATES.remove(handler.player.getUuid());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (var p : server.getPlayerManager().getPlayerList()) revoke(p);
            STATES.clear();
        });
    }

    private static void revoke(ServerPlayerEntity p) {
        if (!p.removeCommandTag(GRANT) || p.isCreative() || p.isSpectator()) return;
        var a = p.getAbilities();
        a.flying = a.allowFlying = false;
        p.sendAbilitiesUpdate();
    }

    private static void fly(ServerPlayerEntity p) {
        var a = p.getAbilities();
        if (!a.allowFlying && !p.isCreative()) p.addCommandTag(GRANT);
        a.allowFlying = a.flying = true;
        p.fallDistance = 0;
        p.sendAbilitiesUpdate();
    }

    private static void impulse(ServerPlayerEntity p, Vec3d v) {
        p.setVelocity(v);
        p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(p));
    }

    // Stow cancels lift even in Creative or when another mod granted flight permission.
    // Only take away allowFlying if this mod originally granted it.
    private static void drop(ServerPlayerEntity p,State s) {
        s.launch=s.grace=0;
        boolean flying=p.getAbilities().flying || s.airborne;
        revoke(p);
        if (!flying || p.isSpectator() || !p.isAlive() || p.hasVehicle() || p.isSleeping()) return;
        if (p.getAbilities().flying) {
            p.getAbilities().flying=false;
            p.sendAbilitiesUpdate();
        }
        if (!p.isOnGround()) {
            p.fallDistance=0;
            impulse(p,new Vec3d(0,Math.min(-.18,p.getVelocity().y),0));
        }
    }

    private static void tick(ServerPlayerEntity p) {
        boolean ready = wearing(p) && p.isAlive() && !p.isSpectator() && !p.hasVehicle() && !p.isSleeping();
        State s = STATES.get(p.getUuid());
        if (s!=null && s.equipped && !wearing(p)) drop(p,s);
        if (!ready || !p.getAbilities().flying || p.isCreative()) revoke(p);
        if (s == null && !ready) return;
        if (s == null) STATES.put(p.getUuid(), s = new State());
        if (!ready || p.isTouchingWater() || p.isInLava() || p.getAbilities().flying) s.launch=0;
        if (s.launch>0 && --s.launch==0) cast(p,FLIGHT,true);
        if (s.wind > 0) s.wind--;
        if (s.swapDelay>0) s.swapDelay--;
        if (!wearing(p)) {
            s.previousArmor=ItemStack.EMPTY;
            s.previousSlot=-1;
        }
        if (s.toggle > 0) s.toggle--;
        if (s.blink > 0) s.blink--;
        if (s.grace > 0 && ready) {
            s.grace--;
            p.fallDistance = 0;
        }
        boolean update = ready && !s.equipped;
        s.equipped = ready;
        boolean flying=ready && p.getAbilities().flying;
        if (s.airborne != flying) {
            s.airborne=flying;
            var packet=new Airborne(p.getId(),flying);
            for (var viewer:PlayerLookup.tracking(p)) ServerPlayNetworking.send(viewer,packet);
        }
        if (s.refill > 0 && --s.refill == 0) {
            if (++s.charges < MAX_CHARGES) s.refill = RECHARGE;
            update = true;
        }
        if (ready && (update || p.age % 40 == 0)) s.sync(p);
        if (ready && p.getAbilities().flying) {
            p.fallDistance = 0;
            if (--s.soundDelay<=0) {
                p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),RUMBLE,SoundCategory.PLAYERS,
                        .26f,.95f+p.getRandom().nextFloat()*.10f);
                s.soundDelay=78+p.getRandom().nextInt(48);
            }
        } else s.soundDelay=34;
    }

    private static void notice(ServerPlayerEntity p,String key) {
        p.sendMessage(Text.translatable("phongloisi."+key).formatted(Formatting.GOLD),true);
    }

    // A swap always exchanges the two live stacks. The saved copy is only used for matching.
    private static void swap(ServerPlayerEntity p,State s) {
        if (s.swapDelay>0 || p.currentScreenHandler!=p.playerScreenHandler) return;
        s.swapDelay=6;
        var inv=p.getInventory();
        var chest=p.getEquippedStack(EquipmentSlot.CHEST);
        boolean stow=chest.isOf(WINGS);
        if (!p.isCreative() && EnchantmentHelper.hasAnyEnchantmentsWith(chest,EnchantmentEffectComponentTypes.PREVENT_ARMOR_CHANGE)) {
            notice(p,"bound");
            return;
        }
        int slot=-1;
        if (stow) {
            if (s.previousSlot>=0 && ItemStack.areEqual(inv.main.get(s.previousSlot),s.previousArmor))
                slot=s.previousSlot;
            if (slot<0 && !s.previousArmor.isEmpty()) slot=inv.indexOf(s.previousArmor);
            if (slot<0 || slot>=inv.main.size()) slot=inv.getEmptySlot();
            if (slot<0) { notice(p,"full"); return; }
        } else {
            for (int i=0;i<inv.main.size();i++) {
                if (inv.main.get(i).isOf(WINGS)) { slot=i; break; }
            }
            if (slot<0) { notice(p,"missing"); return; }
        }
        ItemStack replacement=inv.main.get(slot);
        if (!replacement.isEmpty() && (replacement.getCount()!=1 ||
                p.getPreferredEquipmentSlot(replacement)!=EquipmentSlot.CHEST)) return;
        s.previousArmor=stow ? ItemStack.EMPTY : chest.copy();
        s.previousSlot=stow ? -1 : slot;
        inv.main.set(slot,chest);
        p.equipStack(EquipmentSlot.CHEST,replacement);
        inv.markDirty();
        p.playerScreenHandler.sendContentUpdates();
        s.swapDelay=13;
        p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),stow?FOLD:UNFURL,SoundCategory.PLAYERS,.83f,1);
        if (stow) {
            drop(p,s);
            s.equipped=false;
        }
    }

    // Sweep the whole player volume, including the small gaps between adjacent samples.
    static Vec3d destination(ServerPlayerEntity p, Vec3d dir) {
        ServerWorld world = p.getServerWorld();
        Vec3d step = dir.normalize().multiply(.2);
        Vec3d best = p.getPos();
        Box box = p.getBoundingBox();
        for (int i = 0; i < 120; i++) {
            Box swept = box.stretch(step);
            if (!world.getWorldBorder().contains(swept.minX, swept.minZ)
                    || !world.getWorldBorder().contains(swept.maxX, swept.maxZ)
                    || swept.minY < world.getBottomY()
                    || swept.maxY > world.getTopY() || !world.isRegionLoaded(
                    BlockPos.ofFloored(swept.minX,swept.minY,swept.minZ),
                    BlockPos.ofFloored(swept.maxX,swept.maxY,swept.maxZ))
                    || !world.isSpaceEmpty(p,swept) || world.containsFluid(swept)) break;
            box = box.offset(step);
            best = best.add(step);
        }
        return best;
    }

    static void cast(ServerPlayerEntity p, int skill) { cast(p,skill,false); }

    private static void cast(ServerPlayerEntity p, int skill, boolean launching) {
        if (skill==EQUIP) {
            if (!p.isSpectator() && p.isAlive() && !p.isSleeping())
                swap(p,STATES.computeIfAbsent(p.getUuid(),u->new State()));
            return;
        }
        if (!wearing(p) || p.isSpectator() || !p.isAlive() || p.hasVehicle() || p.isSleeping()
                || p.isTouchingWater() || p.isInLava()) return;
        State s = STATES.computeIfAbsent(p.getUuid(), u -> new State());
        Vec3d from = p.getPos(), dir = p.getRotationVec(1), to = from;
        SoundEvent sound;
        switch (skill) {
            case FLIGHT -> {
                if (s.toggle > 0 || s.launch>0) return;
                if (!launching && p.isOnGround() && !p.getAbilities().flying) {
                    s.launch=5;
                    var windup=new Airborne(p.getId(),false,true);
                    ServerPlayNetworking.send(p,windup);
                    for (var viewer:PlayerLookup.tracking(p)) ServerPlayNetworking.send(viewer,windup);
                    return;
                }
                s.toggle = 8;
                if (p.getAbilities().flying) {
                    p.getAbilities().flying = false;
                    if (p.getCommandTags().contains(GRANT)) revoke(p);
                    else p.sendAbilitiesUpdate();
                    s.grace = 30;
                } else {
                    fly(p);
                    impulse(p, new Vec3d(0,.36,0));
                }
                sound = p.getAbilities().flying ? LIFT : FOLD;
            }
            case WIND -> {
                if (s.wind > 0) return;
                s.launch=0;
                s.wind = WIND_TIME;
                fly(p);
                impulse(p, dir.multiply(2.35).add(0,p.isOnGround() ? .25 : 0,0));
                to = from.add(dir.multiply(4));
                sound = SURGE;
            }
            case THUNDER -> {
                if (s.blink > 0 || s.charges == 0) return;
                to = destination(p,dir);
                if (from.squaredDistanceTo(to) < 1) {
                    s.blink = 4;
                    p.sendMessage(Text.translatable("phongloisi.blocked").formatted(Formatting.GOLD),true);
                    return;
                }
                if (s.charges-- == MAX_CHARGES) s.refill = RECHARGE;
                s.launch=0;
                s.blink = 6;
                fly(p);
                p.requestTeleport(to.x,to.y,to.z);
                impulse(p,Vec3d.ZERO);
                sound = BLINK;
                burst(p,from);
            }
            default -> { return; }
        }
        burst(p,skill == WIND ? from : to);
        p.getServerWorld().playSound(null,p.getX(),p.getY(),p.getZ(),sound,SoundCategory.PLAYERS,skill==FLIGHT?.57f:.86f,1f);
        // Blink carries exact feet positions, including partial blocks and midair destinations.
        var fx = skill==THUNDER ? new Flash(skill,from,to) : new Flash(skill,from.add(0,1,0),to.add(0,1,0));
        for (var viewer : p.getServerWorld().getPlayers()) {
            if (viewer.squaredDistanceTo(from)<6400 || viewer.squaredDistanceTo(to)<6400)
                ServerPlayNetworking.send(viewer,fx);
        }
        s.sync(p);
    }

    private static void burst(ServerPlayerEntity p, Vec3d v) {
        p.getServerWorld().spawnParticles(ParticleTypes.ELECTRIC_SPARK,v.x,v.y+1,v.z,7,.35,.36,.35,.15);
    }
}
