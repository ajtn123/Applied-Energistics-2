package appeng.helpers.externalstorage;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.behaviors.StackExportStrategy;
import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.parts.automation.StackWorldBehaviors;

/** Sends a machine's output to the inventory on the chosen face and returns the remainder. */
public final class MachineOutput {
    private final BlockEntity host;
    private final StackExportStrategy[] targets = new StackExportStrategy[Direction.values().length];

    public MachineOutput(BlockEntity host) {
        this.host = host;
    }

    public ItemStack insert(Direction side, ItemStack stack, Actionable mode) {
        if (stack.isEmpty() || !(host.getLevel() instanceof ServerLevel level)) {
            return stack;
        }

        var index = side.get3DDataValue();
        var target = targets[index];
        if (target == null) {
            target = StackWorldBehaviors.createExportFacade(level, host.getBlockPos().relative(side),
                    side.getOpposite());
            targets[index] = target;
        }

        var wrapped = GenericStack.unwrapItemStack(stack);
        var key = wrapped != null ? wrapped.what() : AEItemKey.of(stack);
        var amount = wrapped != null ? wrapped.amount() : stack.getCount();
        var accepted = target.push(key, amount, mode);
        if (accepted == 0) {
            return stack;
        }

        var remaining = amount - accepted;
        if (remaining == 0) {
            return ItemStack.EMPTY;
        }
        return wrapped != null ? GenericStack.wrapInItemStack(key, remaining) : stack.copyWithCount((int) remaining);
    }
}
