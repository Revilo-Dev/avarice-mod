package com.revilodev.avarice.network;

import com.revilodev.avarice.workshop.StationMenu;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class StationUpdateTest {
    @Test void inPlaceSnapshotsPreserveSelectionRevisionAndChoices() {
        var source = ItemStack.EMPTY;
        source.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Primary Bow"));
        var value = new StationUpdate(19, 54, 0, 1, List.of(new StationMenu.Choice(source, "Primary")), List.of(new StationMenu.Choice(ItemStack.EMPTY, "Sword")), source, ItemStack.EMPTY, "200 Mana Steel");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            StationUpdate.CODEC.encode(buffer, value);
            var restored = StationUpdate.CODEC.decode(buffer);
            assertEquals(19, restored.menuId()); assertEquals(54, restored.revision());
            assertEquals(0, restored.target()); assertEquals(1, restored.selected());
            assertTrue(ItemStack.matches(source, restored.before()));
            assertEquals("Primary", restored.targets().getFirst().text());
            assertTrue(restored.after().isEmpty());
            assertEquals(value.message(), restored.message());
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
    @Test void oversizedChoiceListsAreRejected() {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try { buffer.writeVarInt(513); assertThrows(IllegalArgumentException.class, () -> StationMenu.read(buffer, new ArrayList<>())); }
        finally { buffer.release(); }
    }
}
