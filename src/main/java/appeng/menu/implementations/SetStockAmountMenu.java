package appeng.menu.implementations;

import java.util.Objects;

import com.google.common.primitives.Ints;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.InterfaceLogicHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.guisync.GuiSync;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.slot.InaccessibleSlot;
import appeng.util.inv.AppEngInternalInventory;

/**
 * Allows precisely setting the amount to stock for an interface slot.
 *
 * @see appeng.client.gui.me.crafting.SetStockAmountScreen
 */
public class SetStockAmountMenu extends AEBaseMenu implements ISubMenu {

    public static final MenuType<SetStockAmountMenu> TYPE = MenuTypeBuilder
            .create(SetStockAmountMenu::new, InterfaceLogicHost.class)
            .build("set_stock_amount");

    public static final ClientActionKey<Integer> ACTION_SET_STOCK_AMOUNT = new ClientActionKey<>("setStockAmount");
    private static final ClientActionKey<Long> SET_LONG_STOCK = new ClientActionKey<>("setLongStockAmount");

    /**
     * This slot is used to synchronize a visual representation of what is to be stocked to the client.
     */
    private final Slot stockedItem;

    /**
     * This item (server-only) indicates what should actually be crafted.
     */
    private AEKey whatToStock;

    @GuiSync(1)
    private long initialAmount = -1;

    @GuiSync(2)
    private long maxAmount = -1;

    private int slot;

    private final InterfaceLogicHost host;

    public SetStockAmountMenu(int id, Inventory ip, InterfaceLogicHost host) {
        super(TYPE, id, ip, host);
        registerClientAction(ACTION_SET_STOCK_AMOUNT, ByteBufCodecs.INT, this::confirm);
        registerClientAction(SET_LONG_STOCK, ByteBufCodecs.VAR_LONG, this::confirmLong);
        this.host = host;
        this.stockedItem = new InaccessibleSlot(new AppEngInternalInventory(1), 0);
        this.addSlot(this.stockedItem, SlotSemantics.MACHINE_OUTPUT);
    }

    @Override
    public InterfaceLogicHost getHost() {
        return host;
    }

    /**
     * Opens the screen to enter the stocked amount for the given player.
     */
    public static void open(ServerPlayer player, MenuHostLocator locator,
            int slot,
            AEKey whatToStock, int initialAmount) {
        open(player, locator, slot, whatToStock, (long) initialAmount);
    }

    public static void open(ServerPlayer player, MenuHostLocator locator,
            int slot, AEKey whatToStock, long initialAmount) {
        MenuOpener.open(SetStockAmountMenu.TYPE, player, locator);

        if (player.containerMenu instanceof SetStockAmountMenu cca) {
            cca.setWhatToStock(slot, whatToStock, initialAmount);
            cca.broadcastChanges();
        }
    }

    public Level getLevel() {
        return this.getPlayerInventory().player.level();
    }

    private void setWhatToStock(int slot, AEKey whatToStock, long initialAmount) {
        this.slot = slot;
        this.whatToStock = Objects.requireNonNull(whatToStock, "whatToStock");
        this.initialAmount = initialAmount;
        this.maxAmount = host.getConfig().getMaxAmount(whatToStock);
        this.stockedItem.set(whatToStock.wrapForDisplayOrFilter());
    }

    public int getMaxAmount() {
        return Ints.saturatedCast(maxAmount);
    }

    public long getMaxAmountLong() {
        return maxAmount;
    }

    /**
     * Changes the amount to be stocked.
     *
     * @param amount The number of items to stock.
     */
    public void confirm(int amount) {
        confirmLong(amount);
    }

    public void confirmLong(long amount) {
        if (isClientSide()) {
            sendClientAction(SET_LONG_STOCK, amount);
            return;
        }
        if (!stillValid(getPlayer()))
            return;
        setStock(host, slot, whatToStock, amount);
        host.returnToMainMenu(getPlayer(), this);
    }

    public static boolean setStock(InterfaceLogicHost host, int slot, AEKey key, long amount) {
        var config = host.getConfig();
        if (slot < 0 || slot >= config.size() || key == null || !Objects.equals(config.getKey(slot), key)
                || amount < 0 || amount > config.getMaxAmount(key))
            return false;
        config.setStack(slot, amount == 0 ? null : new GenericStack(key, amount));
        return true;
    }

    public int getInitialAmount() {
        return Ints.saturatedCast(initialAmount);
    }

    public long getInitialAmountLong() {
        return initialAmount;
    }

    @Nullable
    public AEKey getWhatToStock() {
        var stack = GenericStack.fromItemStack(stockedItem.getItem());
        return stack != null ? stack.what() : null;
    }
}
