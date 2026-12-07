package com.revilodev.avarice.client.ui;

import com.revilodev.avarice.core.reload.AvariceReloads;
import com.revilodev.avarice.core.reload.ReloadManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AvariceUiScreen extends Screen {
    private String status = "- inspector  + reload";

    public AvariceUiScreen() {
        super(Component.literal("Avarice Development UI"));
    }

    @Override
    protected void init() {
        int panelX = width / 2 - 140;
        int panelY = height / 2 - 60;
        addRenderableWidget(new SliceButton(panelX + 12, panelY + 42, 112, 20, Component.literal("Reload UI"), button -> reloadUi()));
        addRenderableWidget(new SliceButton(panelX + 136, panelY + 42, 112, 20, Component.literal("Close"), button -> onClose()));
    }

    public void toggleInspector() {
        status = "Inspector " + (status.startsWith("Inspector enabled") ? "disabled" : "enabled") + " (-)";
    }

    public void reloadUi() {
        applyReload(AvariceReloads.reload(AvariceReloads.UI));
    }

    public void applyReload(ReloadManager.ReloadDiagnostic result) {
        status = result.success() ? "UI configuration reloaded" : "Reload failed: " + result.message();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int panelX = width / 2 - 140;
        int panelY = height / 2 - 60;
        UiTextures.panel(graphics, panelX, panelY, 280, 120);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, title, panelX + 12, panelY + 12, 0xFFFFFFFF, false);
        graphics.text(font, status, panelX + 12, panelY + 28, 0xFFA78BFA, false);
    }
}
