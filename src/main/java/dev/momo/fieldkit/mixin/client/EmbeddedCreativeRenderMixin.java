package dev.momo.fieldkit.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.momo.fieldkit.client.FloatingCreativeInventory;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerScreen.class)
public abstract class EmbeddedCreativeRenderMixin {
    // Only the owning field screen should publish screen-wide overlay events.
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;",remap=false))
    private Event fieldkit$overlayEvent(IEventBus bus,Event event,Operation<Event> post) {
        if((Object)this instanceof FloatingCreativeInventory)return event;
        return post.call(bus,event);
    }
}
