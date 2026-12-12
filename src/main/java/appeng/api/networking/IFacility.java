package appeng.api.networking;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

/** Optional node service for machines listed by an ME Facility Management Terminal. */
public interface IFacility extends IGridNodeService {
    enum Status {
        IDLE, WORKING, BUSY
    }

    /** A block and its cable parts may occupy the same position. */
    record Address(GlobalPos pos, Optional<Direction> side) {
        public static final Codec<Address> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Address::pos),
                Direction.CODEC.optionalFieldOf("side").forGetter(Address::side)).apply(builder, Address::new));
    }

    /** Amounts are in native AE units. Received and sent are relative to the ME network. */
    record Snapshot(Address address, AEKey icon, Component name, Status status, int jobs,
            List<GenericStack> configured, List<GenericStack> received, List<GenericStack> sent) {
        public Snapshot {
            configured = List.copyOf(configured);
            received = List.copyOf(received);
            sent = List.copyOf(sent);
        }
    }

    /** Return null to hide a facility. The terminal polls active nodes once per second. */
    @Nullable
    Snapshot getFacilitySnapshot();

    /** Recheck any additional machine-specific access policy before opening the controls. */
    void openFacility(ServerPlayer player);
}
