package com.revilodev.avarice.client.ui;

import com.google.gson.Gson;
import com.revilodev.avarice.network.RoomAuthoringPayload;
import com.revilodev.avarice.network.RoomAuthoringRequestPayload;
import com.revilodev.avarice.room.RoomMarker;
import com.revilodev.avarice.room.RoomMarkerType;
import com.revilodev.avarice.room.RoomRotation;
import com.revilodev.avarice.room.RoomType;
import com.revilodev.avarice.world.block.RoomEditData;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;

public final class RoomAuthoringScreen extends Screen {
    private static final Gson GSON = new Gson();
    private static final int PANEL_HEIGHT = 235;
    private static final int OPTION_HEIGHT = 18;
    private static final int VISIBLE_OPTIONS = 6;
    private static final List<String> MOB_GROUPS = List.of(
            "pool:d1-random", RoomMarker.PLAYER, "pool:d1-hoard", "pool:d1-mixed", "pool:d1-ranged", "pool:d1-hard", "pool:boss");
    private final RoomAuthoringPayload target;
    private final List<Field> fields = new ArrayList<>();
    private final List<String> connections = new ArrayList<>();
    private RoomType type;
    private RoomMarkerType markerType;
    private String connectionId;
    private String customId = "";
    private boolean choosingConnection;
    private int optionOffset;
    private int selectedOption;
    private SliceButton connectionButton;
    private EditBox customConnection;
    private EditBox markerData;
    private SliceButton mobGroupButton;
    private EditBox markerFacing;
    private EditBox markerWidth;
    private EditBox markerHeight;
    private EditBox markerRadius;
    private EditBox markerWeight;
    private EditBox markerChance;
    private SliceButton lootTypeButton;
    private SliceButton lockedButton;
    private boolean locked;
    private SliceButton miniButton;
    private String lootType = "any";
    private String mobGroup = MOB_GROUPS.get(0);
    private static final List<String> LOOT_TYPES = com.revilodev.avarice.room.LootSpawn.CATEGORIES;
    private String error = "";

    public RoomAuthoringScreen(RoomAuthoringPayload target) {
        super(Component.literal(target.mode() == 0 ? (target.form().contains("MINI_STRUCTURE") ? "Mini Structure" : "Tower Structure") : "Tower Marker"));
        this.target = target;
    }

    @Override
    protected void init() {
        fields.clear();
        int x = width / 2 - 154;
        int y = top();
        if (target.mode() == 0) controller(x, y);
        else marker(x, y);
    }

    private int top() { return Math.max(2, (height - PANEL_HEIGHT) / 2); }

    private void controller(int x, int y) {
        var form = GSON.fromJson(target.form(), RoomEditData.Controller.class);
        if (type == null) type = form.type();
        field(x, y + 39, "Theme", form.theme(), 96);
        field(x + 106, y + 39, "Name", form.name(), 96);
        field(x + 212, y + 39, "Variant", form.variant(), 96);
        field(x, y + 68, "Origin x y z", form.originX() + " " + form.originY() + " " + form.originZ(), 96);
        field(x + 106, y + 68, "Weight", Integer.toString(form.weight()), 54);
        field(x + 170, y + 68, "Tags", String.join(",", form.tags()), 138);
        field(x, y + 97, "Rotations in degrees", rotationText(form.rotations()), 150);
        cycle(x + 160, y + 97, 148, type.id(), button -> {
            type = RoomType.values()[(type.ordinal() + 1) % RoomType.values().length];
            button.setMessage(Component.literal(type.id()));
        });
        if (target.editing()) {
            action(x, y + 148, 150, "Disable Edit Mode", "edit_off");
        } else {
            field(x, y + 126, "First corner x y z", cornerText(target.first()), 150);
            field(x + 158, y + 126, "Second corner x y z", cornerText(target.second()), 150);
            action(x, y + 148, 150, "Enable Axe Edit Mode", "edit_on");
            action(x + 158, y + 148, 150, "Apply Corners", "corners");
        }
        action(x, y + 173, 74, "Validate", "validate");
        action(x + 78, y + 173, 74, "Save", "save");
        action(x + 156, y + 173, 74, "Save As", "save_as");
        action(x + 234, y + 173, 74, "Load", "load");
        action(x, y + 196, 100, "Refresh Library", "refresh");
        action(x + 104, y + 196, 100, "Rebuild Gallery", "rebuild");
        cycle(x + 208, y + 196, 100, "Delete Structure", ignored -> confirmDelete());
    }

