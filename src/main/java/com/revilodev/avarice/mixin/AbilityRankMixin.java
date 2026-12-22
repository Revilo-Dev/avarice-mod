package com.revilodev.avarice.mixin;

import com.revilodev.avarice.dungeon.DeckEffects;
import net.revilodev.aura.abilities.PlayerAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerAbilities.class, remap = false)
public abstract class AbilityRankMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final private java.util.EnumMap<net.revilodev.aura.abilities.AbilityId, Integer> ranks;
    @Inject(method = "rank", at = @At("RETURN"), cancellable = true)
    private void deckRank(net.revilodev.aura.abilities.AbilityId id, CallbackInfoReturnable<Integer> result) {
        if (result.getReturnValue() > 0) result.setReturnValue(result.getReturnValue() + DeckEffects.ranks(this, id.name()));
    }
    @org.spongepowered.asm.mixin.injection.Redirect(method = {"serialize", "serializeNBT", "tryUpgrade(Lnet/revilodev/aura/abilities/AbilityId;Z)Z", "tryDowngrade(Lnet/revilodev/aura/abilities/AbilityId;Z)Z", "canUpgrade(Lnet/revilodev/aura/abilities/AbilityId;Z)Z", "canDowngrade", "upgradeCost"},
            at = @At(value = "INVOKE", target = "Lnet/revilodev/aura/abilities/PlayerAbilities;rank(Lnet/revilodev/aura/abilities/AbilityId;)I"))
    private int baseRank(PlayerAbilities data, net.revilodev.aura.abilities.AbilityId id) { return ranks.getOrDefault(id, 0); }
}
