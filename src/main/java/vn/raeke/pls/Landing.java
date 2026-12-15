package vn.raeke.pls;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.*;

/** Render-only anticipation, toe reach and weight transfer. No edits to the collision box. */
final class Landing {
    private int windup,airTime,release,contact;
    private boolean wasActive, grounded;
    private float impact, descent;
    private float coil,lastCoil,flare,lastFlare,kick,lastKick;

    void anticipate() { windup=6; }
    private static float ease(float t) {
        t=Math.clamp(t,0f,1f);
        return t*t*(3-2*t);
    }
    private static boolean floor(AbstractClientPlayerEntity p,double height) {
        Box box=p.getBoundingBox();
        Box feet=new Box(box.minX+.035,box.minY-height,box.minZ+.035,box.maxX-.035,box.minY+.001,box.maxZ-.035);
        return p.getWorld().getBlockCollisions(p,feet).iterator().hasNext();
    }
    void tick(AbstractClientPlayerEntity p,boolean active,boolean eligible,Vec3d velocity) {
        lastCoil=coil;
        lastFlare=flare;
        lastKick=kick;
        boolean ground=p.isOnGround();
        if (!eligible) {
            airTime=windup=contact=release=0;
            wasActive=false;
        }
        if (active && !wasActive) {
            release=(windup>0 || grounded || ground) ? 13 : 0;
            contact=windup=0;
        }
        if (active && !ground) airTime=Math.min(200,airTime+1);
        double dy=velocity.y;
        boolean close=airTime>2 && !ground && dy<-.035 && floor(p,Math.clamp(.60-dy*6,.8,4.4));
        if (airTime>2 && ground && !grounded) {
            impact=Math.clamp(.51f+descent*.70f,.56f,1);
            contact=15;
            release=0;
            if (!p.isSilent()) p.getWorld().playSound(p.getX(),p.getY(),p.getZ(),PhongLoiSi.LAND,
                    SoundCategory.PLAYERS,.60f*impact,1.04f-.07f*impact,false);
            var pos=p.getPos().add(0,.07,0);
            Arcs.trails.add(new Arcs.Trail(new Packets.Flash(Packets.FLIGHT,pos,pos),p.getWorld().getTime()));
        }
        if (ground) airTime=0;
        descent=Math.clamp((float)-dy,0f,1f);
        float compression=ease((16-contact)/3f)*ease(contact/12f)*impact;
        float gather=windup>0 ? ease((7-windup)/4f) : 0;
        coil=Math.max(Math.max(compression,gather),coil-.32f);
        kick=ease((14-release)/4f)*ease(release/10f);
        float brake=close ? 1 : ease(contact/14f);
        flare+=(brake-flare)*(brake>flare?.42f:.24f);
        if (flare<.002f) flare=0;
        wasActive=active;
        grounded=ground;
        if (windup>0) windup--;
        if (contact>0) contact--;
        if (release>0) release--;
    }
    float flare(float t) {return MathHelper.lerp(t,lastFlare,flare);}
    float coil(float t) {return MathHelper.lerp(t,lastCoil,coil);}
    float kick(float t) {return MathHelper.lerp(t,lastKick,kick);}
    float lift(float t) {return Math.max(coil(t),flare(t));}

    void orient(MatrixStack stack,float t) {
        float c=coil(t),k=kick(t),f=flare(t);
        if (c+k+f<.001f) return;
        // Rotate around the hips. Offset the stride so the leading foot stays planted.
        float lean=.36f*c-.17f*f*(1-c)+.12f*k;
        stack.translate(0,.725f-.116f*c+.035f*k,0);
        stack.multiply(RotationAxis.POSITIVE_X.rotation(-lean));
        stack.translate(0,-.725f,0);
    }

    void pose(PlayerEntityModel<?> model,float t,boolean usingHands,boolean knees) {
        float c=coil(t),k=kick(t),f=flare(t);
        float w=Math.min(1,c+k+f);
        if (w<.001f) return;
        // A staggered stance: forward foot finds the surface, rear leg sweeps back.
        model.rightLeg.pitch=model.rightLeg.pitch*(1-w)+(knees?.12f:-.26f)*c-.47f*f*(1-c)+.50f*k;
        model.leftLeg.pitch=model.leftLeg.pitch*(1-w)+(knees?.61f:.93f)*c+.06f*f+.19f*k;
        model.rightPants.copyTransform(model.rightLeg);
        model.leftPants.copyTransform(model.leftLeg);
        model.head.pitch-=.32f*c-.11f*f+.09f*k;
        model.hat.copyTransform(model.head);
        if (!usingHands) {
            model.rightArm.pitch=model.rightArm.pitch*(1-w)+.49f*c+.45f*k-.18f*f;
            model.leftArm.pitch=model.leftArm.pitch*(1-w)-.59f*c+.29f*k-.26f*f;
            float spread=.28f*c+.46f*k+.71f*f;
            model.rightArm.roll=model.rightArm.roll*(1-w)+spread;
            model.leftArm.roll=model.leftArm.roll*(1-w)-spread;
            model.rightSleeve.copyTransform(model.rightArm);
            model.leftSleeve.copyTransform(model.leftArm);
        }
    }
}
