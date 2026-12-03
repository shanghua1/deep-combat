package dev.momo.fieldkit.skill;

import java.util.Locale;

public enum Skill {
    LOAD(45, 4, 1), SPEED(60, 6, 1), HEALTH(12, 2, 0), TENACITY(30, 3, 0),
    STRENGTH(60, 6, 2), METABOLISM(18, 2, 0), PACK_MASTER(400, 150, 25), CARE(20, 10, 0);

    private final int base, growth, curve;
    Skill(int base, int growth, int curve) {
        this.base = base;
        this.growth = growth;
        this.curve = curve;
    }
    public String key() { return name().toLowerCase(Locale.ROOT); }
    public int startingLevel() { return this == PACK_MASTER ? 1 : 0; }
    public int maxLevel() { return this == PACK_MASTER ? 9 : 50; }
    public int nextCost(int level) {
        int n = level - startingLevel();
        return base + growth * n + curve * n * n / 4;
    }
    public int threshold(int level) {
        int total = 0;
        for (int n = startingLevel(); n < level; n++) total += nextCost(n);
        return total;
    }
    public int level(int total) {
        int level = startingLevel();
        while (level < maxLevel() && total >= nextCost(level)) {
            total -= nextCost(level);
            level++;
        }
        return level;
    }
}
