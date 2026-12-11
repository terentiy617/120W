package dev.stellarremote.client.mixin;

import dev.stellarremote.client.cinematic.ClientSequences;
import dev.stellarremote.client.config.ClientConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPos(Vec3d pos);

    @Inject(method = "update", at = @At("TAIL"))
    private void stellarRemote$animate(BlockView view, Entity entity, boolean thirdPerson, boolean inverseView,
                                      float delta, CallbackInfo info) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || entity != client.player || ClientConfig.get() == null) return;
        Camera camera = (Camera)(Object)this;
        Vec3d position = camera.getPos();
        double time = view instanceof net.minecraft.world.World world ? world.getTime() + delta : 0;
        float shake = ClientConfig.get().cameraShake ? ClientSequences.impactShake(position, delta) : 0;
        if (shake > 0) {
            float yaw = (float)Math.sin(time * 2.71) * 1.35f * shake;
            float pitch = (float)(Math.sin(time * 3.86) + 0.28 * Math.sin(time * 0.79)) * 1.8f * shake;
            setRotation(camera.getYaw() + yaw, camera.getPitch() + pitch);
        }
        float blend = ClientSequences.cinematic(client, ClientSequences.owned(client), delta);
        if (blend > 0 && !thirdPerson) {
            // Keep the real camera close to the player. Long travel happens in the procedural scene.
            Vec3d forward = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
            setPos(position.add(forward.multiply(0.11 * blend)).add(0, 0.15 * blend, 0));
        }
    }
}
