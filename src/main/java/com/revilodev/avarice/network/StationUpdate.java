package com.revilodev.avarice.network;

import com.revilodev.avarice.workshop.StationMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public record StationUpdate(int menuId, int revision, int target, int selected, List<StationMenu.Choice> targets, List<StationMenu.Choice> choices, ItemStack before, ItemStack after, String message) implements CustomPacketPayload {
    public static final Type<StationUpdate> TYPE = new Type<>(Identifier.parse("avarice:station_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationUpdate> CODEC = StreamCodec.of((b, v) -> {
        b.writeVarInt(v.menuId); b.writeVarInt(v.revision); b.writeVarInt(v.target); b.writeVarInt(v.selected);
        StationMenu.write(b, v.targets); StationMenu.write(b, v.choices);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(b, v.before); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, v.after); b.writeUtf(v.message, 8192);
    }, b -> {
        int id = b.readVarInt(), revision = b.readVarInt(), target = b.readVarInt(), selected = b.readVarInt();
        var targets = new java.util.ArrayList<StationMenu.Choice>(); var choices = new java.util.ArrayList<StationMenu.Choice>();
        StationMenu.read(b, targets); StationMenu.read(b, choices);
        return new StationUpdate(id, revision, target, selected, targets, choices, ItemStack.OPTIONAL_STREAM_CODEC.decode(b), ItemStack.OPTIONAL_STREAM_CODEC.decode(b), b.readUtf(8192));
    });
    public StationUpdate { targets = List.copyOf(targets); choices = List.copyOf(choices); }
    @Override public Type<StationUpdate> type() { return TYPE; }
}
