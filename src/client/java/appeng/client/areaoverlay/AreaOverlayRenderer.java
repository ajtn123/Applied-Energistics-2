package appeng.client.areaoverlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import appeng.client.render.AERenderTypes;
import appeng.core.AppEng;
import appeng.core.areaoverlay.AreaOverlayManager;

/**
 * Shows the chunks of an area, such as those that a Spatial Anchor keeps loaded. Each chunk has a floor, and walls with
 * lines along their edges surround the area. Behind blocks, only the lines are visible, and faintly.
 */
public final class AreaOverlayRenderer {

    private static final ContextKey<List<Area>> AREAS = new ContextKey<>(AppEng.makeId("area_overlays"));
    private static final int HIDDEN_LINE_COLOR = 0x30FFFFFF;
    private static final float LINE_WIDTH = 3;

    private AreaOverlayRenderer() {
    }

    public static void extract(ExtractLevelRenderStateEvent event) {
        var level = event.getLevel();
        var areas = new ArrayList<Area>();
        for (var source : AreaOverlayManager.getInstance().getVisible()) {
            if (source.getOverlaySourceLocation().isInWorld(level)) {
                areas.add(Area.of(source.getOverlayChunks(), level, source.getOverlayColor()));
            }
        }
        event.getRenderState().setRenderData(AREAS, areas);
    }

    public static void render(RenderLevelStageEvent.AfterWeather event) {
        var state = event.getLevelRenderState();
        var areas = state.getRenderDataOrDefault(AREAS, List.of());
        if (!areas.isEmpty()) {
            draw(areas, state.cameraRenderState.pos, event.getPoseStack().last(),
                    Minecraft.getInstance().renderBuffers().bufferSource());
        }
    }

    static void draw(List<Area> areas, Vec3 camera, PoseStack.Pose pose, MultiBufferSource.BufferSource buffers) {
        var hiddenLines = new Canvas(buffers.getBuffer(AERenderTypes.AREA_LINES_BEHIND_BLOCK), pose, camera);
        areas.forEach(area -> area.drawLines(hiddenLines, HIDDEN_LINE_COLOR));
        buffers.endBatch(AERenderTypes.AREA_LINES_BEHIND_BLOCK);

        var faces = new Canvas(buffers.getBuffer(RenderTypes.debugQuads()), pose, camera);
        areas.forEach(area -> area.drawFaces(faces));
        buffers.endBatch(RenderTypes.debugQuads());

        var lines = new Canvas(buffers.getBuffer(AERenderTypes.AREA_LINES), pose, camera);
        areas.forEach(area -> area.drawLines(lines, area.color));
        buffers.endBatch(AERenderTypes.AREA_LINES);
    }

    /**
     * What is drawn of an area. Walls and corners are where a chunk has no neighbor in the area.
     */
    record Area(List<ChunkPos> chunks, List<Wall> walls, List<ColumnPos> corners, int bottom, int top, int color) {

        static Area of(Set<ChunkPos> chunks, LevelHeightAccessor level, int color) {
            var walls = new ArrayList<Wall>();
            var corners = new ArrayList<ColumnPos>();
            for (var chunk : chunks) {
                for (var side : Direction.Plane.HORIZONTAL) {
                    var wall = Wall.of(chunk, side);
                    boolean open = isOpen(chunks, chunk, side);
                    if (open) {
                        walls.add(wall);
                    }
                    if (open || isOpen(chunks, chunk, side.getClockWise())) {
                        corners.add(new ColumnPos(wall.x2, wall.z2));
                    }
                }
            }
            return new Area(List.copyOf(chunks), walls, corners, level.getMinY(), level.getMaxY() + 1, color);
        }

        private static boolean isOpen(Set<ChunkPos> chunks, ChunkPos chunk, Direction side) {
            return !chunks.contains(new ChunkPos(chunk.x() + side.getStepX(), chunk.z() + side.getStepZ()));
        }

        void drawLines(Canvas canvas, int color) {
            for (var corner : corners) {
                canvas.line(corner.x(), bottom, corner.z(), corner.x(), top, corner.z(), color);
            }
            for (var wall : walls) {
                canvas.line(wall.x1, bottom, wall.z1, wall.x2, bottom, wall.z2, color);
                canvas.line(wall.x1, top, wall.z1, wall.x2, top, wall.z2, color);
            }
        }

        void drawFaces(Canvas canvas) {
            for (var wall : walls) {
                canvas.vertex(wall.x1, bottom, wall.z1, color);
                canvas.vertex(wall.x2, bottom, wall.z2, color);
                canvas.vertex(wall.x2, top, wall.z2, color);
                canvas.vertex(wall.x1, top, wall.z1, color);
            }
            for (var chunk : chunks) {
                int x = chunk.getMinBlockX();
                int z = chunk.getMinBlockZ();
                canvas.vertex(x, bottom, z, color);
                canvas.vertex(x, bottom, z + 16, color);
                canvas.vertex(x + 16, bottom, z + 16, color);
                canvas.vertex(x + 16, bottom, z, color);
            }
        }
    }

    /**
     * One side of a chunk, from its left to its right corner as seen from the middle of the chunk.
     */
    record Wall(int x1, int z1, int x2, int z2) {

        static Wall of(ChunkPos chunk, Direction side) {
            int x = chunk.getMiddleBlockX() + 8 * side.getStepX();
            int z = chunk.getMiddleBlockZ() + 8 * side.getStepZ();
            var right = side.getClockWise();
            return new Wall(x - 8 * right.getStepX(), z - 8 * right.getStepZ(),
                    x + 8 * right.getStepX(), z + 8 * right.getStepZ());
        }
    }

    /**
     * Takes positions in the level. Moving them to the camera before they become floats keeps them exact far away from
     * the origin.
     */
    private record Canvas(VertexConsumer out, PoseStack.Pose pose, Vec3 camera) {

        VertexConsumer vertex(int x, int y, int z, int color) {
            return out.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z))
                    .setColor(color);
        }

        void line(int x1, int y1, int z1, int x2, int y2, int z2, int color) {
            int nx = Integer.signum(x2 - x1);
            int ny = Integer.signum(y2 - y1);
            int nz = Integer.signum(z2 - z1);
            vertex(x1, y1, z1, color).setNormal(pose, nx, ny, nz).setLineWidth(LINE_WIDTH);
            vertex(x2, y2, z2, color).setNormal(pose, nx, ny, nz).setLineWidth(LINE_WIDTH);
        }
    }
}
