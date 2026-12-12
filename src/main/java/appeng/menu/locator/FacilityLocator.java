package appeng.menu.locator;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.networking.security.IActionHost;
import appeng.api.parts.IPartItem;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.parts.AEBasePart;

/** The server retains the two live hosts. The client needs only a matching menu layout, even across dimensions. */
public final class FacilityLocator implements MenuHostLocator {
    private final IActionHost terminal;
    private final IActionHost device;
    private final IPartItem<?> item;
    private final Direction side;

    public FacilityLocator(IActionHost terminal, IActionHost device) {
        this.terminal = terminal;
        this.device = device;
        this.item = device instanceof AEBasePart part ? part.getPartItem() : AEParts.INTERFACE.asItem();
        this.side = device instanceof AEBasePart part ? part.getSide() : Direction.NORTH;
    }

    private FacilityLocator(IPartItem<?> item, Direction side) {
        this.terminal = null;
        this.device = null;
        this.item = item;
        this.side = side;
    }

    void write(FriendlyByteBuf buf) {
        buf.writeVarInt(IPartItem.getNetworkId(item));
        buf.writeEnum(side);
    }

    static FacilityLocator read(FriendlyByteBuf buf) {
        return new FacilityLocator(IPartItem.byNetworkId(buf.readVarInt()), buf.readEnum(Direction.class));
    }

    /** Maintain range, power and access checks while a wireless user is inside a remote menu. */
    public void tickOrigin() {
        if (terminal instanceof ItemMenuHost<?> itemHost && itemHost.isValid()) {
            itemHost.tick();
        }
    }

    public boolean connected() {
        if (terminal == null || device == null) {
            return false;
        }
        var origin = terminal.getActionableNode();
        var target = device.getActionableNode();
        return origin != null && target != null && origin.isActive() && target.isActive()
                && origin.getGrid() == target.getGrid();
    }

    @Override
    @Nullable
    public <T> T locate(Player player, Class<T> hostInterface) {
        if (!player.level().isClientSide()) {
            return connected() && hostInterface.isInstance(device) ? hostInterface.cast(device) : null;
        }
        if (item == null) {
            return null;
        }
        var part = item.createPart();
        var block = AEBlocks.CABLE_BUS.block();
        var container = (CableBusBlockEntity) block.newBlockEntity(player.blockPosition(), block.defaultBlockState());
        container.setLevel(player.level());
        part.setPartHostInfo(side, container.getCableBus(), container);
        return hostInterface.isInstance(part) ? hostInterface.cast(part) : null;
    }
}
