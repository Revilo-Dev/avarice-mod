package com.revilodev.avarice.persistence;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.Avarice;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.item.ItemStack;

public final class PlayerDataStore extends SavedData {
    public static final Codec<PlayerDataStore> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PlayerData.CODEC.listOf().optionalFieldOf("players", List.of()).forGetter(PlayerDataStore::all),
            Wallet.CODEC.listOf().optionalFieldOf("run_wallets", List.of()).forGetter(data -> List.copyOf(data.wallets.values()))
    ).apply(instance, PlayerDataStore::new));
    public static final SavedDataType<PlayerDataStore> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Avarice.MODID, "player_development"), PlayerDataStore::new, CODEC
    );

    private final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    private final Map<UUID, Wallet> wallets = new LinkedHashMap<>();

    public record Wallet(UUID player, UUID run, long amount) {
        public static final Codec<Wallet> CODEC = RecordCodecBuilder.create(i -> i.group(
                net.minecraft.core.UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Wallet::player),
                net.minecraft.core.UUIDUtil.STRING_CODEC.fieldOf("run").forGetter(Wallet::run),
                Codec.LONG.fieldOf("amount").forGetter(Wallet::amount)).apply(i, Wallet::new));
        public Wallet { if (amount < 0) throw new IllegalArgumentException("negative run coins"); }
    }

    public PlayerDataStore() { }

    private PlayerDataStore(List<PlayerData> values, List<Wallet> wallets) {
        for (var wallet : wallets) this.wallets.put(wallet.player(), wallet);
        for (PlayerData value : values) {
            if (players.putIfAbsent(value.playerId(), value) != null) throw new IllegalArgumentException("Duplicate player data: " + value.playerId());
        }
    }

    public static PlayerDataStore get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<PlayerData> all() {
        return List.copyOf(players.values());
    }

    public PlayerData getOrCreate(UUID playerId) {
        PlayerData current = players.get(playerId);
        if (current != null) return current;
        PlayerData created = PlayerData.defaults(playerId);
        players.put(playerId, created);
        setDirty();
        return created;
    }

    public PlayerData revise(UUID playerId) {
        PlayerData next = getOrCreate(playerId).nextRevision();
        players.put(playerId, next);
        setDirty();
        return next;
    }

    public ItemStack magnetSlot(UUID playerId) {
        return getOrCreate(playerId).magnetSlot().copy();
    }

    public void setMagnetSlot(UUID playerId, ItemStack itemStack) {
        players.put(playerId, getOrCreate(playerId).withMagnetSlot(itemStack));
        setDirty();
    }

    public boolean magnetEnabled(UUID playerId) { return getOrCreate(playerId).magnetEnabled(); }
    public void setMagnetEnabled(UUID playerId, boolean enabled) {
        players.put(playerId, getOrCreate(playerId).withMagnetEnabled(enabled));
        setDirty();
    }

    public String retainedLoadout(UUID playerId) { return getOrCreate(playerId).retainedLoadout(); }
    public void setRetainedLoadout(UUID playerId, String loadoutId) {
        players.put(playerId, getOrCreate(playerId).withRetainedLoadout(loadoutId == null ? "" : loadoutId));
        setDirty();
    }

    public long coins(UUID playerId) { return wallets.containsKey(playerId) ? wallets.get(playerId).amount() : getOrCreate(playerId).coins(); }
    public java.util.Optional<UUID> coinRun(UUID playerId) { return java.util.Optional.ofNullable(wallets.get(playerId)).map(Wallet::run); }
    public void setCoins(UUID playerId, long amount) {
        if (amount < 0) throw new IllegalArgumentException("negative coins");
        var wallet = wallets.get(playerId);
        if (wallet != null) wallets.put(playerId, new Wallet(playerId, wallet.run(), amount));
        else players.put(playerId, getOrCreate(playerId).withCoins(amount));
        setDirty();
    }
    public void beginCoins(UUID playerId, UUID run) {
        var wallet = wallets.get(playerId);
        if (wallet != null && wallet.run().equals(run)) return;
        wallets.put(playerId, new Wallet(playerId, run, 0));
        setDirty();
    }
    public void finishCoins(UUID playerId, boolean extract) {
        var wallet = wallets.get(playerId);
        if (wallet == null) return;
        if (extract) players.put(playerId, getOrCreate(playerId).withCoins(Math.addExact(getOrCreate(playerId).coins(), wallet.amount())));
        wallets.remove(playerId);
        setDirty();
    }
}
