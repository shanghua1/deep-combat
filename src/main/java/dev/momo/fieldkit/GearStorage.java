package dev.momo.fieldkit;

import dev.momo.fieldkit.layout.SlotGroup;
import java.util.List;

public interface GearStorage {
    List<SlotGroup> compartments();
    int gridWidth();
    int gridHeight();
    int capacity();
}
