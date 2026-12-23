package com.revilodev.avarice.dungeon;

import java.util.List;
import net.revilodev.aura.skills.PlayerSkills;
import net.revilodev.aura.skills.SkillId;
import net.revilodev.aura.abilities.PlayerAbilities;
import net.revilodev.aura.abilities.AbilityId;

public final class DeckChecks {
    private DeckChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    public static void check(net.minecraft.gametest.framework.GameTestHelper helper) {
        var skills = new PlayerSkills();
        skills.adminAddLevel(SkillId.STRENGTH, 2);
        DeckEffects.bind(skills, List.of(new DungeonDeck.Card(DungeonDeck.Rarity.COMMON, DungeonDeck.CardType.SKILLS, DungeonDeck.CardType.ENEMY_DAMAGE, "STRENGTH")), DungeonDeck.CardType.SKILLS);
        require(skills.level(SkillId.STRENGTH) == 3, "targeted skill bonus was not applied");
        require(skills.level(SkillId.AGILITY) == 0, "skill bonus affected another skill");
        require(skills.serializeNBT().getCompoundOrEmpty("l").getIntOr("STRENGTH", 0) == 2, "temporary skill rank entered saved progression");
        require(skills.tryUpgrade(SkillId.STRENGTH, true), "buffed skill could not be upgraded");
        require(skills.level(SkillId.STRENGTH) == 4, "upgrading a buffed skill produced level " + skills.level(SkillId.STRENGTH));
        DeckEffects.bind(skills, List.of(), DungeonDeck.CardType.SKILLS);
        require(skills.level(SkillId.STRENGTH) == 3, "skill bonus did not clear");
        var abilities = new PlayerAbilities();
        abilities.setRank(AbilityId.FIRE, 1);
        DeckEffects.bind(abilities, List.of(new DungeonDeck.Card(DungeonDeck.Rarity.LEGENDARY, DungeonDeck.CardType.MASTERY, null, "FIRE")), DungeonDeck.CardType.MASTERY);
        require(abilities.rank(AbilityId.FIRE) == 2, "targeted ability bonus was not applied");
        require(abilities.rank(AbilityId.ICE) == 0, "ability bonus affected another ability");
        require(abilities.serializeNBT().getCompoundOrEmpty("ranks").getIntOr("FIRE", 0) == 1, "temporary ability rank entered saved progression");
        require(abilities.tryUpgrade(AbilityId.FIRE, true), "buffed ability could not be upgraded");
        require(abilities.rank(AbilityId.FIRE) == 3, "upgrading a buffed ability made temporary ranks permanent");
        DeckEffects.bind(abilities, List.of(), DungeonDeck.CardType.MASTERY);
        require(abilities.rank(AbilityId.FIRE) == 2, "ability bonus did not clear");
        var level = helper.getLevel();
        var origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var markerPos = origin.offset(0, 1, 0);
        level.setBlock(markerPos, com.revilodev.avarice.registry.AvariceBlocks.ROOM_MARKER.get().defaultBlockState(), 3);
        var editor = (com.revilodev.avarice.world.block.RoomEditData) level.getBlockEntity(markerPos);
        editor.setMarker(new com.revilodev.avarice.room.RoomMarker(com.revilodev.avarice.room.RoomMarkerType.CONNECTION,
                0, 0, 0, "north", "", "door", 1, 2, 0, 0, "any", 25, true));
        var capture = new com.revilodev.avarice.room.RoomCapture(level,
                new com.revilodev.avarice.room.Selection(markerPos, markerPos.above()), com.revilodev.avarice.world.block.RoomEditData.Controller.DEFAULT);
        while (!capture.advance()) { }
        require(capture.snapshot().definition().markers().getFirst().locked(), "structure capture lost the door lock setting");
        level.setBlock(markerPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        var crate = origin.offset(2, 1, 2);
        var gate = origin.offset(4, 1, 2);
        var definition = new com.revilodev.avarice.room.RoomDefinition(1, "keys-check", com.revilodev.avarice.room.RoomType.ROOM,
                7, 6, 7, 0, 0, 0, List.of("minecraft:stone"), List.of(), List.of(com.revilodev.avarice.room.RoomRotation.NONE), List.of(), 1);
        var room = new com.revilodev.avarice.room.RoomPlacement(new com.revilodev.avarice.room.RoomSnapshot(definition, List.of()), origin, com.revilodev.avarice.room.RoomRotation.NONE);
        var plan = new FloorKeys.Plan(List.of(new FloorKeys.Lock("test-boss", List.of(gate.asLong()))), List.of(room), List.of(crate), List.of());
        level.setBlock(crate.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(crate, com.revilodev.avarice.registry.AvariceBlocks.LOOT_CRATE.get().defaultBlockState(), 3);
        var run = java.util.UUID.randomUUID();
        FloorKeys.install(level, run, 1, plan, List.of(new FloorKeys.Site(crate, false)), 812);
        require(FloorKeys.locked(level, gate), "key door was not registered");
        require(level.getBlockState(gate).is(net.minecraft.world.level.block.Blocks.IRON_BARS), "key door was not placed");
        var encoded = FloorKeys.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, FloorKeys.get(level)).getOrThrow();
        var stored = com.google.gson.JsonParser.parseString(encoded.getAsString()).getAsJsonObject().getAsJsonObject(run.toString());
        require(stored.getAsJsonObject("crates").get(Long.toString(crate.asLong())).getAsInt() == 1, "guaranteed key was not assigned to its crate");
        require(stored.getAsJsonArray("locks").size() == 1, "key door was not persisted");
        var restored = FloorKeys.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow();
        require(encoded.equals(FloorKeys.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, restored).getOrThrow()), "key state changed during save round trip");
        var entrant = (net.minecraft.server.level.ServerPlayer)helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var doorMarker = new com.revilodev.avarice.room.RoomMarker(com.revilodev.avarice.room.RoomMarkerType.CONNECTION, 0, 1, 3, "west", "", "door", 1, 2);
        var entryDef = new com.revilodev.avarice.room.RoomDefinition(1, "entry-clearance-check", com.revilodev.avarice.room.RoomType.ROOM,
                7, 6, 7, 0, 0, 0, List.of("minecraft:air"), List.of(doorMarker), List.of(com.revilodev.avarice.room.RoomRotation.NONE), List.of(), 1);
        var entryRoom = new com.revilodev.avarice.room.RoomPlacement(new com.revilodev.avarice.room.RoomSnapshot(entryDef, List.of()), origin, com.revilodev.avarice.room.RoomRotation.NONE);
        entrant.setPos(origin.getX() + .5, origin.getY() + 1, origin.getZ() + 3.5);
        require(!com.revilodev.avarice.room.RoomCombat.inside(entryRoom, entrant), "doorway boundary activated combat");
        entrant.setPos(origin.getX() + 3.5, origin.getY() + 1, origin.getZ() + 3.5);
        require(com.revilodev.avarice.room.RoomCombat.inside(entryRoom, entrant), "fully entered player did not activate combat");
        FloorKeys.clear(level, run);
        require(!FloorKeys.locked(level, gate), "run reset left a stale key lock");
        level.setBlock(gate, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(crate, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
    }
}
