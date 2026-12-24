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

    public record Room(int x, int y, int z, int endX, int endY, int endZ, String kind) {
        public Room(int x, int y, int z, int endX, int endY, int endZ) { this(x, y, z, endX, endY, endZ, "common"); }
        public boolean containsXZ(double px, double pz) { return px >= x && px < endX + 1 && pz >= z && pz < endZ + 1; }
        public static final Codec<Room> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Room::x), Codec.INT.fieldOf("y").forGetter(Room::y), Codec.INT.fieldOf("z").forGetter(Room::z),
                Codec.INT.fieldOf("end_x").forGetter(Room::endX), Codec.INT.fieldOf("end_y").forGetter(Room::endY), Codec.INT.fieldOf("end_z").forGetter(Room::endZ), Codec.STRING.optionalFieldOf("kind", "common").forGetter(Room::kind)
        ).apply(i, Room::new));
        public boolean contains(BlockPos pos) { return pos.getX() >= x && pos.getX() <= endX && pos.getY() >= y && pos.getY() <= endY && pos.getZ() >= z && pos.getZ() <= endZ; }
    }
    public record Link(int x, int z, int endX, int endZ, int width, boolean explored) {
        public Link(int x, int z, int endX, int endZ) { this(x, z, endX, endZ, 3, true); }
        public static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Link::x), Codec.INT.fieldOf("z").forGetter(Link::z),
                Codec.INT.fieldOf("end_x").forGetter(Link::endX), Codec.INT.fieldOf("end_z").forGetter(Link::endZ),
                Codec.INT.optionalFieldOf("width", 3).forGetter(Link::width), Codec.BOOL.optionalFieldOf("explored", true).forGetter(Link::explored)).apply(i, Link::new));
        public Link {
            if (x != endX && z != endZ) throw new IllegalArgumentException("map connections must be orthogonal");
            if (width == 0) width = 3;
            if (width < 1 || width > 64) throw new IllegalArgumentException("invalid map doorway width");
        }
    }
    public record Peer(UUID id, double x, double z, float yaw, int color) {
        public static final Codec<Peer> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Peer::id), Codec.DOUBLE.fieldOf("x").forGetter(Peer::x),
                Codec.DOUBLE.fieldOf("z").forGetter(Peer::z), Codec.FLOAT.fieldOf("yaw").forGetter(Peer::yaw), Codec.INT.optionalFieldOf("color", -1).forGetter(Peer::color)).apply(i, Peer::new));
    }
    public record Discovery(String floor, List<Room> rooms, List<Link> links, List<Peer> peers) {
        public Discovery(String floor, List<Room> rooms) { this(floor, rooms, List.of(), List.of()); }
        public static final Codec<Discovery> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("floor").forGetter(Discovery::floor), Room.CODEC.listOf().fieldOf("rooms").forGetter(Discovery::rooms),
                Link.CODEC.listOf().optionalFieldOf("links", List.of()).forGetter(Discovery::links),
                Peer.CODEC.listOf().optionalFieldOf("peers", List.of()).forGetter(Discovery::peers)
        ).apply(i, Discovery::new));
        public Discovery { rooms = List.copyOf(rooms); links = List.copyOf(links); peers = List.copyOf(peers); }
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
            int floor = PlayerFloors.floor(player, run);
            if (floor < 1) continue;
            String key = run.runId() + "/" + floor;
            var old = data.players.get(player.getUUID());
            var rooms = new ArrayList<Room>();
            for (var room : FloorBuilder.mapRooms(player.level(), run.runId(), floor)) {
                boolean known = old != null && old.floor().equals(key) && old.rooms().stream().anyMatch(previous -> previous.contains(new BlockPos((room.x() + room.endX()) / 2, (room.y() + room.endY()) / 2, (room.z() + room.endZ()) / 2)));
                if (known || room.contains(player.blockPosition())) rooms.add(room);
            }
            var links = visibleLinks(FloorBuilder.mapLinks(player.level(), run.runId(), floor), rooms);
            var discovery = new Discovery(key, rooms, links, List.of());
            if (!discovery.equals(old)) { data.players.put(player.getUUID(), discovery); data.setDirty(); }
            data.sent.add(player.getUUID());
            var peers = new ArrayList<Peer>();
            var participants = run.participants().stream().sorted().toList();
            for (var peer : DungeonRunManager.get(event.getServer()).towerPlayers(run.runId(), floor)) {
                UUID id = peer.getUUID();
                peers.add(new Peer(id, peer.getX(), peer.getZ(), peer.getYRot(), peerColor(participants.indexOf(id))));
            }
            var update = new Discovery(key, rooms, links, peers);
            PacketDistributor.sendToPlayer(player, new SurveyPayload(Discovery.CODEC.encodeStart(JsonOps.INSTANCE, update).getOrThrow().toString()));
        }
    }

    static List<Link> visibleLinks(List<Link> links, List<Room> rooms) {
        var result = new ArrayList<Link>();
        for (var link : links) {
            boolean first = rooms.stream().anyMatch(room -> room.containsXZ(link.x(), link.z()));
            boolean second = rooms.stream().anyMatch(room -> room.containsXZ(link.endX(), link.endZ()));
            if (first || second) result.add(new Link(link.x(), link.z(), link.endX(), link.endZ(), link.width(), first && second));
        }
        return List.copyOf(result);
    }

    public static int peerColor(int index) {
        return java.awt.Color.HSBtoRGB((float)((index * .61803398875) % 1), .65F, 1F);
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
