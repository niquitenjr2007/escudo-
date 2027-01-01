package dev.escudo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Clic derecho: encender/apagar. Agachado + clic derecho: cambiar tamaño (1 a 10).
 * El estado vive en el NBT del objeto, que Minecraft sincroniza solo: no hacen falta paquetes.
 */
public class EscudoItem extends Item {
    public EscudoItem(Properties properties) { super(properties); }

    public static int size(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int size = tag == null ? 0 : tag.getInt("Size");
        return size < 1 ? 3 : Math.min(size, 10);
    }

    public static boolean isActive(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean("Active");
    }

    /** El escudo encendido que el jugador tiene en cualquiera de las manos, o vacío. */
    public static ItemStack held(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof EscudoItem && isActive(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                int next = size(stack) % 10 + 1;
                stack.getOrCreateTag().putInt("Size", next);
                player.displayClientMessage(Component.translatable("message.escudo.size", next), true);
            } else {
                boolean on = !isActive(stack);
                stack.getOrCreateTag().putBoolean("Active", on);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                        SoundSource.PLAYERS, 0.8f, 1.6f);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Evita que la mano "salte" cada vez que cambia el NBT. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("message.escudo.size", size(stack)));
        tooltip.add(Component.translatable("item.escudo.escudo.tip"));
    }
}
