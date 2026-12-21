package com.revilodev.avarice.mixin;

import com.revilodev.avarice.dungeon.DeckEffects;
import net.revilodev.aura.abilities.PlayerAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerAbilities.class, remap = false)
public abstract class AbilityRankMixin {
    @Inject(method = "rank", at = @At("RETURN"), cancellable = true)
    private void deckRank(CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValue() > 0) result.setReturnValue(result.getReturnValue() + DeckEffects.ranks(this));
    }
}
