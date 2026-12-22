package com.revilodev.avarice.client.render;

import com.google.common.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.revilodev.aura.effect.CodexMobEffects;

@EventBusSubscriber(modid = "avarice", value = Dist.CLIENT)
public final class RampageIcon {
    private static final ContextKey<Boolean> ACTIVE = new ContextKey<>(Identifier.parse("avarice:rampage_icon"));
    private static final RenderType ICON = RenderType.create("avarice_rampage_icon", RenderSetup.builder(RenderPipelines.ENTITY_TRANSLUCENT)
            .withTexture("Sampler0", Identifier.parse("aura:textures/gui/abilities/rampage.png")).useLightmap().useOverlay().createRenderSetup());
    private RampageIcon() { }
    @SubscribeEvent public static void register(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() { },
                (entity, state) -> state.setRenderData(ACTIVE, entity instanceof Mob && (entity.hasEffect(CodexMobEffects.RAMPAGING) || entity.hasEffect(CodexMobEffects.SINGULARITY_RAMPAGE))));
    }
    @SubscribeEvent public static void render(RenderLivingEvent.Post<?, ?, ?> event) {
        var state = event.getRenderState();
        if (!Boolean.TRUE.equals(state.getRenderData(ACTIVE)) || state.distanceToCameraSq > 4096) return;
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0, state.boundingBoxHeight + .9, 0);
        pose.rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        pose.scale(.55F, -.55F, .55F);
        event.getSubmitNodeCollector().submitCustomGeometry(pose, ICON, (matrix, vertices) -> {
            vertices.addVertex(matrix, -.5F, -.5F, 0).setColor(-1).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix, 0, 0, 1);
            vertices.addVertex(matrix, .5F, -.5F, 0).setColor(-1).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix, 0, 0, 1);
            vertices.addVertex(matrix, .5F, .5F, 0).setColor(-1).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix, 0, 0, 1);
            vertices.addVertex(matrix, -.5F, .5F, 0).setColor(-1).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix, 0, 0, 1);
        });
        pose.popPose();
    }
}
