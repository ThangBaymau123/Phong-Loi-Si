package vn.raeke.pls;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.MovementType;
import net.minecraft.util.math.*;

/** Client movement uses vanilla collision resolution and server-granted flight permission. */
public final class Flight {
    private Flight() {}
    private static final Map<AbstractClientPlayerEntity, Motion> motion = new WeakHashMap<>();

    private static boolean eligible(AbstractClientPlayerEntity p) {
        return PhongLoiSi.wearing(p) && p.isAlive() && !p.hasVehicle() && !p.isSleeping()
                && !p.isSpectator() && !p.isTouchingWater() && !p.isInLava() && !p.isFallFlying()
                && !p.isUsingRiptide();
    }

    public static boolean move(ClientPlayerEntity p) {
        if (!p.getAbilities().flying || !p.getAbilities().allowFlying || !eligible(p)
                || MinecraftClient.getInstance().getCameraEntity()!=p) return false;
        int vanillaClimb=(p.input.jumping?1:0)-(p.input.sneaking?1:0);
        int climb=(p.input.jumping?1:0)-(WingClient.DESCEND.isPressed()?1:0);
        boolean boost=p.input.sneaking && !p.input.pressingBack && !WingClient.DESCEND.isPressed();
        // ClientPlayerEntity.tickMovement already applied the Creative vertical impulse this tick.
        Vec3d velocity=p.getVelocity().add(0,-vanillaClimb*p.getAbilities().getFlySpeed()*3f,0);
        Vec3d next=integrate(velocity,p.getRotationVec(1),p.getYaw(),p.input.pressingBack?-1:boost?1:p.input.movementForward,
                p.input.movementSideways,climb,p.isSprinting(),boost);
        p.setVelocity(next);
        p.move(MovementType.SELF,next);
        if (p.verticalCollision) p.setVelocity(p.getVelocity().multiply(1,0,1));
        p.onLanding();
        p.updateLimbs(false);
        return true;
    }

    // Velocities in blocks/tick. Drag grows quadratically. Normal acceleration is
    // limited separately so a sharp turn has a radius even at high airspeed.
    static Vec3d integrate(Vec3d v, Vec3d look, float yaw, float forward, float strafe, int climb, boolean sprint, boolean boost) {
        if (boost && climb==0 && Math.abs(look.y)<.0001 && Math.abs(v.y)<.035)
            v=v.multiply(1,0,1);
        double speed=v.length();
        if (forward<0) {
            v=v.multiply(.66);
        } else if (forward>0 || strafe!=0) {
            double r=Math.toRadians(yaw);
            Vec3d axis=look.multiply(forward).add(Math.cos(r)*strafe*.68,0,Math.sin(r)*strafe*.68).normalize();
            double along=v.dotProduct(axis);
            Vec3d slip=v.subtract(axis.multiply(along));
            double grip=Math.min(boost?.29:.21,(boost?.23:.145)/Math.max(.001,slip.length()));
            double power=boost?.302:forward>0 ? (sprint?.136:.082) : .043;
            double thrust=power-.049*axis.y+(along<0?.062:0);
            v=v.multiply(1-.025-.043*speed).add(axis.multiply(thrust)).subtract(slip.multiply(grip));
        } else {
            // With no throttle the wings flare gradually and regain a steady hover.
            v=v.multiply(.904-.017*speed, .84, .904-.017*speed);
        }
        if (climb!=0) v=v.add(0,Math.clamp((climb*.72-v.y)*.22,-.13,.13),0);
        double len=v.length();
        if (len<.012) return Vec3d.ZERO;
        return len>2.55 ? v.multiply(2.55/len) : v;
    }

