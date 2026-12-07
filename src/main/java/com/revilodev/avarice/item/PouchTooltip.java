package com.revilodev.avarice.item;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.component.BundleContents;

public record PouchTooltip(BundleContents contents) implements TooltipComponent { }
