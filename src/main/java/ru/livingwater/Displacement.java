package ru.livingwater;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Поставленный в жидкость блок не уничтожает её, а вытесняет. */
public final class Displacement {
    private static final Direction[] ORDER = {
            Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private Displacement() {
    }

    public static void push(ServerLevel level, BlockPos pos, int amount, boolean lava) {
        LevelGrid grid = new LevelGrid(level, lava);
        for (Direction dir : ORDER) {
            if (amount <= 0) return;
            amount = fill(grid, pos.relative(dir), amount);
        }
        // Всё занято: поднимаемся по столбу жидкости до свободного места
        BlockPos.MutableBlockPos up = pos.mutable().move(Direction.UP);
        for (int i = 0; i < 64 && amount > 0; i++) {
            if (grid.amount(up.getX(), up.getY(), up.getZ()) < 0) return;
            amount = fill(grid, up, amount);
            up.move(Direction.UP);
        }
    }

    private static int fill(LevelGrid grid, BlockPos pos, int amount) {
        int have = grid.amount(pos.getX(), pos.getY(), pos.getZ());
        if (have < 0 || have >= 8) return amount;
        int moved = Math.min(amount, 8 - have);
        grid.set(pos.getX(), pos.getY(), pos.getZ(), have + moved);
        return amount - moved;
    }
}
