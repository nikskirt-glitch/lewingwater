package ru.livingwater.core;

import java.util.ArrayList;
import java.util.List;

/** Зоны обычной воды и бесконечные источники. Сохраняются в папке мира. */
public final class Regions {
    public static final class Zone {
        public String dim;
        public int x1, y1, z1, x2, y2, z2;

        public Zone(String dim, int ax, int ay, int az, int bx, int by, int bz) {
            this.dim = dim;
            x1 = Math.min(ax, bx);
            y1 = Math.min(ay, by);
            z1 = Math.min(az, bz);
            x2 = Math.max(ax, bx);
            y2 = Math.max(ay, by);
            z2 = Math.max(az, bz);
        }

        public boolean contains(String d, int x, int y, int z) {
            return dim.equals(d) && x >= x1 && x <= x2 && y >= y1 && y <= y2 && z >= z1 && z <= z2;
        }
    }

    public static final class Spring {
        public String dim;
        public int x, y, z;
        public boolean lava;

        public Spring(String dim, int x, int y, int z, boolean lava) {
            this.dim = dim;
            this.x = x;
            this.y = y;
            this.z = z;
            this.lava = lava;
        }
    }

    public List<Zone> zones = new ArrayList<>();
    public List<Spring> springs = new ArrayList<>();

    public boolean inZone(String dim, int x, int y, int z) {
        for (Zone zone : zones) if (zone.contains(dim, x, y, z)) return true;
        return false;
    }
}