    private void confirmDelete() {
        if (target.first().isEmpty() || target.second().isEmpty()) {
            error = "Set both structure corners before deleting.";
            return;
        }
        var settings = GSON.fromJson(target.form(), RoomEditData.Controller.class);
        String id = settings.type().id() + "/" + com.revilodev.avarice.room.RoomDefinition.id(settings.theme(), settings.name(), settings.variant());
        String bounds = target.first().get().toShortString() + " to " + target.second().get().toShortString();
        ClientScreenAccess.open(new net.minecraft.client.gui.screens.ConfirmScreen(accepted -> {
            if (accepted) {
                ClientPacketDistributor.sendToServer(new RoomAuthoringRequestPayload(target.pos(), 0, target.form(), "delete", target.first(), target.second()));
                onClose();
            } else ClientScreenAccess.open(this);
        }, Component.literal("Delete structure permanently?"),
                Component.literal("Delete " + id + "?\nThis removes the saved library entry, every block within " + bounds + ", and this controller. This cannot be undone."),
                Component.literal("DELETE"), Component.literal("Cancel")));
    }

    private void marker(int x, int y) {
        var marker = GSON.fromJson(target.form(), RoomMarker.class);
        if (markerType == null) {
            markerType = marker.type();
            connections.addAll(target.connections());
            if (!marker.connectionId().isBlank() && !connections.contains(marker.connectionId())) connections.add(marker.connectionId());
            connections.sort(String::compareTo);
            connectionId = marker.connectionId().isBlank() ? connections.stream().findFirst().orElse(null) : marker.connectionId();
            mobGroup = MOB_GROUPS.contains(marker.dataId()) ? marker.dataId() : MOB_GROUPS.get(0);
            locked = marker.locked();
        }
        markerData = field(x, y + 43, "Reference / door closure block", marker.dataId(), 308);
        mobGroupButton = cycle(x, y + 43, 308, mobGroupLabel(), button -> {
            dropdown(MOB_GROUPS, mobGroupButton, value -> { mobGroup = value; mobGroupButton.setMessage(Component.literal(mobGroupLabel())); connectionVisibility(); });
        });
        miniButton = cycle(x, y + 75, 184, "Mini structure selection", button -> {
            var choices = new java.util.ArrayList<String>();
            choices.add("structure:any");
            for (var definition : ClientRoomAuthoring.minis) {
                choices.add("structure:mini/" + definition.id());
                for (String tag : definition.tags()) if (!choices.contains("structure:group:" + tag)) choices.add("structure:group:" + tag);
            }
            dropdown(choices, button, markerData::setValue);
        });
        markerFacing = field(x + 194, y + 75, "Facing", marker.facing(), 114);
        markerWidth = field(x, y + 137, "Opening width", Integer.toString(marker.openingWidth()), 76);
        markerHeight = field(x + 86, y + 137, "Opening height", Integer.toString(marker.openingHeight()), 76);
        markerRadius = field(x, y + 105, "Radius", Integer.toString(marker.radius()), 76);
        markerWeight = field(x + 86, y + 105, "Loot weight", Integer.toString(marker.lootWeight()), 76);
        markerChance = field(x + 172, y + 105, "Spawn %", Integer.toString(marker.spawnPercent()), 76);
        lootType = marker.lootType();
        customConnection = field(x, y + 105, "New connection ID", customId, 184);
        customConnection.setMaxLength(64);
        customConnection.setResponder(value -> customId = value);
        connectionButton = cycle(x, y + 75, 184, connectionLabel(), button -> {
            choosingConnection = !choosingConnection;
            selectedOption = connectionId == null ? connections.size() : connections.indexOf(connectionId);
            optionOffset = Math.clamp(selectedOption - VISIBLE_OPTIONS + 1, 0, maxOffset());
        });
        lootTypeButton = cycle(x + 172, y + 137, 136, lootType, button -> {
            lootType = LOOT_TYPES.get((LOOT_TYPES.indexOf(lootType) + 1) % LOOT_TYPES.size());
            button.setMessage(Component.literal(lootType));
        });
        lockedButton = cycle(x + 172, y + 137, 136, "Locked: " + locked, button -> {
            locked = !locked;
            button.setMessage(Component.literal("Locked: " + locked));
        });
        cycle(x + 172, y + 166, 136, markerType.name(), button -> {
            markerType = RoomMarkerType.values()[(markerType.ordinal() + 1) % RoomMarkerType.values().length];
            if (markerType == RoomMarkerType.CHEST_SPAWN) markerType = RoomMarkerType.CONNECTION;
            button.setMessage(Component.literal(markerType.name()));
            connectionVisibility();
        });
        connectionVisibility();
        action(x, y + 192, 308, "Apply Marker", "apply");
    }

