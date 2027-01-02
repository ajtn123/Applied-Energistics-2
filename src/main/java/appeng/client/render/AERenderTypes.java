package appeng.client.render;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

import appeng.core.AppEng;

public final class AERenderTypes {

    private AERenderTypes() {
    }

    /**
     * Similar to {@link RenderTypes#LINES}, but with inverted depth test.
     */
    public static final RenderType LINES_BEHIND_BLOCK = RenderType.create(
            "ae2:lines_behind_block",
            RenderSetup.builder(AERenderPipelines.LINES_BEHIND_BLOCK)
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .setOutputTarget(OutputTarget.ITEM_ENTITY_TARGET)
                    .createRenderSetup());

    public static final RenderType SPATIAL_SKYBOX = RenderType.create(
            "ae2_spatial_sky_skybox",
            RenderSetup.builder(AERenderPipelines.SPATIAL_SKYBOX).bufferSize(8192).createRenderSetup());

    public static final RenderType LIGHTNING_FX = RenderType.create(
            "ae2_lightning_fx",
            RenderSetup.builder(AERenderPipelines.LIGHTNING_FX)
                    .bufferSize(8192)
                    .withTexture("Sampler0", SingleQuadParticle.Layer.OPAQUE.textureAtlasLocation())
                    .useLightmap()
                    .createRenderSetup());

    /**
     * Lines along the edges of a shown area. They brighten what is behind them.
     */
    public static final RenderType AREA_LINES = RenderType.create(
            "ae2:area_lines",
            RenderSetup.builder(AERenderPipelines.AREA_LINES).createRenderSetup());

    /**
     * The parts of {@link #AREA_LINES} that are behind blocks.
     */
    public static final RenderType AREA_LINES_BEHIND_BLOCK = RenderType.create(
            "ae2:area_lines_behind_block",
            RenderSetup.builder(AERenderPipelines.LINES_BEHIND_BLOCK).createRenderSetup());

    /**
     * The LEDs are only colored by their vertices, but the pipeline is based on the one of {@link RenderTypes#eyes},
     * which requires a texture.
     */
    public static final RenderType STORAGE_CELL_LEDS = RenderType.create(
            "ae2_drive_leds",
            RenderSetup.builder(AERenderPipelines.STORAGE_CELL_LEDS)
                    .bufferSize(32565)
                    .withTexture("Sampler0", AppEng.makeId("textures/white.png"))
                    .createRenderSetup());

}
