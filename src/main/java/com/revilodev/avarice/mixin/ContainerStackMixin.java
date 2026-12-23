package com.revilodev.avarice.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(net.minecraft.world.Container.class)
public interface ContainerStackMixin {
    @ModifyConstant(method = "getMaxStackSize()I", constant = @Constant(intValue = 99))
    default int stackCeiling(int value) { return 320; }
}
