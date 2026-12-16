package appeng.parts.p2p;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import appeng.api.AECapabilities;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPartItem;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.storage.MEStorage;
import appeng.parts.PartAdjacentApi;
import appeng.parts.automation.HandlerStrategy;
import appeng.util.InsertionOnlyResourceHandler;

public abstract class ResourceHandlerP2PTunnelPart<P extends ResourceHandlerP2PTunnelPart<P, T>, T extends Resource>
        extends CapabilityP2PTunnelPart<P, ResourceHandler<T>> {

    private final AEKeyType keyType;
    @Nullable
    private final MEStorage insertStorage;
    private final PartAdjacentApi<MEStorage> adjacentInsertStorage = new PartAdjacentApi<>(this,
            AECapabilities.ME_STORAGE_INSERT, this::forwardCapabilityInvalidation);

    public ResourceHandlerP2PTunnelPart(IPartItem<?> partItem,
            BlockCapability<ResourceHandler<T>, Direction> capability,
            T emptyResource,
            AEKeyType keyType) {
        this(partItem, capability, emptyResource, keyType, null);
    }

    protected ResourceHandlerP2PTunnelPart(IPartItem<?> partItem,
            BlockCapability<ResourceHandler<T>, Direction> capability,
            T emptyResource,
            AEKeyType keyType,
            @Nullable HandlerStrategy<ResourceHandler<T>, ?> handlerStrategy) {
        super(partItem, capability);
        this.inputHandler = new InputStorage(emptyResource);
        this.outputHandler = new OutputStorage();
        this.emptyHandler = EmptyResourceHandler.instance();
        this.keyType = keyType;
        this.insertStorage = handlerStrategy == null ? null : new InsertStorage(handlerStrategy);
    }

    @Nullable
    public MEStorage getInsertStorage() {
        return isOutput() ? null : insertStorage;
    }

    private class InsertStorage implements MEStorage {
        private final HandlerStrategy<ResourceHandler<T>, ?> handlerStrategy;
        private int nextOutput;

        InsertStorage(HandlerStrategy<ResourceHandler<T>, ?> handlerStrategy) {
            this.handlerStrategy = handlerStrategy;
        }

        @Override
        public boolean isInfinite() {
            for (var output : getOutputs()) {
                try (var guard = output.getAdjacentCapability()) {
                    var sink = output.findAdjacentInsertStorage(guard);
                    if (sink != null && sink.isInfinite())
                        return true;
                }
            }
            return false;
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            if (amount <= 0 || isOutput() || !handlerStrategy.isSupported(what)) {
                return 0;
            }

            var outputs = getOutputs();
            int count = outputs.size();
            if (count == 0) {
                return 0;
            }

            int first = nextOutput % count;
            int extra = (int) (amount % count);
            long perOutput = amount / count;
            long overflow = 0;
            long inserted = 0;
            for (int i = 0; i < count; i++) {
                long share = perOutput + (i < extra ? 1 : 0) + overflow;
                var output = outputs.get((first + i) % count);
                try (var guard = output.getAdjacentCapability()) {
                    var sink = output.findAdjacentInsertStorage(guard);
                    long accepted = sink != null ? sink.insert(what, share, mode, source)
                            : handlerStrategy.insert(guard.get(), what, share, mode);
                    inserted += accepted;
                    overflow = share - accepted;
                }
            }

            if (mode == Actionable.MODULATE && inserted > 0) {
                nextOutput = (first + extra) % count;
                deductTransportCost(inserted, keyType);
            }
            return inserted;
        }

        @Override
        public Component getDescription() {
            return getPartItem().asItem().getDefaultInstance().getHoverName();
        }
    }

    @Nullable
    protected final MEStorage findAdjacentInsertStorage(CapabilityGuard guard) {
        return guard.find(adjacentInsertStorage);
    }

    private class InputStorage extends InsertionOnlyResourceHandler<T> {
        public InputStorage(T emptyResource) {
            super(emptyResource);
        }

        @Override
        public int insert(T resource, int maxAmount, TransactionContext tx) {
            TransferPreconditions.checkNonEmptyNonNegative(resource, maxAmount);
            int total = 0;

            var outputs = getOutputs();
            final int outputTunnels = outputs.size();
            final int amount = maxAmount;

            if (outputTunnels == 0 || amount == 0) {
                return 0;
            }

            final int amountPerOutput = amount / outputTunnels;
            int overflow = amountPerOutput == 0 ? amount : amount % amountPerOutput;

            for (var target : outputs) {
                try (CapabilityGuard capabilityGuard = target.getAdjacentCapability()) {
                    final ResourceHandler<T> output = capabilityGuard.get();
                    final int toSend = amountPerOutput + overflow;

                    final int received = output.insert(resource, toSend, tx);

                    overflow = toSend - received;
                    total += received;
                }
            }

            deductTransportCost(total, keyType, tx);
            return total;
        }
    }

    private class OutputStorage implements ResourceHandler<T> {
        @Override
        public int extract(T resource, int maxAmount, TransactionContext tx) {
            try (CapabilityGuard input = getInputCapability()) {
                int extracted = input.get().extract(resource, maxAmount, tx);
                deductTransportCost(extracted, keyType, tx);
                return extracted;
            }
        }

        @Override
        public int extract(int index, T resource, int amount, TransactionContext tx) {
            try (CapabilityGuard input = getInputCapability()) {
                int extracted = input.get().extract(index, resource, amount, tx);
                deductTransportCost(extracted, keyType, tx);
                return extracted;
            }
        }

        @Override
        public int size() {
            try (CapabilityGuard input = getInputCapability()) {
                return input.get().size();
            }
        }

        @Override
        public T getResource(int index) {
            try (CapabilityGuard input = getInputCapability()) {
                return input.get().getResource(index);
            }
        }

        @Override
        public long getAmountAsLong(int index) {
            try (CapabilityGuard input = getInputCapability()) {
                return input.get().getAmountAsLong(index);
            }
        }

        @Override
        public long getCapacityAsLong(int index, T resource) {
            try (CapabilityGuard input = getInputCapability()) {
                return input.get().getCapacityAsLong(index, resource);
            }
        }

        @Override
        public boolean isValid(int index, T resource) {
            try (CapabilityGuard input = getInputCapability()) {
                return input.get().isValid(index, resource);
            }
        }

        @Override
        public int insert(int index, T resource, int amount, TransactionContext transaction) {
            return 0; // This only allows extraction
        }

        @Override
        public int insert(T resource, int amount, TransactionContext transaction) {
            return 0; // This only allows extraction
        }
    }
}
