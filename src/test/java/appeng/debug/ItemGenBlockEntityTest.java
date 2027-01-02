package appeng.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;

import appeng.util.BootstrapMinecraft;

@BootstrapMinecraft
class ItemGenBlockEntityTest {
    @Test
    void visitsDamageValuesThenAdvancesToTheNextTemplateAndWraps() {
        var tool = Items.DIAMOND_PICKAXE.getDefaultInstance();
        tool.set(DataComponents.MAX_DAMAGE, 3);
        var cycle = new ItemGenBlockEntity.ItemCycle(List.of(tool, Items.DIAMOND.getDefaultInstance()));

        for (int pass = 0; pass < 2; pass++) {
            for (int damage = 0; damage < 3; damage++) {
                var next = cycle.next();
                assertEquals(Items.DIAMOND_PICKAXE, next.getItem());
                assertEquals(damage, next.getDamageValue());
                assertEquals(1, next.getCount());
                next.shrink(1);
            }
            var stack = cycle.next();
            assertEquals(Items.DIAMOND, stack.getItem());
            assertEquals(64, stack.getCount());
        }
        assertEquals(0, tool.getDamageValue());
    }

    @Test
    void generatesHighDurabilityStacksOnDemand() {
        var tool = Items.DIAMOND_PICKAXE.getDefaultInstance();
        tool.set(DataComponents.MAX_DAMAGE, Integer.MAX_VALUE);
        var cycle = new ItemGenBlockEntity.ItemCycle(List.of(tool));

        for (int damage = 0; damage < 32; damage++) {
            assertEquals(damage, cycle.next().getDamageValue());
        }
    }
}
