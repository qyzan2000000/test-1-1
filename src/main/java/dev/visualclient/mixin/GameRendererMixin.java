package dev.visualclient.mixin;

import dev.visualclient.VisualClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void visualclient$zoom(Camera camera, float partialTick, boolean useFovSetting,
                                   CallbackInfoReturnable<Float> cir) {
        // useFovSetting is false for the held item, which should not zoom
        if (useFovSetting) {
            cir.setReturnValue(VisualClient.fov(cir.getReturnValueF()) / VisualClient.zoomFactor());
        }
    }
}
