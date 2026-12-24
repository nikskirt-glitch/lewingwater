import java.util.*;
import ru.livingwater.core.*;

/** Проверка физики без Minecraft: javac -d out src/main/java/ru/livingwater/core/*.java tests/PhysicsTest.java */
public class PhysicsTest {
    static final class Box implements FluidGrid {
        final int w, h, d;
        final int[][][] c;
        Box(int w, int h, int d) { this.w = w; this.h = h; this.d = d; c = new int[w][h][d]; }
        boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < w && y < h && z < d; }
        public int amount(int x, int y, int z) { return in(x, y, z) ? c[x][y][z] : SOLID; }
        public void set(int x, int y, int z, int a) {
            if (!in(x, y, z) || c[x][y][z] < 0 || a < 0 || a > 8) throw new AssertionError("bad set " + a);
            c[x][y][z] = a;
        }
        public void react(int x, int y, int z, int ox, int oy, int oz) { throw new AssertionError(); }
        int volume() { int s = 0; for (int[][] p : c) for (int[] r : p) for (int v : r) if (v > 0) s += v; return s; }
        /** Гоняет физику до покоя, возвращает число проходов. */
        int settle(FlowRules rules, int max) {
            Random rnd = new Random(1);
            for (int pass = 0; pass < max; pass++) {
                boolean moved = false;
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++)
                        for (int z = 0; z < d; z++)
                            moved |= FluidPhysics.step(this, x, y, z, rules, rnd.nextInt(4)).moved();
                if (!moved) return pass;
            }
            throw new AssertionError("вода не успокоилась");
        }
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("OK  " + what);
    }

    public static void main(String[] args) {
        FlowRules water = new FlowRules(2, 24, 2048, true);

        Box b = new Box(7, 8, 7);
        for (int y = 1; y < 8; y++) b.c[3][y][3] = 8;
        int v = b.volume();
        b.settle(water, 2000);
        check(b.volume() == v, "столб воды: объём сохранён (" + v + ")");
        int min = 8, max = 0;
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) { min = Math.min(min, b.c[x][0][z]); max = Math.max(max, b.c[x][0][z]); }
        check(max - min <= 1, "столб растёкся ровным слоем (" + min + ".." + max + ")");

        // Сообщающиеся сосуды: два колодца соединены трубой по дну
        Box u = new Box(5, 8, 1);
        for (int x = 1; x <= 3; x++) for (int y = 1; y < 8; y++) u.c[x][y][0] = FluidGrid.SOLID;
        for (int y = 0; y < 8; y++) u.c[0][y][0] = 8;
        v = u.volume();
        u.settle(water, 5000);
        int left = 0, right = 0;
        for (int y = 0; y < 8; y++) { left += u.c[0][y][0]; right += u.c[4][y][0]; }
        check(u.volume() == v, "сообщающиеся сосуды: объём сохранён");
        check(Math.abs(left - right) <= 8, "сообщающиеся сосуды: уровни сравнялись (" + left + " / " + right + ")");

        // Тонкая лужа стекает с края
        Box e = new Box(6, 3, 1);
        for (int x = 0; x < 3; x++) e.c[x][0][0] = FluidGrid.SOLID;
        for (int x = 3; x < 6; x++) e.c[x][0][0] = 0;
        e.c[0][1][0] = 1;
        e.settle(water, 100);
        check(e.c[3][0][0] + e.c[4][0][0] + e.c[5][0][0] == 1, "лужа нашла обрыв и стекла");

        // Случайные пещеры
        Random r = new Random(42);
        for (int t = 0; t < 300; t++) {
            Box g = new Box(8, 6, 8);
            for (int x = 0; x < 8; x++) for (int y = 0; y < 6; y++) for (int z = 0; z < 8; z++) {
                int p = r.nextInt(100);
                g.c[x][y][z] = p < 25 ? FluidGrid.SOLID : p < 45 ? 1 + r.nextInt(8) : 0;
            }
            int before = g.volume();
            g.settle(new FlowRules(2 + t % 3, 4 + r.nextInt(20), 32 + r.nextInt(500), t % 2 == 0), 20000);
            if (g.volume() != before) throw new AssertionError("объём изменился, тест " + t);
        }
        check(true, "300 случайных пещер: объём сохраняется, вода всегда успокаивается");
    }
}
