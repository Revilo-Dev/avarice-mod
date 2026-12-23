package com.revilodev.avarice.datagen.client;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.room.RoomMarkerType;
import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.registry.AvariceItems;
import com.revilodev.avarice.world.block.RoomMarkerBlock;
import java.util.stream.Stream;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Holder;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

public final class AvariceModelProvider extends ModelProvider {

    public AvariceModelProvider(PackOutput output) {
        super(output, Avarice.MODID);
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        blockModels.createTrivialBlock(AvariceBlocks.DAYLIGHT.get(), TexturedModel.CUBE_TOP.updateTexture(mapping -> mapping
                .put(TextureSlot.SIDE, new Material(Identifier.withDefaultNamespace("block/lodestone_side")))
                .put(TextureSlot.TOP, new Material(Identifier.withDefaultNamespace("block/copper_bulb_lit")))));
        var flat = net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM;
        itemModels.generateFlatItem(AvariceItems.POUCH.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/utility/pouch/pouch"), flat);
        itemModels.generateFlatItem(AvariceItems.POUCH_8.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/utility/pouch/pouch_red"), flat);
        itemModels.generateFlatItem(AvariceItems.POUCH_16.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/utility/pouch/pouch_blue"), flat);
        itemModels.generateFlatItem(AvariceItems.POUCH_32.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/utility/pouch/pouch_purple"), flat);
        itemModels.generateFlatItem(AvariceItems.KNOWLEDGE_BOOK.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/loot/knowledge_book"), flat);
        for (var item : AvariceItems.MATERIALS) {
            String path = item.getId().getPath();
            String texture = switch (path) {
                case "metal_ingot", "scrap_metal" -> "item/metal/" + path;
                case "prismatic_shard" -> "item/loot/prismatic-shard";
                default -> "item/loot/" + path;
            };
            itemModels.generateFlatItem(item.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, texture), flat);
        }
        blockModels.createTrivialBlock(AvariceBlocks.ARCHIVE.get(), TexturedModel.CUBE.updateTexture(
                mapping -> mapping.put(TextureSlot.ALL, new Material(Identifier.withDefaultNamespace("block/chiseled_bookshelf_occupied")))));
        blockModels.createTrivialBlock(AvariceBlocks.STASH.get(), TexturedModel.CUBE_BOTTOM_TOP.updateTexture(mapping -> mapping
                .put(TextureSlot.SIDE, new Material(Identifier.parse("avarice:block/stash/side-stash")))
                .put(TextureSlot.TOP, new Material(Identifier.parse("avarice:block/stash/top-stash")))
                .put(TextureSlot.BOTTOM, new Material(Identifier.parse("avarice:block/stash/bottom-stash")))));
        blockModels.createTrivialBlock(AvariceBlocks.ROOM_CONTROLLER.get(), TexturedModel.CUBE.updateTexture(
                mapping -> mapping.put(TextureSlot.ALL, new Material(Identifier.fromNamespaceAndPath("avarice", "block/dev/structure")))));
        markerModels(blockModels);
        blockModels.createAirLikeBlock(AvariceBlocks.DUNGEON_SPACE.get(), Items.BARRIER);
        itemModels.generateFlatItem(AvariceItems.DUNGEON_SPACE.get(), Items.BARRIER, flat);
        for (var portal : java.util.List.of(AvariceBlocks.DUNGEON_GATEWAY, AvariceBlocks.DUNGEON_EXIT, AvariceBlocks.NEXT_FLOOR, AvariceBlocks.EARLY_EXIT)) {
            blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(portal.get()).with(
                    PropertyDispatch.initial(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS)
                            .select(net.minecraft.core.Direction.Axis.X, BlockModelGenerators.plainVariant(Identifier.parse("avarice:block/tower_portal_ns")))
                            .select(net.minecraft.core.Direction.Axis.Z, BlockModelGenerators.plainVariant(Identifier.parse("avarice:block/tower_portal_ew")))));
            blockModels.registerSimpleItemModel(portal.get(), Identifier.parse("avarice:block/tower_portal_ns"));
        }
    }

    @Override
    protected Stream<? extends Holder<Block>> getKnownBlocks() {
        return Stream.of(AvariceBlocks.DUNGEON_GATEWAY, AvariceBlocks.DUNGEON_EXIT, AvariceBlocks.NEXT_FLOOR, AvariceBlocks.EARLY_EXIT, AvariceBlocks.STASH, AvariceBlocks.ARCHIVE, AvariceBlocks.DAYLIGHT, AvariceBlocks.ROOM_CONTROLLER, AvariceBlocks.ROOM_MARKER, AvariceBlocks.DUNGEON_SPACE);
    }

    @Override
    protected Stream<? extends Holder<Item>> getKnownItems() {
        return Stream.concat(AvariceItems.MATERIALS.stream(), Stream.of(AvariceItems.DUNGEON_GATEWAY, AvariceItems.DUNGEON_EXIT, AvariceItems.NEXT_FLOOR, AvariceItems.EARLY_EXIT, AvariceItems.STASH, AvariceItems.ARCHIVE, AvariceItems.POUCH, AvariceItems.POUCH_8, AvariceItems.POUCH_16, AvariceItems.POUCH_32,
                AvariceItems.COIN_PILE, AvariceItems.KNOWLEDGE_BOOK, AvariceItems.KNOWLEDGE_BOOK_BLOCK, AvariceItems.LOOT_CRATE, AvariceItems.DAYLIGHT, AvariceItems.ROOM_CONTROLLER, AvariceItems.DUNGEON_SPACE));
    }

    private static void markerModels(BlockModelGenerators blockModels) {
        var marker = AvariceBlocks.ROOM_MARKER.get();
        var models = new java.util.EnumMap<RoomMarkerType, Identifier>(RoomMarkerType.class);
        for (var type : RoomMarkerType.values()) {
            String texture = switch (type) {
                case CONNECTION -> "connection";
                case POINT_OF_INTEREST -> "poi";
                case LOOT_SPAWN, CHEST_SPAWN -> "chest";
                case MOB_SPAWN -> "mob";
                case SUBSTRUCTURE_SPAWN -> "coin";
            };
            models.put(type, ModelTemplates.CUBE_ALL.createWithSuffix(marker, "_" + type.getSerializedName(),
                    TextureMapping.cube(new Material(Identifier.fromNamespaceAndPath(Avarice.MODID, "block/dev/" + texture))),
                    blockModels.modelOutput));
        }
        blockModels.blockStateOutput.accept(MultiVariantGenerator.dispatch(marker)
                .with(PropertyDispatch.initial(RoomMarkerBlock.TYPE).generate(type -> BlockModelGenerators.plainVariant(models.get(type)))));
    }
}
