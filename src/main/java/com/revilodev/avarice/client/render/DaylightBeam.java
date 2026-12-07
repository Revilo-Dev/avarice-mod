package com.revilodev.avarice.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.revilodev.avarice.network.ClientDaylight;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.world.block.DaylightEmitter;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class DaylightBeam implements BlockEntityRenderer<DaylightEmitter, DaylightBeam.State> {
    public DaylightBeam(BlockEntityRendererProvider.Context context) { }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }
    @Override public int getViewDistance() { return 160; }

    @Override
    public void extractRenderState(DaylightEmitter block, State state, float partial, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(block, state, partial, camera, overlay);
        state.strength = 0;
        var level = block.getLevel();
        var daylight = ClientDaylight.current();
        if (level == null || !level.dimension().equals(AvariceDimensions.ABYSS)
                || !block.getBlockPos().equals(daylight.source())) return;
        float phase = daylight.phase(level.getGameTime(), partial);
        float charge = smooth(0.035F, 0.17F, phase);
        state.strength = charge;
        state.height = Math.max(1, (int) (384 * smooth(0.08F, 0.31F, phase)));
        state.time = Math.floorMod(level.getGameTime(), 40) + partial;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        if (state.strength < 0.015F) return;
        float pulse = 0.87F + 0.13F * Mth.sin(state.time * 0.31415927F);
        float radius = state.strength * pulse;
        pose.pushPose();
        pose.translate(0, 0.75F, 0);
        BeaconRenderer.submitBeaconBeam(pose, nodes, BeaconRenderer.BEAM_LOCATION,
                1.5F, state.time, 0, state.height, 0xfffff2bc, 0.13F * radius, 0.25F * radius);
        BeaconRenderer.submitBeaconBeam(pose, nodes, BeaconRenderer.BEAM_LOCATION,
                0.72F, -state.time, 0, state.height, 0xfff5ad46, 0.035F * radius, 0.43F * radius);
        BeaconRenderer.submitBeaconBeam(pose, nodes, BeaconRenderer.BEAM_LOCATION,
                2.4F, state.time * 0.55F, 0, state.height, 0xffffd76a, 0.018F * radius, 0.12F * radius);
        pose.popPose();
    }

    static float smooth(float start, float end, float value) {
        float t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static final class State extends BlockEntityRenderState {
        float strength;
        float time;
        int height;
    }
}