    static final class Motion {
        final WingRig rig=new WingRig();
        final Landing transition=new Landing();
        boolean remoteFlying, downstroke, boosting;
        int rushTicks, rumbleCooldown;
        float boost,lastBoost;
        float turbo(float delta) { return MathHelper.lerp(delta,lastBoost,boost); }
        private void updateBoost(AbstractClientPlayerEntity p,boolean active,boolean local,Vec3d velocity) {
            boolean thrust=active && p.isSneaking();
            if (local) thrust &= !MinecraftClient.getInstance().options.backKey.isPressed() && !WingClient.DESCEND.isPressed();
            if (rumbleCooldown>0) rumbleCooldown--;
            if (thrust && !boosting && rumbleCooldown==0 && !p.isSilent()) {
                p.getWorld().playSound(p.getX(),p.getY()+1,p.getZ(),PhongLoiSi.RUMBLE,
                        net.minecraft.sound.SoundCategory.PLAYERS,.77f,1.08f,false);
                rumbleCooldown=16;
            }
            if (thrust && rushTicks++%13==0) {
                var start=p.getPos().add(0,1.08,0);
                var direction=velocity.lengthSquared()>.12 ? velocity.normalize() : p.getRotationVec(1);
                Arcs.trails.add(new Arcs.Trail(new Packets.Flash(Arcs.BOOST,start,start.add(direction)),p.getWorld().getTime()));
            }
            if (!thrust) rushTicks=0;
            boosting=thrust;
            lastBoost=boost;
            boost=Math.clamp(boost+(thrust?.27f:-.18f),0,1);
            if (!active) boost=0;
        }
        float reveal,previousReveal;
        float open,previousOpen,extension,previousExtension,tilt,previousTilt,bank,previousBank,heading,previousHeading;
        Vec3d last;

        Motion(AbstractClientPlayerEntity p) {
            heading=previousHeading=p.getYaw();
            last=p.getPos();
        }
        void tick(AbstractClientPlayerEntity p, boolean local) {
            previousReveal=reveal;
            reveal=Math.clamp(reveal+(PhongLoiSi.wearing(p)?1f/13:-1f/12),0f,1f);
            previousOpen=open;
            previousExtension=extension;
            previousTilt=tilt;
            previousBank=bank;
            previousHeading=heading;
            Vec3d v=local?p.getVelocity():p.getPos().subtract(last);
            last=p.getPos();
            boolean active=(local?p.getAbilities().flying:remoteFlying) && eligible(p);
            if (!local && v.lengthSquared()>10) v=Vec3d.ZERO; // Ignore blink displacement.
            updateBoost(p,active,local,v);
            transition.tick(p,active,eligible(p),v);
            double flat=v.horizontalLength();
            float facing=flat>.05?(float)Math.toDegrees(Math.atan2(-v.x,v.z)):p.getYaw();
            float turn=MathHelper.wrapDegrees(facing-heading);
            if (extension<.01f) heading=facing;
            else heading+=Math.clamp(turn,-16f,16f);
            float pitch=(float)Math.toDegrees(Math.atan2(v.y,Math.max(.01,flat)));
            float drive=active?Math.clamp((float)(flat-.045)/.39f,0f,1f):0;
            drive=drive*drive*(3-2*drive);
            drive*=1-transition.flare(1);
            open=Math.clamp(open+(active?.13f:-.13f),0f,1f);
            extension+=(drive-extension)*(drive>extension?.33f:.24f);
            tilt+=((86-Math.clamp(pitch,-68f,68f))*drive-tilt)*.31f;
            // Bank toward the centripetal acceleration. Avoid a hard snap on a reversal.
            float roll=drive*(float)Math.toDegrees(Math.atan(-flat*Math.sin(Math.toRadians(turn))/.16));
            roll=Math.clamp(roll,-43f,43f);
            bank+=(roll-bank)*.32f;
            downstroke=rig.tick(active,extension,(float)v.y,(float)flat,bank) && transition.flare(1)<.35f;
            if (downstroke && !p.isSilent()) {
                p.getWorld().playSound(p.getX(),p.getY()+1,p.getZ(),PhongLoiSi.FLAP,
                        net.minecraft.sound.SoundCategory.PLAYERS,rig.volume(),.955f+p.getRandom().nextFloat()*.09f,false);
            }
        }
        float glide(float delta) {return MathHelper.lerp(delta,previousExtension,extension);}
        float spread(float delta) {return MathHelper.lerp(delta,previousOpen,open);}
        float reveal(float delta) {return MathHelper.lerp(delta,previousReveal,reveal);}
    }