    private void connectionVisibility() {
        boolean show = markerType == RoomMarkerType.CONNECTION;
        lockedButton.visible = show;
        connectionButton.visible = show;
        customConnection.setVisible(show && connectionId == null);
        markerData.setVisible(markerType == RoomMarkerType.CONNECTION || markerType == RoomMarkerType.POINT_OF_INTEREST);
        miniButton.visible = markerType == RoomMarkerType.POINT_OF_INTEREST;
        mobGroupButton.visible = markerType == RoomMarkerType.MOB_SPAWN;
        markerFacing.setVisible(show);
        markerWidth.setVisible(show);
        markerHeight.setVisible(show);
        markerRadius.setVisible(markerType == RoomMarkerType.MOB_SPAWN && !mobGroup.equals(RoomMarker.PLAYER) || markerType == RoomMarkerType.LOOT_SPAWN);
        markerWeight.setVisible(markerType == RoomMarkerType.LOOT_SPAWN);
        markerChance.setVisible(markerType == RoomMarkerType.LOOT_SPAWN);
        lootTypeButton.visible = markerType == RoomMarkerType.LOOT_SPAWN;
    }

    private final java.util.List<SliceButton> dropdownRows = new java.util.ArrayList<>();
    private List<String> dropdownValues = List.of();
    private net.minecraft.client.gui.components.Button dropdownAnchor;
    private java.util.function.Consumer<String> dropdownSelected;
    private int dropdownOffset;
    private void dropdown(List<String> values, net.minecraft.client.gui.components.Button anchor, java.util.function.Consumer<String> selected) {
        dropdownValues = List.copyOf(values);
        dropdownAnchor = anchor;
        dropdownSelected = selected;
        dropdownOffset = 0;
        dropdownRows();
    }
    private void dropdownRows() {
        var values = dropdownValues;
        var anchor = dropdownAnchor;
        var selected = dropdownSelected;
        for (var row : dropdownRows) { row.visible = false; row.active = false; }
        dropdownRows.clear();
        int y = Math.min(anchor.getY() + 19, height - Math.min(6, values.size()) * 18 - 4);
        for (int index = dropdownOffset; index < Math.min(values.size(), dropdownOffset + 6); index++) {
            String value = values.get(index);
            var row = cycle(anchor.getX(), Math.max(2, y) + (index - dropdownOffset) * 18, anchor.getWidth(), value.equals(RoomMarker.PLAYER) ? "Player" : value, b -> {
                selected.accept(value);
                for (var option : dropdownRows) { option.visible = false; option.active = false; }
            });
            dropdownRows.add(row);
        }
    }

    private String connectionLabel() {
        String name = connectionId == null ? "New ID…" : font.plainSubstrByWidth(connectionId, 153);
        return name + " ▾";
    }

    private String mobGroupLabel() {
        return mobGroup.equals(RoomMarker.PLAYER) ? "Player" : mobGroup.substring("pool:".length());
    }

    private EditBox field(int x, int y, String label, String value, int w) {
        var box = addRenderableWidget(new EditBox(font, x, y, w, 18, Component.literal(label)));
        box.setMaxLength(128);
        box.setValue(value);
        fields.add(new Field(label, box, x, y));
        return box;
    }

    private SliceButton cycle(int x, int y, int w, String label, net.minecraft.client.gui.components.Button.OnPress action) {
        return addRenderableWidget(new SliceButton(x, y, w, 18, Component.literal(label), action));
    }

