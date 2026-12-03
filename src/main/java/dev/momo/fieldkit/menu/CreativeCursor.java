package dev.momo.fieldkit.menu;

import dev.momo.fieldkit.FieldKit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public record CreativeCursor(int menuId,ItemStack stack) implements CustomPacketPayload {
    public static final Type<CreativeCursor> TYPE=new Type<>(FieldKit.id("creative_cursor"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CreativeCursor> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,CreativeCursor::menuId,ItemStack.OPTIONAL_STREAM_CODEC,CreativeCursor::stack,CreativeCursor::new);
    @Override public Type<CreativeCursor> type(){return TYPE;}
    public void apply(ServerPlayer p){
        if(!p.isCreative() || !p.isAlive() || !(p.containerMenu instanceof FieldMenu menu) || menu.containerId!=menuId)return;
        if(!stack.isEmpty() && (stack.getCount()>stack.getMaxStackSize() || !stack.isItemEnabled(p.level().enabledFeatures())))return;
        menu.setCarried(stack.copy());
        menu.broadcastChanges();
    }
}
