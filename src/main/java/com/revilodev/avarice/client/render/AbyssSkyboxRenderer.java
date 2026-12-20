package com.revilodev.avarice.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.network.ClientDaylight;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.joml.Vector3f;

public final class AbyssSkyboxRenderer implements CustomSkyboxRenderer {
    static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(id("pipeline/abyss_mist"))
            .withVertexShader(id("core/abyss_mist"))
            .withFragmentShader(id("core/abyss_mist"))
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    static final RenderPipeline DAYLIGHT_PIPELINE = RenderPipeline.builder()
            .withLocation(id("pipeline/daylight_sky")).withVertexShader(id("core/abyss_mist"))
            .withFragmentShader(id("core/daylight_clouds"))
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false).build();
    private static final long STARTED = System.nanoTime();

    @Override
    public boolean renderSky(LevelRenderState levelRenderState, SkyRenderState skyRenderState, Matrix4fc modelViewMatrix, GpuBufferSlice skyFog) {
        boolean active = usesMist(Minecraft.getInstance());
        if (active) {
            skyRenderState.shouldRenderDarkDisc = false;
        }
        return active;
    }

    static void shade(LevelRenderState levelRenderState, Matrix4fc modelViewMatrix) {
        var client = Minecraft.getInstance();
        if (!usesMist(client)) return;
        var daylight = ClientDaylight.current();
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean abyss = client.level.dimension().equals(AvariceDimensions.ABYSS);
        float phase = abyss ? daylight.phase(client.level.getGameTime(), partial) : 0.0F;
        var target = client.gameRenderer.mainRenderTarget();
        var camera = levelRenderState.cameraRenderState;
        var projection = camera.projectionMatrix;
        float seconds = (float) ((System.nanoTime() - STARTED) * 1.0e-9);
        // use the camera projection before movement bob is applied
        var atmosphere = new Vector4f(1.0F / projection.m00(), 1.0F / projection.m11(), phase, seconds);
        var source = abyss ? daylight.source() : net.minecraft.core.BlockPos.ZERO;
        var beam = new Vector3f((float) (source.getX() + 0.5 - camera.pos.x),
                (float) Math.max(28, source.getY() + 82 - camera.pos.y),
                (float) (source.getZ() + 0.5 - camera.pos.z)).normalize();
        var matrix = new Matrix4f(modelViewMatrix).setTranslation(beam);
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(matrix, atmosphere);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Abyss mist", target.getColorTextureView(), Optional.empty(),
                null, OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(DAYLIGHT_PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.draw(3, 1, 0, 0);
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.draw(3, 1, 0, 0);
        }
    }

    private static boolean usesMist(Minecraft client) {
        return client.level != null && (client.level.dimension().equals(AvariceDimensions.ABYSS)
                || client.level.dimension().equals(AvariceDimensions.DUNGEON));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("avarice", path);
    }
}
