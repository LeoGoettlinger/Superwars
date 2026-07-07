package net.samplecraft.superwars.item;

import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Base class for all Superwars items that show custom tooltips.
 * Subclasses call addTooltipLines() to populate their description.
 */
public abstract class TooltipItem extends Item {

    public TooltipItem(Item.Properties settings) { super(settings); }

    public void appendHoverText(ItemStack stack, TooltipFlag context, List<Component> tooltip, net.minecraft.world.item.TooltipFlag tooltipFlag) {
        addTooltipLines(tooltip);
    }

    protected abstract void addTooltipLines(List<Component> tooltip);
}
