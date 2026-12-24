package ru.livingwater.core;

/**
 * @param minDiff  разница уровней, при которой жидкость перетекает вбок (2 = вода, больше = гуще)
 * @param distance на сколько блоков по горизонтали искать место ниже
 * @param nodes    сколько клеток максимум осматривать за один поиск
 * @param pressure сообщающиеся сосуды: вода может подниматься до уровня источника
 */
public record FlowRules(int minDiff, int distance, int nodes, boolean pressure) {
}
