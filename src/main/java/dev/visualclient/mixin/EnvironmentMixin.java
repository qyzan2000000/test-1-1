package dev.visualclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.visualclient.Sky;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnvironmentAttributeProbe.class)
public class EnvironmentMixin {
    @ModifyReturnValue(method = "getValue", at = @At("RETURN"))
    private Object visualclient$sky(Object original, @Local(argsOnly = true) EnvironmentAttribute<?> attribute) {
        return Sky.override(attribute, original);
    }
}
