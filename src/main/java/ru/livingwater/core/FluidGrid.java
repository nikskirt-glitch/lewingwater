package ru.livingwater.core;

/** Мир глазами физики: только количество жидкости в клетках. Без зависимостей от Minecraft. */
public interface FluidGrid {
    /** Стена: туда жидкость не течёт. */
    int SOLID = -1;
    /** Другая жидкость (вода для лавы и наоборот). */
    int OTHER = -2;

    /** SOLID, OTHER или количество 0..8. */
    int amount(int x, int y, int z);

    void set(int x, int y, int z, int amount);

    /** Жидкость из (x,y,z) коснулась другой жидкости в (ox,oy,oz). Реализация обязана забрать объём. */
    void react(int x, int y, int z, int ox, int oy, int oz);
}
