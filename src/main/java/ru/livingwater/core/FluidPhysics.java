package ru.livingwater.core;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Конечная жидкость: объём не появляется и не исчезает.
 * Каждый ход либо опускает жидкость, либо выравнивает уровни, либо приближает лужу к краю,
 * поэтому вода всегда когда-нибудь успокаивается.
 */
public final class FluidPhysics {
    public static final int FULL = 8;
    /** Как далеко тонкая лужа "чувствует" край по сухому полу. */
    private static final int EDGE = 4;
    private static final int[][] SIDES = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    public record Result(boolean moved, int fallen, int spread) {
        static final Result NONE = new Result(false, 0, 0);
    }

    private record Node(int x, int y, int z, int firstX, int firstZ, int dry) {
    }

    private FluidPhysics() {
    }

    public static Result step(FluidGrid g, int x, int y, int z, FlowRules rules, int rotation) {
        int a = g.amount(x, y, z);
        if (a <= 0) return Result.NONE;

        // 1. Падение
        int fallen = 0;
        int below = g.amount(x, y - 1, z);
        if (below == FluidGrid.OTHER) {
            g.react(x, y, z, x, y - 1, z);
            return new Result(true, 0, 0);
        }
        if (below >= 0 && below < FULL) {
            fallen = Math.min(a, FULL - below);
            g.set(x, y - 1, z, below + fallen);
            a -= fallen;
            g.set(x, y, z, a);
            if (a == 0) return new Result(true, fallen, 0);
        }

        // 2. Растекание на 4 стороны
        int[] side = new int[4];
        for (int i = 0; i < 4; i++) {
            side[i] = g.amount(x + SIDES[i][0], y, z + SIDES[i][1]);
            if (side[i] == FluidGrid.OTHER) {
                g.react(x, y, z, x + SIDES[i][0], y, z + SIDES[i][1]);
                return new Result(true, fallen, 0);
            }
        }
        int[] before = side.clone();
        int spread = 0;
        while (true) {
            int best = -1;
            for (int k = 0; k < 4; k++) {
                int i = Math.floorMod(k + rotation, 4);
                if (side[i] >= 0 && a - side[i] >= rules.minDiff() && (best < 0 || side[i] < side[best])) best = i;
            }
            if (best < 0) break;
            side[best]++;
            a--;
            spread++;
        }
        if (spread > 0) {
            g.set(x, y, z, a);
            for (int i = 0; i < 4; i++) {
                if (side[i] != before[i]) g.set(x + SIDES[i][0], y, z + SIDES[i][1], side[i]);
            }
            return new Result(true, fallen, spread);
        }
        if (fallen > 0) return new Result(true, fallen, 0);

        // 3. Дальний поиск: выравнивание, давление, стекание с края. Только с поверхности.
        if (g.amount(x, y + 1, z) > 0) return Result.NONE;
        return search(g, x, y, z, a, rules, rotation);
    }

    private static Result search(FluidGrid g, int x, int y, int z, int a, FlowRules rules, int rotation) {
        ArrayDeque<Node> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        queue.add(new Node(x, y, z, 0, 0, 0));
        seen.add(key(0, 0, 0));
        int visited = 0;
        while (!queue.isEmpty() && visited < rules.nodes()) {
            Node c = queue.poll();
            visited++;
            for (int d = 0; d < 6; d++) {
                int nx = c.x, ny = c.y, nz = c.z;
                if (d < 4) {
                    int[] s = SIDES[Math.floorMod(d + rotation, 4)];
                    nx += s[0];
                    nz += s[1];
                } else {
                    // Вверх и вниз вода ходит только под давлением и только внутри самой воды
                    if (!rules.pressure() || c.dry > 0) continue;
                    ny += d == 4 ? -1 : 1;
                    if (ny > y) continue;
                }
                if (Math.abs(nx - x) + Math.abs(nz - z) > rules.distance()) continue;
                if (!seen.add(key(nx - x, ny - y, nz - z))) continue;
                int v = g.amount(nx, ny, nz);
                if (v < 0) continue;

                int firstX = c.firstX, firstZ = c.firstZ;
                if (c.x == x && c.y == y && c.z == z && ny == y) {
                    firstX = nx;
                    firstZ = nz;
                }

                // Есть место ниже нашего уровня (через воду)
                if (ny < y && v < FULL && c.dry == 0) {
                    int m = Math.min(a, FULL - v);
                    g.set(nx, ny, nz, v + m);
                    g.set(x, y, z, a - m);
                    return new Result(true, 0, m);
                }
                if (ny == y) {
                    // Выравнивание поверхности
                    if (c.dry == 0 && a - v >= rules.minDiff()) {
                        g.set(nx, ny, nz, v + 1);
                        g.set(x, y, z, a - 1);
                        return new Result(true, 0, 1);
                    }
                    boolean fromStart = c.x == x && c.y == y && c.z == z;
                    if (v == 0 && (fromStart || c.dry > 0)) {
                        int under = g.amount(nx, ny - 1, nz);
                        if (under >= 0 && under < FULL) {
                            // Край: лужа делает один шаг в его сторону
                            boolean adjacent = nx == firstX && nz == firstZ;
                            if (adjacent || g.amount(firstX, y, firstZ) == 0) {
                                g.set(firstX, y, firstZ, a);
                                g.set(x, y, z, 0);
                                return new Result(true, 0, a);
                            }
                            continue;
                        }
                        if (c.dry < EDGE && a < rules.minDiff()) {
                            queue.add(new Node(nx, ny, nz, firstX, firstZ, c.dry + 1));
                        }
                        continue;
                    }
                }
                if (v > 0 && c.dry == 0) queue.add(new Node(nx, ny, nz, firstX, firstZ, 0));
            }
        }
        return Result.NONE;
    }

    private static long key(int dx, int dy, int dz) {
        return ((long) (dx + 1024) << 32) | ((long) (dy + 1024) << 16) | (dz + 1024);
    }
}
