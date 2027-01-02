package appeng.items;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

/** Item-specific lines before data component tooltips, on either logical side. */
public interface ItemTooltip {
    void appendItemDetails(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flags);

    static void register(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, context, display, player, flags, lines) -> {
            if (stack.getItem() instanceof ItemTooltip item) {
                item.appendItemDetails(stack, context, display, lines, flags);
            }
        });
    }
}
