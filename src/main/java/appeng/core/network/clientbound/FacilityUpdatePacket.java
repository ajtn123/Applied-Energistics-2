package appeng.core.network.clientbound;

import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import appeng.api.networking.IFacility.Address;
import appeng.api.networking.IFacility.Snapshot;
import appeng.api.networking.IFacility.Status;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.core.network.ClientboundPacket;
import appeng.core.network.CustomAppEngPayload;

public record FacilityUpdatePacket(int menu, int id, @Nullable Snapshot snapshot) implements ClientboundPacket {

    public static final Type<FacilityUpdatePacket> TYPE = CustomAppEngPayload.createType("facility_update");
    private static final StreamCodec<RegistryFriendlyByteBuf, List<GenericStack>> STACKS = GenericStack.STREAM_CODEC
            .apply(ByteBufCodecs.list());
    public static final StreamCodec<RegistryFriendlyByteBuf, FacilityUpdatePacket> STREAM_CODEC = StreamCodec
            .ofMember(FacilityUpdatePacket::write, FacilityUpdatePacket::read);

    @Override
    public Type<FacilityUpdatePacket> type() {
        return TYPE;
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(menu);
        buffer.writeVarInt(id);
        buffer.writeBoolean(snapshot != null);
        if (snapshot != null) {
            GlobalPos.STREAM_CODEC.encode(buffer, snapshot.address().pos());
            buffer.writeBoolean(snapshot.address().side().isPresent());
            snapshot.address().side().ifPresent(buffer::writeEnum);
            AEKey.writeKey(buffer, snapshot.icon());
            ComponentSerialization.STREAM_CODEC.encode(buffer, snapshot.name());
            buffer.writeEnum(snapshot.status());
            buffer.writeVarInt(snapshot.jobs());
            STACKS.encode(buffer, snapshot.configured());
            STACKS.encode(buffer, snapshot.received());
            STACKS.encode(buffer, snapshot.sent());
        }
    }

    private static FacilityUpdatePacket read(RegistryFriendlyByteBuf buffer) {
        int menu = buffer.readVarInt();
        int id = buffer.readVarInt();
        if (!buffer.readBoolean()) {
            return new FacilityUpdatePacket(menu, id, null);
        }
        var pos = GlobalPos.STREAM_CODEC.decode(buffer);
        Optional<Direction> side = buffer.readBoolean() ? Optional.of(buffer.readEnum(Direction.class))
                : Optional.empty();
        var snapshot = new Snapshot(new Address(pos, side), AEKey.readKey(buffer),
                ComponentSerialization.STREAM_CODEC.decode(buffer), buffer.readEnum(Status.class), buffer.readVarInt(),
                STACKS.decode(buffer), STACKS.decode(buffer), STACKS.decode(buffer));
        return new FacilityUpdatePacket(menu, id, snapshot);
    }
}
