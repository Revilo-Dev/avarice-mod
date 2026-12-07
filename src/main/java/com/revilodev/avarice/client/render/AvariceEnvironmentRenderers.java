package com.revilodev.avarice.client.render;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.registry.AvariceBlockEntities;
import com.revilodev.avarice.network.ClientDaylight;
import com.revilodev.avarice.world.AvariceDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.ARGB;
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
    }

    @SubscribeEvent
    public static void registerBlockRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(AvariceBlockEntities.DAYLIGHT.get(), DaylightBeam::new);
    }

    @SubscribeEvent
    public static void afterSky(RenderLevelStageEvent.AfterSky event) {
        AbyssSkyboxRenderer.shade(event.getLevelRenderState(), event.getModelViewMatrix());
        var first = com.revilodev.avarice.network.ClientRoomSelection.first();
        var second = com.revilodev.avarice.network.ClientRoomSelection.second();
        if (first != null && second != null) {
            var min = new net.minecraft.core.BlockPos(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ()));
            var max = new net.minecraft.core.BlockPos(Math.max(first.getX(), second.getX()), Math.max(first.getY(), second.getY()), Math.max(first.getZ(), second.getZ()));
            try (var ignored = event.getLevelRenderer().collectPerFrameRenderThreadGizmos()) {
                Gizmos.cuboid(new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1.0, max.getY() + 1.0, max.getZ() + 1.0), GizmoStyle.stroke(ARGB.colorFromFloat(0.9F, 0.1F, 0.9F, 1.0F), 3.0F)).setAlwaysOnTop();
            }
        }
    }

    @SubscribeEvent
    public static void fogDistance(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE) return;
        float daylight = daylight(event.getPartialTick());
        if (daylight <= 0) return;
        float range = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F;
        event.setNearPlaneDistance(Mth.lerp(daylight, event.getNearPlaneDistance(), range));
        event.setFarPlaneDistance(Mth.lerp(daylight, event.getFarPlaneDistance(), range + 32));
    }

    private static float daylight(float partialTick) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(AvariceDimensions.ABYSS)) return 0;
        return DaylightBeam.smooth(0.25F, 1, ClientDaylight.current().phase(level.getGameTime(), partialTick));
    }
}
