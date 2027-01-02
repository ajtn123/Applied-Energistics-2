package appeng.client.render.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

import appeng.client.model.SpinnableVariant;
import appeng.core.AppEng;

// TODO 26.1: Remove in favor of native vanilla Z rotations
public class SingleSpinnableVariant extends SingleVariant {
    public SingleSpinnableVariant(BlockStateModelPart model) {
        super(model);
    }

    public record Unbaked(SpinnableVariant variant) implements CustomUnbakedBlockStateModel {
        public static final Identifier ID = AppEng.makeId("spinnable_variant");
        public static final MapCodec<Unbaked> MAP_CODEC = SpinnableVariant.MAP_CODEC.xmap(Unbaked::new,
                Unbaked::variant);
        public static final Codec<Unbaked> CODEC = MAP_CODEC.codec();

        public Unbaked(SpinnableVariant variant) {
            this.variant = variant;
        }

        public BlockStateModel bake(ModelBaker p_410856_) {
            return new SingleVariant(this.variant.bake(p_410856_));
        }

        public void resolveDependencies(ResolvableModel.Resolver p_410724_) {
            this.variant.resolveDependencies(p_410724_);
        }

        public SpinnableVariant variant() {
            return this.variant;
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