    static Motion state(AbstractClientPlayerEntity p) {
        return motion.computeIfAbsent(p,Motion::new);
    }
    static void clear() { motion.clear(); }
    static void tick(MinecraftClient client) {
        if (client.world==null || client.isPaused()) return;
        for (var p:client.world.getPlayers()) {
            if (PhongLoiSi.wearing(p) || (motion.containsKey(p) && motion.get(p).reveal>0)) state(p).tick(p,p==client.player);
            else motion.remove(p);
        }
    }

    static Motion rendered(AbstractClientPlayerEntity p) { return motion.get(p); }

    private static Motion visible(AbstractClientPlayerEntity p) {
        Motion m=motion.get(p);
        if (m==null || (!eligible(p) && (m.reveal<=0 || p.hasVehicle() || !p.isAlive() || p.isSleeping()))) return null;
        return m!=null && Math.max(m.previousExtension,m.extension)>.004f ? m:null;
    }

    public static void orient(AbstractClientPlayerEntity p,MatrixStack stack,float bodyYaw,float delta) {
        Motion visual=motion.get(p);
        if (visual!=null && eligible(p)) {
            visual.transition.orient(stack,delta);
            stack.translate(0,visual.rig.recoil(delta)*visual.spread(delta),0);
        }
        Motion m=visible(p);
        if (m==null) return;
        float glide=m.glide(delta);
        float yaw=MathHelper.lerpAngleDegrees(delta,m.previousHeading,m.heading);
        float bank=MathHelper.lerp(delta,m.previousBank,m.bank);
        float tilt=MathHelper.lerp(delta,m.previousTilt,m.tilt);
        // Pivot at the rib cage and keep the arms, item layers and wing roots together.
        stack.translate(0,1.03f+.11f*glide,0);
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.wrapDegrees(bodyYaw-yaw)*glide));
        stack.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(bank));
        stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-tilt));
        stack.translate(0,-1.03f,0);
    }

    public static void pose(AbstractClientPlayerEntity p,PlayerEntityModel<?> model,float delta) {
        delta=Math.clamp(delta,0f,1f);
        streamline(p,model,delta);
        Motion visual=motion.get(p);
        if (visual!=null && eligible(p)) visual.transition.pose(model,delta,p.isUsingItem() || p.handSwinging,Knees.free(p));
    }

    private static void streamline(AbstractClientPlayerEntity p,PlayerEntityModel<?> model,float delta) {
        Motion m=visible(p);
        if (m==null) return;
        float f=m.glide(delta);
        float flex=.035f*MathHelper.sin((p.age+delta)*.28f);
        model.head.pitch=MathHelper.lerp(f,model.head.pitch,-1.35f);
        model.head.yaw*=1-.86f*f;
        model.hat.copyTransform(model.head);
        if (!p.isUsingItem() && !p.handSwinging) {
            model.rightArm.pitch=MathHelper.lerp(f,model.rightArm.pitch,.19f+flex);
            model.leftArm.pitch=MathHelper.lerp(f,model.leftArm.pitch,.19f-flex);
            model.rightArm.roll=MathHelper.lerp(f,model.rightArm.roll,.21f);
            model.leftArm.roll=MathHelper.lerp(f,model.leftArm.roll,-.21f);
            model.rightSleeve.copyTransform(model.rightArm);
            model.leftSleeve.copyTransform(model.leftArm);
        }
        model.leftLeg.pitch=MathHelper.lerp(f,model.leftLeg.pitch,-.085f+flex);
        model.rightLeg.pitch=MathHelper.lerp(f,model.rightLeg.pitch,.035f-flex);
        model.leftPants.copyTransform(model.leftLeg);
        model.rightPants.copyTransform(model.rightLeg);
    }
}
