package dev.momo.fieldkit;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FieldSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, FieldKit.ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> IFAK_ZIP_OPEN = sound("ifak_zip_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> IFAK_ZIP_CLOSE = sound("ifak_zip_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_DRAW = sound("medical_draw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_GRAB = sound("medical_grab");
    public static final DeferredHolder<SoundEvent, SoundEvent> PILLS_FOIL_FLEX = sound("pills_foil_flex");
    public static final DeferredHolder<SoundEvent, SoundEvent> PILLS_POP = sound("pills_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> PILLS_RATTLE = sound("pills_rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANDAGE_VELCRO = sound("bandage_velcro");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANDAGE_WRAP = sound("bandage_wrap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANDAGE_PAT = sound("bandage_pat");
    public static final DeferredHolder<SoundEvent, SoundEvent> INJECTOR_CAP_POP = sound("injector_cap_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> INJECTOR_SPRING = sound("injector_spring");
    public static final DeferredHolder<SoundEvent, SoundEvent> INJECTOR_HISS = sound("injector_hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEAR_OPEN = sound("gear_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUNK_BOX_OPEN = sound("junk_box_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUNK_BOX_CLOSE = sound("junk_box_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATE_INSTALL = sound("plate_install");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLATE_REMOVE = sound("plate_remove");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEADSET_CLICK = sound("headset_click");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMOR_EQUIP = sound("armor_equip");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(FieldKit.id(name)));
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    public static void play(Level level, double x, double y, double z, SoundEvent sound, SoundSource source, float vol, float pitch) {
        if (!level.isClientSide) level.playSound(null, x, y, z, sound, source, vol, pitch);
    }

    public static void play(Player player, SoundEvent sound, float vol, float pitch) {
        play(player.level(), player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, vol, pitch);
    }

    private FieldSounds() {}
}
