package appeng.parts.reporting;

import java.util.List;
import java.util.Set;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import appeng.api.networking.IFacility.Address;
import appeng.api.parts.IPartItem;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.FacilityMenu;
import appeng.menu.locator.MenuLocators;

public class FacilityTerminalPart extends AbstractDisplayPart implements FacilityMenu.Host {
    private Set<Address> view = Set.of();

    public FacilityTerminalPart(IPartItem<?> item) {
        super(item, true);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (!super.onUseWithoutItem(player, pos) && !isClientSide()) {
            MenuOpener.open(FacilityMenu.TYPE, player, MenuLocators.forPart(this));
        }
        return true;
    }

    @Override
    public Set<Address> getView() {
        return view;
    }

    @Override
    public void saveView(Set<Address> addresses) {
        view = Set.copyOf(addresses);
        getHost().markForSave();
    }

    @Override
    public void writeToNBT(ValueOutput output) {
        super.writeToNBT(output);
        if (!view.isEmpty()) {
            output.store("facilityView", Address.CODEC.listOf(), List.copyOf(view));
        }
    }

    @Override
    public void readFromNBT(ValueInput input) {
        super.readFromNBT(input);
        view = Set.copyOf(input.read("facilityView", Address.CODEC.listOf()).orElse(List.of()));
    }
}
