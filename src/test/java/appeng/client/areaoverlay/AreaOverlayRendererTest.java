package appeng.client.areaoverlay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.junit.jupiter.api.Test;
import org.mockito.Answers;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.Vec3;

import appeng.client.areaoverlay.AreaOverlayRenderer.Area;
import appeng.client.areaoverlay.AreaOverlayRenderer.Wall;
import appeng.util.BootstrapMinecraft;

@BootstrapMinecraft
class AreaOverlayRendererTest {
    private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);

    @Test
    void wallsSurroundTheArea() {
        var chunks = Set.of(new ChunkPos(0, 0), new ChunkPos(1, 0), new ChunkPos(0, 1));
        var area = Area.of(chunks, LEVEL, -1);

        assertThat(area.chunks()).containsExactlyInAnyOrderElementsOf(chunks);
        assertThat(area.walls()).containsExactlyInAnyOrder(
                new Wall(0, 0, 16, 0), new Wall(16, 0, 32, 0), // North
                new Wall(32, 0, 32, 16), new Wall(16, 16, 16, 32), // East
                new Wall(32, 16, 16, 16), new Wall(16, 32, 0, 32), // South
                new Wall(0, 32, 0, 16), new Wall(0, 16, 0, 0)); // West
        // The first chunk has no wall at the corner that all three share
        assertThat(area.corners()).hasSize(11).filteredOn(new ColumnPos(16, 16)::equals).hasSize(2);
        assertThat(area.bottom()).isEqualTo(-64);
        assertThat(area.top()).isEqualTo(320);
    }

    @Test
    void positionsAreExactFarAway() {
        var vertices = mock(VertexConsumer.class, Answers.RETURNS_SELF);
        var buffers = mock(MultiBufferSource.BufferSource.class);
        when(buffers.getBuffer(any())).thenReturn(vertices);
        var area = Area.of(Set.of(new ChunkPos(1_800_000, 0)), LEVEL, -1);

        AreaOverlayRenderer.draw(List.of(area), new Vec3(28_800_000.25, 70, 8), new PoseStack().last(), buffers);

        verify(vertices, atLeastOnce()).addVertex(any(PoseStack.Pose.class), eq(-0.25f), eq(-134f), eq(-8f));
        verify(vertices, atLeastOnce()).addVertex(any(PoseStack.Pose.class), eq(15.75f), eq(250f), eq(8f));
    }
}
