package com.revilodev.avarice.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.revilodev.avarice.client.ArmorVisibility;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorLayerMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V", at = @At("HEAD"), cancellable = true)
    private void hideArmor(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidRenderState state, float yaw, float pitch, CallbackInfo callback) {
        if (ArmorVisibility.hides(state)) callback.cancel();
    }
}
