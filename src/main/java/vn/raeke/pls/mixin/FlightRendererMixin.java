package vn.raeke.pls.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.raeke.pls.Flight;

@Mixin(PlayerEntityRenderer.class)
abstract class FlightRendererMixin {
    @Inject(method="setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V", at=@At("RETURN"))
    private void phongloisi$orient(AbstractClientPlayerEntity pilot, MatrixStack matrices, float age,
                                   float bodyYaw, float delta, float scale, CallbackInfo ci) {
        Flight.orient(pilot,matrices,bodyYaw,delta);
    }
}
