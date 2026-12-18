package dev.southside.gui.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The decorative island's block layout.
 *
 * <p>The GUI diorama and the playable "join the menu island" world both build from this list, so the
 * two views can never drift apart. Coordinates are in diorama space: the grass layer sits at y = -1
 * and the top surface is y = 0.
 */
public final class MenuIslandLayout {
    public static final int TREE_ROOT_X = -2;
    public static final int TREE_ROOT_Z = -1;
    private static final long TREE_SEED = 2L;
    private static final List<Placement> ISLAND = createIsland();
    private static final List<Placement> TREE = createTree();

    private MenuIslandLayout() {}

    public static List<Placement> island() {
        return ISLAND;
    }

    public static List<Placement> tree() {
        return TREE;
    }

    public record Placement(BlockPos pos, BlockState state) {
        Placement(int x, int y, int z, BlockState state) {
            this(new BlockPos(x, y, z), state);
        }
    }

    private static List<Placement> createIsland() {
        List<Placement> blocks = new ArrayList<>(72);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();

        // An uneven grass outline, with a clear front edge for the seated player.
        addIslandRow(blocks, grass, -1, -4, -2, 0);
        addIslandRow(blocks, grass, -1, -3, -3, 1);
        addIslandRow(blocks, grass, -1, -2, -4, 2);
        addIslandRow(blocks, grass, -1, -1, -4, 3);
        addIslandRow(blocks, grass, -1, 0, -3, 2);
        addIslandRow(blocks, grass, -1, 1, -2, -1);

        // Each lower layer lies beneath the one above, forming a connected floating island.
        addIslandRow(blocks, dirt, -2, -3, -2, 0);
        addIslandRow(blocks, dirt, -2, -2, -3, 1);
        addIslandRow(blocks, dirt, -2, -1, -3, 2);
        addIslandRow(blocks, dirt, -2, 0, -2, 1);
        addIslandRow(blocks, stone, -3, -2, -2, 0);
        addIslandRow(blocks, stone, -3, -1, -2, 1);
        addIslandRow(blocks, stone, -3, 0, -1, 0);
        addIslandRow(blocks, stone, -4, -2, -1, -1);
        addIslandRow(blocks, stone, -4, -1, -1, 0);

        blocks.add(new Placement(-1, 0, 0, Blocks.POPPY.defaultBlockState()));
        blocks.add(new Placement(2, 0, -1, Blocks.DANDELION.defaultBlockState()));
        blocks.add(new Placement(-3, 0, -2, Blocks.AZURE_BLUET.defaultBlockState()));
        blocks.add(new Placement(1, 0, -2, Blocks.SHORT_GRASS.defaultBlockState()));
        blocks.add(new Placement(0, 0, -3, Blocks.SHORT_GRASS.defaultBlockState()));
        blocks.add(new Placement(-3, 0, -1, Blocks.SHORT_GRASS.defaultBlockState()));
        return List.copyOf(blocks);
    }

    private static void addIslandRow(List<Placement> blocks, BlockState state, int y, int z, int minX, int maxX) {
        for (int x = minX; x <= maxX; x++) blocks.add(new Placement(x, y, z, state));
    }

    private static List<Placement> createTree() {
        // Minecraft 1.21.4's ordinary oak: StraightTrunkPlacer(4, 2, 0) and
        // BlobFoliagePlacer(radius=2, offset=0, height=3), sampled once without a world.
        RandomSource random = RandomSource.create(TREE_SEED);
        // Keep the bound-one draw: vanilla consumes it before sampling foliage corners.
        int trunkHeight = 4 + random.nextInt(3) + random.nextInt(1);
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState();
        List<Placement> blocks = new ArrayList<>(64);
        for (int y = 0; y < trunkHeight; y++) {
            blocks.add(new Placement(TREE_ROOT_X, y, TREE_ROOT_Z, log));
        }

        for (int layer = 0; layer >= -3; layer--) {
            // Java's truncating division gives vanilla's top-down radii: 1, 1, 2, 2.
            int radius = Math.max(1 - layer / 2, 0);
            int y = trunkHeight + layer;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    boolean corner = Math.abs(x) == radius && Math.abs(z) == radius;
                    if (corner && (random.nextInt(2) == 0 || layer == 0)) continue;
                    // Vanilla foliage cannot replace the logs already occupying the center.
                    if (x == 0 && z == 0 && y < trunkHeight) continue;
                    blocks.add(new Placement(TREE_ROOT_X + x, y, TREE_ROOT_Z + z, leaves));
                }
            }
        }
        return List.copyOf(blocks);
    }
}
