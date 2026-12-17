package uz.donutah;

import com.mojang.brigadier.arguments.LongArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;

public class DonutAh implements ModInitializer {
    public static Economy economy = new Economy();
    public static AuctionHouse ah = new AuctionHouse();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            Path root = server.getWorldPath(LevelResource.ROOT);
            economy = new Economy();
            ah = new AuctionHouse();
            economy.load(root.resolve("donutah_balances.json"));
            ah.load(server, root.resolve("donutah_listings.json"));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> { ah.save(); economy.save(); });
        ServerTickEvents.END_SERVER_TICK.register(server -> ah.tick(server));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("ah")
                    .executes(ctx -> { open(ctx.getSource().getPlayerOrException()); return 1; })
                    .then(Commands.literal("sell")
                            .then(Commands.argument("price", LongArgumentType.longArg(1))
                                    .executes(ctx -> sell(ctx.getSource().getPlayerOrException(),
                                            LongArgumentType.getLong(ctx, "price"))))));

            dispatcher.register(Commands.literal("bal").executes(ctx -> {
                ServerPlayer p = ctx.getSource().getPlayerOrException();
                tell(p, "Balans: " + Economy.fmt(economy.get(p.getUUID())), ChatFormatting.GOLD);
                return 1;
            }));
        });
    }

    private static void tell(ServerPlayer p, String t, ChatFormatting c) {
        p.sendSystemMessage(Component.literal("[AH] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(t).withStyle(c)));
    }

    private static void open(ServerPlayer p) {
        p.openMenu(new SimpleMenuProvider(
                (id, inv, pl) -> new AhMenu(id, inv, new SimpleContainer(54), p),
                Component.literal("Auction House")));
    }

    private static int sell(ServerPlayer p, long price) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) { tell(p, "Qo'lingizda narsa yo'q!", ChatFormatting.RED); return 0; }
        if (ah.countOf(p.getUUID()) >= ah.maxPlayerListings()) {
            tell(p, "Maksimum " + ah.maxPlayerListings() + " ta e'lon.", ChatFormatting.RED);
            return 0;
        }
        ItemStack copy = held.copy();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ah.addPlayerListing(p, copy, price);
        tell(p, "E'lon qo'yildi: " + Economy.fmt(price) + " (taxminiy adolatli narx: "
                + Economy.fmt(AuctionHouse.fair(copy)) + ")", ChatFormatting.GREEN);
        return 1;
    }
}
