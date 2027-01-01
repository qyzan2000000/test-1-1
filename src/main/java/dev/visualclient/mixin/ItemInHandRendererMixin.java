package dev.visualclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.visualclient.Knife;
import dev.visualclient.VisualClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void visualclient$knife(AbstractClientPlayer player, float partialTick, float pitch,
                                    InteractionHand hand, float swing, ItemStack stack, float equip,
                                    PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        if (VisualClient.config.knife == 0 || hand != InteractionHand.MAIN_HAND
                || !stack.is(ItemTags.SWORDS) || player.isScoping()) return;
        Knife.render((ItemInHandRenderer) (Object) this, player, player.getMainArm(),
                swing, equip, pose, collector, light);
        ci.cancel();
    }
}
