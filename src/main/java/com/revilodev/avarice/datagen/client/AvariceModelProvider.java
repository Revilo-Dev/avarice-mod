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
    private static final Material GATEWAY_TEXTURE = new Material(Identifier.withDefaultNamespace("block/crying_obsidian"));

    public AvariceModelProvider(PackOutput output) {
        super(output, Avarice.MODID);
    }

    @Override
    protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
        blockModels.createTrivialBlock(AvariceBlocks.DAYLIGHT.get(), TexturedModel.CUBE_TOP.updateTexture(mapping -> mapping
                .put(TextureSlot.SIDE, new Material(Identifier.withDefaultNamespace("block/lodestone_side")))
                .put(TextureSlot.TOP, new Material(Identifier.withDefaultNamespace("block/copper_bulb_lit")))));
        var flat = net.minecraft.client.data.models.model.ModelTemplates.FLAT_ITEM;
        itemModels.generateFlatItem(AvariceItems.POUCH.get(), Items.BUNDLE, flat);
        itemModels.generateFlatItem(AvariceItems.POUCH_8.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/pouch_red"), flat);
        itemModels.generateFlatItem(AvariceItems.POUCH_16.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/pouch_blue"), flat);
        itemModels.generateFlatItem(AvariceItems.POUCH_32.get(), Identifier.fromNamespaceAndPath(Avarice.MODID, "item/pouch_purple"), flat);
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
        blockModels.createTrivialBlock(AvariceBlocks.STASH.get(), TexturedModel.CUBE.updateTexture(
                mapping -> mapping.put(TextureSlot.ALL, new Material(Identifier.withDefaultNamespace("block/blue_shulker_box")))));
        blockModels.createTrivialBlock(AvariceBlocks.TEST_CRAFTER.get(), TexturedModel.CUBE.updateTexture(
                mapping -> mapping.put(TextureSlot.ALL, new Material(Identifier.withDefaultNamespace("block/crafting_table_side")))));
        blockModels.createTrivialBlock(AvariceBlocks.ROOM_CONTROLLER.get(), TexturedModel.CUBE.updateTexture(
                mapping -> mapping.put(TextureSlot.ALL, new Material(Identifier.fromNamespaceAndPath("avarice", "block/dev/structure")))));
        markerModels(blockModels);
        blockModels.createAirLikeBlock(AvariceBlocks.DUNGEON_SPACE.get(), Items.BARRIER);
        itemModels.generateFlatItem(AvariceItems.DUNGEON_SPACE.get(), Items.BARRIER, flat);
        blockModels.createTrivialBlock(
                AvariceBlocks.DUNGEON_GATEWAY.get(),
                TexturedModel.CUBE.updateTexture(mapping -> mapping.put(TextureSlot.ALL, GATEWAY_TEXTURE))
        );
        blockModels.createTrivialBlock(
                AvariceBlocks.DUNGEON_EXIT.get(),
                TexturedModel.CUBE.updateTexture(mapping -> mapping.put(TextureSlot.ALL, new Material(Identifier.withDefaultNamespace("block/crying_obsidian"))))
        );
        blockModels.createTrivialBlock(
                AvariceBlocks.NEXT_FLOOR.get(),
                TexturedModel.CUBE.updateTexture(mapping -> mapping.put(TextureSlot.ALL,
                        new Material(Identifier.fromNamespaceAndPath(Avarice.MODID, "block/next_floor"))))
        );
    }

    @Override
    protected Stream<? extends Holder<Block>> getKnownBlocks() {
        return Stream.of(AvariceBlocks.DUNGEON_GATEWAY, AvariceBlocks.DUNGEON_EXIT, AvariceBlocks.NEXT_FLOOR, AvariceBlocks.STASH, AvariceBlocks.ARCHIVE, AvariceBlocks.DAYLIGHT, AvariceBlocks.TEST_CRAFTER, AvariceBlocks.ROOM_CONTROLLER, AvariceBlocks.ROOM_MARKER, AvariceBlocks.DUNGEON_SPACE);
    }

    @Override
    protected Stream<? extends Holder<Item>> getKnownItems() {
        return Stream.concat(AvariceItems.MATERIALS.stream(), Stream.of(AvariceItems.DUNGEON_GATEWAY, AvariceItems.DUNGEON_EXIT, AvariceItems.NEXT_FLOOR, AvariceItems.STASH, AvariceItems.ARCHIVE, AvariceItems.POUCH, AvariceItems.POUCH_8, AvariceItems.POUCH_16, AvariceItems.POUCH_32,
                AvariceItems.COIN_PILE, AvariceItems.KNOWLEDGE_BOOK, AvariceItems.KNOWLEDGE_BOOK_BLOCK, AvariceItems.LOOT_CRATE, AvariceItems.DAYLIGHT, AvariceItems.TEST_CRAFTER, AvariceItems.ROOM_CONTROLLER, AvariceItems.DUNGEON_SPACE));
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
