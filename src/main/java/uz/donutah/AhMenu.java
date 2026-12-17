package uz.donutah;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public class AhMenu extends ChestMenu {
    private final SimpleContainer container;
    private final List<AuctionHouse.Listing> shown = new ArrayList<>();
    private final ServerPlayer viewer;

    public AhMenu(int id, Inventory inv, SimpleContainer container, ServerPlayer viewer) {
        super(MenuType.GENERIC_9x6, id, inv, container, 6);
        this.container = container;
        this.viewer = viewer;
        refresh();
    }

    private void refresh() {
        shown.clear();
        for (int i = 0; i < 54; i++) container.setItem(i, ItemStack.EMPTY);
        int i = 0;
        for (AuctionHouse.Listing l : DonutAh.ah.all()) {
            if (i >= 45) break;
            ItemStack d = l.stack.copy();
            boolean own = viewer.getUUID().equals(l.sellerUuid);
            List<Component> lore = List.of(
                    Component.literal("Narx: " + Economy.fmt(l.price)).withStyle(ChatFormatting.GREEN),
                    Component.literal("Sotuvchi: " + l.seller).withStyle(ChatFormatting.GRAY),
                    Component.literal(own ? "Bosing: e'lonni bekor qilish" : "Bosing: sotib olish")
                            .withStyle(ChatFormatting.YELLOW));
            d.set(DataComponents.LORE, new ItemLore(lore));
            container.setItem(i, d);
            shown.add(l);
            i++;
        }
        for (int s = 45; s < 54; s++) {
            ItemStack pane = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
            pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
            container.setItem(s, pane);
        }
        ItemStack bal = new ItemStack(Items.GOLD_INGOT);
        bal.set(DataComponents.CUSTOM_NAME, Component.literal("Balans: " + Economy.fmt(DonutAh.economy.get(viewer.getUUID())))
                .withStyle(ChatFormatting.GOLD));
        container.setItem(49, bal);
    }

    private void msg(String t, ChatFormatting c) {
        viewer.sendSystemMessage(Component.literal("[AH] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(t).withStyle(c)));
    }

    private void click(int slot) {
        if (slot >= shown.size()) return;
        AuctionHouse.Listing l = shown.get(slot);
        if (!DonutAh.ah.all().contains(l)) { msg("Bu e'lon allaqachon yo'q.", ChatFormatting.RED); refresh(); return; }
        if (viewer.getUUID().equals(l.sellerUuid)) {
            if (DonutAh.ah.remove(l)) give(l.stack.copy());
            msg("E'lon bekor qilindi.", ChatFormatting.YELLOW);
        } else {
            if (!DonutAh.economy.take(viewer.getUUID(), l.price)) {
                msg("Pul yetarli emas! Kerak: " + Economy.fmt(l.price), ChatFormatting.RED);
                return;
            }
            if (!DonutAh.ah.remove(l)) { DonutAh.economy.add(viewer.getUUID(), l.price); refresh(); return; }
            give(l.stack.copy());
            msg("Sotib olindi: " + Economy.fmt(l.price), ChatFormatting.GREEN);
        }
        refresh();
    }

    private void give(ItemStack s) {
        if (!viewer.getInventory().add(s)) viewer.drop(s, false);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < 45 && type == ClickType.PICKUP) click(slotId);
        broadcastFullState();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