    private void action(int x, int y, int w, String label, String action) {
        cycle(x, y, w, label, ignored -> send(action));
    }

    private String value(int i) { return fields.get(i).box().getValue().strip(); }

    private void send(String action) {
        try {
            String data = "";
            Optional<BlockPos> first = Optional.empty();
            Optional<BlockPos> second = Optional.empty();
            if (!List.of("refresh", "rebuild", "edit_off").contains(action)) {
                if (target.mode() == 0) {
                    var origin = coordinates(value(3), "Origin");
                    var rotations = Arrays.stream(value(6).split("[, ]+")).map(RoomAuthoringScreen::rotation).distinct().toList();
                    data = GSON.toJson(new RoomEditData.Controller(value(0), value(1), value(2), type, rotations,
                            origin.getX(), origin.getY(), origin.getZ(),
                            Arrays.stream(value(5).split("[, ]+")).filter(tag -> !tag.isBlank()).toList(), Integer.parseInt(value(4))));
                    if (!target.editing() && (!action.equals("edit_on") || !value(7).isEmpty() && !value(8).isEmpty())) {
                        if (!value(7).isEmpty()) first = Optional.of(coordinates(value(7), "First corner"));
                        if (!value(8).isEmpty()) second = Optional.of(coordinates(value(8), "Second corner"));
                        if (first.isPresent() != second.isPresent()) throw new IllegalArgumentException("Enter both corners.");
                    }
                } else {
                    String id = markerType == RoomMarkerType.CONNECTION ? (connectionId == null ? customId.strip() : connectionId) : "";
                    if (markerType == RoomMarkerType.CONNECTION && id.isBlank()) throw new IllegalArgumentException("Choose or enter a connection ID.");
                    String markerId = markerType == RoomMarkerType.LOOT_SPAWN ? "minecraft:chests/simple_dungeon"
                            : markerType == RoomMarkerType.MOB_SPAWN ? mobGroup : markerData.getValue();
                    data = GSON.toJson(new RoomMarker(markerType, 0, 0, 0, markerFacing.getValue().toLowerCase(Locale.ROOT), markerId, id,
                            Integer.parseInt(markerWidth.getValue()), Integer.parseInt(markerHeight.getValue()),
                            Integer.parseInt(markerRadius.getValue()), Integer.parseInt(markerWeight.getValue()), lootType, Integer.parseInt(markerChance.getValue()), markerType == RoomMarkerType.CONNECTION && locked));
                }
            }
            ClientPacketDistributor.sendToServer(new RoomAuthoringRequestPayload(target.pos(), target.mode(), data, action, first, second));
            onClose();
        } catch (RuntimeException e) {
            error = e.getMessage();
        }
    }

