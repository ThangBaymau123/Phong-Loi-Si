package vn.raeke.pls.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.raeke.pls.Smoke;

// Side view for inspecting the torso and banking. Only included in the development recording.
@Mixin(Camera.class)
abstract class OrbitMixin {
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void moveBy(float x,float y,float z);
    @Inject(method="update",at=@At("TAIL"))
    private void orbit(BlockView view,Entity e,boolean third,boolean front,float delta,CallbackInfo ci) {
        float tick=Smoke.frame+delta;
        if(!third || tick<15) return;
        if(tick>=299 && tick<314) {
            setRotation(e.getYaw(delta)+33,42);
            setPos(e.getLerpedPos(delta).add(0,.65,0));
            moveBy(-5.8f,0,0);
            return;
        }
        if(tick>=422 && tick<444 && Smoke.anchor!=null) {
            setRotation(e.getYaw(delta)+90,46);
            setPos(Smoke.anchor.add(0,.55,0));
            moveBy(-10.4f,0,0);
            return;
        }
        if(tick>=444 && tick<463) {
            setRotation(e.getYaw(delta)+158,45);
            setPos(e.getLerpedPos(delta).add(0,.57,0));
            moveBy(-5.7f,0,0);
            return;
        }
        if(tick>=380) {
            float t=Math.clamp((tick-390)/108f,0f,1f);
            t=t*t*(3-2*t);
            float swing=(float)Math.sin(t*Math.PI);
            setRotation(e.getYaw(delta)+180f+64f*swing,10f+4f*swing);
            setPos(e.getLerpedPos(delta).add(0,1.1,0));
            moveBy(-4.45f,0,0);
            return;
        }
        if(tick>=222) return;
        float pan=Math.clamp((tick-70)/138f,0f,1f);
        pan=pan*pan*(3-2*pan);
        setRotation(e.getYaw(delta)+148f-148f*pan,12f+25f*(float)Math.sin(pan*Math.PI));
        setPos(e.getLerpedPos(delta).add(0,1.15,0));
        moveBy(-4.6f,0,0);
    }
}
