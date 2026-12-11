package dev.stellarremote.client.mixin;

import dev.stellarremote.client.render.PostEffects;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void stellarRemote$composite(float delta, long limit, MatrixStack matrices, CallbackInfo info) {
        PostEffects.composite(delta);
    }
}
