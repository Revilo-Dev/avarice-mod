package com.revilodev.avarice.mixin;

import com.revilodev.avarice.dungeon.DeckEffects;
import net.revilodev.aura.skills.PlayerSkills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerSkills.class, remap = false)
public abstract class SkillLevelMixin {
    @Unique private int avarice$previousBonus;
    @Inject(method = "level", at = @At("RETURN"), cancellable = true)
    private void deckLevel(CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(result.getReturnValue() + DeckEffects.ranks(this));
    }
    @Inject(method = "consumeModifiersDirty", at = @At("RETURN"), cancellable = true)
    private void deckChanged(CallbackInfoReturnable<Boolean> result) {
        int bonus = DeckEffects.ranks(this);
        if (bonus != avarice$previousBonus) { avarice$previousBonus = bonus; result.setReturnValue(true); }
    }
}
