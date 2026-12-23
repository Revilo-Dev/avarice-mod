package com.revilodev.avarice.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(net.minecraft.core.component.DataComponents.class)
public abstract class StackComponentMixin {
    @ModifyConstant(method = "*", constant = @Constant(intValue = 99))
    private static int stackCeiling(int value) { return 320; }
}
