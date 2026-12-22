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
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final private java.util.EnumMap<net.revilodev.aura.skills.SkillId, Integer> levels;
    @Unique private int avarice$previousBonus;
    @Inject(method = "level", at = @At("RETURN"), cancellable = true)
    private void deckLevel(net.revilodev.aura.skills.SkillId id, CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(result.getReturnValue() + DeckEffects.ranks(this, id.name()));
    }
    @Inject(method = "consumeModifiersDirty", at = @At("RETURN"), cancellable = true)
    private void deckChanged(CallbackInfoReturnable<Boolean> result) {
        int bonus = DeckEffects.revision(this);
        if (bonus != avarice$previousBonus) { avarice$previousBonus = bonus; result.setReturnValue(true); }
    }
    @org.spongepowered.asm.mixin.injection.Redirect(method = {"serialize", "serializeNBT", "tryUpgrade(Lnet/revilodev/aura/skills/SkillId;Z)Z", "tryDowngrade(Lnet/revilodev/aura/skills/SkillId;Z)Z", "adminAddLevel", "canDowngrade", "canUnlock"},
            at = @At(value = "INVOKE", target = "Lnet/revilodev/aura/skills/PlayerSkills;level(Lnet/revilodev/aura/skills/SkillId;)I"))
    private int baseLevel(PlayerSkills data, net.revilodev.aura.skills.SkillId id) { return levels.getOrDefault(id, 0); }
}
