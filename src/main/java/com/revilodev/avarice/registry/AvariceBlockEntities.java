package com.revilodev.avarice.registry;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.world.block.DaylightEmitter;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AvariceBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Avarice.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DaylightEmitter>> DAYLIGHT =
            TYPES.register("daylight_generator", () -> new BlockEntityType<>(DaylightEmitter::new, AvariceBlocks.DAYLIGHT.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.revilodev.avarice.world.block.RoomEditData>> ROOM_EDIT =
            TYPES.register("room_edit", () -> new BlockEntityType<>(com.revilodev.avarice.world.block.RoomEditData::new,
                    AvariceBlocks.ROOM_CONTROLLER.get(), AvariceBlocks.MINI_CONTROLLER.get(), AvariceBlocks.ROOM_MARKER.get()));

    private AvariceBlockEntities() { }
}