    private static BlockPos coordinates(String value, String label) {
        String[] xyz = value.split("[,\\s]+");
        if (xyz.length != 3) throw new IllegalArgumentException(label + " needs three coordinates.");
        try {
            var pos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
            if (!BlockPos.of(pos.asLong()).equals(pos)) throw new IllegalArgumentException(label + " exceeds the coordinate range.");
            return pos;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " needs three whole numbers.");
        }
    }

    private static String cornerText(Optional<BlockPos> point) {
        return point.map(pos -> pos.getX() + " " + pos.getY() + " " + pos.getZ()).orElse("");
    }

    private static RoomRotation rotation(String value) {
        return switch (value) {
            case "0" -> RoomRotation.NONE;
            case "90" -> RoomRotation.CLOCKWISE_90;
            case "180" -> RoomRotation.CLOCKWISE_180;
            case "270" -> RoomRotation.COUNTERCLOCKWISE_90;
            default -> throw new IllegalArgumentException("Rotations must be 0, 90, 180 or 270");
        };
    }

    private static String rotationText(List<RoomRotation> rotations) {
        return String.join(",", rotations.stream().map(value -> Integer.toString(value.ordinal() * 90)).toList());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (var row : List.copyOf(dropdownRows)) {
            if (row.visible && event.x() >= row.getX() && event.x() < row.getX() + row.getWidth() && event.y() >= row.getY() && event.y() < row.getY() + row.getHeight()) return row.mouseClicked(event, doubleClick);
        }
        if (!choosingConnection) return super.mouseClicked(event, doubleClick);
        if (event.button() == 0 && event.x() >= connectionButton.getX() && event.x() < connectionButton.getX() + connectionButton.getWidth()) {
            double y = event.y() - optionsTop();
            if (y >= 0 && y < optionCount() * OPTION_HEIGHT) selectConnection(optionOffset + (int) y / OPTION_HEIGHT);
        }
        choosingConnection = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (dropdownRows.stream().anyMatch(row -> row.visible)) {
            dropdownOffset = Math.clamp(dropdownOffset + (scrollY > 0 ? -1 : 1), 0, Math.max(0, dropdownValues.size() - 6));
            dropdownRows();
            return true;
        }
        if (!choosingConnection) return super.mouseScrolled(x, y, scrollX, scrollY);
        if (scrollY != 0) optionOffset = Math.clamp(optionOffset + (scrollY > 0 ? -1 : 1), 0, maxOffset());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!choosingConnection) return super.keyPressed(event);
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> choosingConnection = false;
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> selectConnection(selectedOption);
            case InputConstants.KEY_UP, InputConstants.KEY_DOWN -> {
                selectedOption = Math.clamp(selectedOption + (event.key() == InputConstants.KEY_UP ? -1 : 1), 0, connections.size());
                if (selectedOption < optionOffset) optionOffset = selectedOption;
                if (selectedOption >= optionOffset + VISIBLE_OPTIONS) optionOffset = selectedOption - VISIBLE_OPTIONS + 1;
            }
            default -> { }
        }
        return true;
    }

    private void selectConnection(int index) {
        connectionId = index == connections.size() ? null : connections.get(index);
        connectionButton.setMessage(Component.literal(connectionLabel()));
        connectionVisibility();
        choosingConnection = false;
        if (connectionId == null) setFocused(customConnection);
    }

    private int optionsTop() { return connectionButton.getY() + connectionButton.getHeight(); }
    private int optionCount() { return Math.min(VISIBLE_OPTIONS, connections.size() + 1); }
    private int maxOffset() { return connections.size() + 1 - optionCount(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = width / 2 - 164;
        int y = top();
        UiTextures.panel(graphics, x, y, 328, PANEL_HEIGHT);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.text(font, title, x + 10, y + 8, 0xffffffff, false);
        if (target.mode() == 0) {
            String state = target.editing() ? "Axe edit mode is on" : "Enter the corners or enable axe edit mode";
            graphics.text(font, state, x + 10, y + 20, 0xffd3adee, false);
            if (target.editing()) {
                graphics.text(font, "First: " + cornerText(target.first()), x + 10, y + 129, 0xffd3adee, false);
                graphics.text(font, "Second: " + cornerText(target.second()), x + 167, y + 129, 0xffd3adee, false);
            }
        } else if (connectionButton.visible) graphics.text(font, "Connection ID", x + 10, y + 66, 0xffb9b5c7, false);
        for (var field : fields) {
            if (field.box().visible) graphics.text(font, field.label(), field.x(), field.y() - 9, 0xffb9b5c7, false);
        }
        if (!error.isBlank()) graphics.text(font, font.plainSubstrByWidth(error, 305), x + 10, y + 220, 0xffff8888, false);
        for (var row : dropdownRows) if (row.visible) row.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (choosingConnection) drawOptions(graphics, mouseX, mouseY);
    }

    private void drawOptions(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = connectionButton.getX();
        int y = optionsTop();
        int end = x + connectionButton.getWidth();
        graphics.fill(x, y, end, y + optionCount() * OPTION_HEIGHT, 0xff20182e);
        for (int row = 0; row < optionCount(); row++) {
            int i = optionOffset + row;
            int top = y + row * OPTION_HEIGHT;
            if (i == selectedOption || mouseX >= x && mouseX < end && mouseY >= top && mouseY < top + OPTION_HEIGHT) {
                graphics.fill(x, top, end, top + OPTION_HEIGHT, 0xff54406f);
            }
            String text = i == connections.size() ? "New connection ID…" : connections.get(i);
            graphics.text(font, font.plainSubstrByWidth(text, connectionButton.getWidth() - 12), x + 6, top + 5, 0xffffffff, false);
        }
    }

    private record Field(String label, EditBox box, int x, int y) { }
}
