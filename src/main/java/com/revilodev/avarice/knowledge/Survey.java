package com.revilodev.avarice.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.dungeon.*;
import com.revilodev.avarice.network.SurveyPayload;
import com.revilodev.avarice.registry.AvariceItems;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.saveddata.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "avarice")
public final class Survey extends SavedData {
    private static final Codec<Map<UUID, Discovery>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Discovery.CODEC);
    private static final SavedDataType<Survey> TYPE = new SavedDataType<>(Identifier.parse("avarice:survey"),
            () -> new Survey(Map.of()), CODEC.xmap(Survey::new, data -> data.players));
    private final Map<UUID, Discovery> players;
    private final Set<UUID> sent = new HashSet<>();
    private Survey(Map<UUID, Discovery> players) { this.players = new HashMap<>(players); }
    private static Survey get(ServerPlayer player) { return player.level().getServer().getDataStorage().computeIfAbsent(TYPE); }

    public record Room(int x, int y, int z, int endX, int endY, int endZ) {
        public static final Codec<Room> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Room::x), Codec.INT.fieldOf("y").forGetter(Room::y), Codec.INT.fieldOf("z").forGetter(Room::z),
                Codec.INT.fieldOf("end_x").forGetter(Room::endX), Codec.INT.fieldOf("end_y").forGetter(Room::endY), Codec.INT.fieldOf("end_z").forGetter(Room::endZ)
        ).apply(i, Room::new));
        public boolean contains(BlockPos pos) { return pos.getX() >= x && pos.getX() <= endX && pos.getY() >= y && pos.getY() <= endY && pos.getZ() >= z && pos.getZ() <= endZ; }
    }
    public record Discovery(String floor, List<Room> rooms) {
        public static final Codec<Discovery> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("floor").forGetter(Discovery::floor), Room.CODEC.listOf().fieldOf("rooms").forGetter(Discovery::rooms)
        ).apply(i, Discovery::new));
        public Discovery { rooms = List.copyOf(rooms); }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            compass(player);
            var data = get(player);
            var run = DungeonRunManager.get(event.getServer()).findActiveRun(player.getUUID()).orElse(null);
            if (!Research.knows(player, Knowledge.MAP) || run == null || run.status() != DungeonRunStatus.ACTIVE
                    || !player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) {
                if (data.sent.remove(player.getUUID())) PacketDistributor.sendToPlayer(player, new SurveyPayload("{}"));
                continue;
            }
            String key = run.runId() + "/" + run.currentFloor();
            var old = data.players.get(player.getUUID());
            var rooms = new ArrayList<Room>(old != null && old.floor().equals(key) ? old.rooms() : List.of());
            for (var room : FloorBuilder.mapRooms(player.level(), run.runId(), run.currentFloor()))
                if (room.contains(player.blockPosition()) && !rooms.contains(room)) rooms.add(room);
            var discovery = new Discovery(key, rooms);
            if (!discovery.equals(old) || !data.sent.contains(player.getUUID())) {
                data.players.put(player.getUUID(), discovery); data.setDirty(); data.sent.add(player.getUUID());
                PacketDistributor.sendToPlayer(player, new SurveyPayload(Discovery.CODEC.encodeStart(JsonOps.INSTANCE, discovery).getOrThrow().toString()));
            }
        }
    }

    private static void compass(ServerPlayer player) {
        var held = List.of(player.getMainHandItem(), player.getOffhandItem()).stream()
                .filter(stack -> stack.is(AvariceItems.HUNTERS_COMPASS.get())).toList();
        if (held.isEmpty()) return;
        Optional<GlobalPos> target = Optional.empty();
        if (Research.knows(player, Knowledge.COMPASS)) {
            var mob = player.level().getEntities(EntityTypeTest.forClass(Mob.class), Mob::isAlive).stream()
                    .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
            if (mob != null) target = Optional.of(GlobalPos.of(player.level().dimension(), mob.blockPosition()));
        }
        var tracker = new LodestoneTracker(target, false);
        for (var stack : held) stack.set(DataComponents.LODESTONE_TRACKER, tracker);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }
    public static void logout(ServerPlayer player) { get(player).sent.remove(player.getUUID()); }
}
