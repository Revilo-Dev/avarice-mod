package com.revilodev.avarice.mixin;

import com.revilodev.avarice.client.ui.DungeonWaveScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Optional;

@Pseudo
@Mixin(targets = "mezz.jei.library.gui.helpers.ScreenHelper", remap = false)
public abstract class JeiScreenMixin {
    @Inject(method = "getGuiProperties", at = @At("HEAD"), cancellable = true, require = 0)
    private void selection(Screen screen, CallbackInfoReturnable<Optional<?>> result) {
        if (screen instanceof com.revilodev.avarice.client.ui.SkillsScreen || screen instanceof com.revilodev.avarice.client.ui.KnowledgeScreen || screen instanceof com.revilodev.avarice.client.ui.QuestsScreen || screen instanceof DungeonWaveScreen || screen instanceof com.revilodev.avarice.client.ui.DeckScreen) result.setReturnValue(Optional.empty());
    }
}
