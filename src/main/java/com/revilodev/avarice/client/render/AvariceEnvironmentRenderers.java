package com.revilodev.avarice.client.render;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.registry.AvariceBlockEntities;
import com.revilodev.avarice.network.ClientDaylight;
import com.revilodev.avarice.world.AvariceDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Avarice.MODID, value = Dist.CLIENT)
public final class AvariceEnvironmentRenderers {
    private static final Identifier ABYSS_SKYBOX = Identifier.fromNamespaceAndPath(Avarice.MODID, "abyss");

    private AvariceEnvironmentRenderers() { }

    @SubscribeEvent
    public static void registerSkybox(RegisterCustomEnvironmentEffectRendererEvent event) {
        event.registerSkyboxRenderer(ABYSS_SKYBOX, new AbyssSkyboxRenderer());
    }

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(AbyssSkyboxRenderer.PIPELINE);
        event.registerPipeline(AbyssSkyboxRenderer.DAYLIGHT_PIPELINE);
    }

    @SubscribeEvent
    public static void registerBlockRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(AvariceBlockEntities.DAYLIGHT.get(), DaylightBeam::new);
    }

    @SubscribeEvent
    public static void afterSky(RenderLevelStageEvent.AfterSky event) {
        AbyssSkyboxRenderer.shade(event.getLevelRenderState(), event.getModelViewMatrix());
    }

    @SubscribeEvent
    public static void fogDistance(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.ATMOSPHERIC) return;
        float daylight = daylight(event.getPartialTick());
        if (daylight <= 0) return;
        float range = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F;
        event.setNearPlaneDistance(Mth.lerp(daylight, event.getNearPlaneDistance(), range * .55F));
        event.setFarPlaneDistance(Mth.lerp(daylight, event.getFarPlaneDistance(), range * .9F));
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float daylight = daylight(event.getPartialTick());
        if (daylight <= 0) return;
        event.setRed(Mth.lerp(daylight, event.getRed(), .73F));
        event.setGreen(Mth.lerp(daylight, event.getGreen(), .87F));
        event.setBlue(Mth.lerp(daylight, event.getBlue(), 1.0F));
    }

    private static float daylight(float partialTick) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(AvariceDimensions.ABYSS)) return 0;
        if (Minecraft.getInstance().getCameraEntity() instanceof net.minecraft.world.entity.LivingEntity entity
                && (entity.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                || entity.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS))) return 0;
        return DaylightBeam.smooth(0.25F, 1, ClientDaylight.current().phase(level.getGameTime(), partialTick));
    }
}
