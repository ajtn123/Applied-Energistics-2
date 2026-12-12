package appeng.core.definitions;

import java.util.Map;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import appeng.api.stacks.AEItemKey;
import appeng.core.AppEng;

public final class AEAttachmentTypes {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister
            .create(NeoForgeRegistries.ATTACHMENT_TYPES, AppEng.MOD_ID);

    public static final Supplier<AttachmentType<Boolean>> HOLDING_CTRL = ATTACHMENT_TYPES.register("ctrl",
            () -> AttachmentType.builder(() -> false).build());
    public static final Supplier<AttachmentType<Map<Direction, AEItemKey>>> DISPATCHED_PATTERNS = ATTACHMENT_TYPES
            .register("dispatched_patterns", () -> AttachmentType.<Map<Direction, AEItemKey>>builder(Map::of)
                    .serialize(Codec.unboundedMap(Direction.CODEC, AEItemKey.CODEC).fieldOf("patterns"))
                    .build());

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
