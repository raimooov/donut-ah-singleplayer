package uz.donutah;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.*;
import java.util.*;

public class AuctionHouse {
    public static class Listing {
        public long id;
        public String seller;
        public UUID sellerUuid; // null = bot
        public long price, created, expires;
        public ItemStack stack;
        public boolean isBot() { return sellerUuid == null; }
    }

    // ---- sozlamalar ----
    private static final int MAX_BOTS = 35;
    private static final int MAX_PLAYER_LISTINGS = 10;
    private static final long BOT_SPAWN_MIN_MS = 10_000, BOT_SPAWN_MAX_MS = 60_000;
    private static final long BOT_LIFE_MIN_MS = 5 * 60_000, BOT_LIFE_MAX_MS = 25 * 60_000;

    private static final String[] NAMES = {"Steve_77", "xXMinerXx", "DonutKing", "Alex_Pro", "CreeperSlayer",
            "NetherBoss", "EmeraldFan", "Farmer_Joe", "Shadow_X", "BlazeRunner", "IronGolem99", "SkyBuilder",
            "Lumberjack", "DeepDiver", "PixelWolf", "TradeBot_01"};

    static final Map<Item, Integer> VALUE = new LinkedHashMap<>();
    private static void v(Item i, int p) { VALUE.put(i, p); }
    static {
        v(Items.COBBLESTONE, 1); v(Items.DIRT, 1); v(Items.OAK_LOG, 4); v(Items.SAND, 2); v(Items.COAL, 8);
        v(Items.IRON_INGOT, 40); v(Items.GOLD_INGOT, 60); v(Items.COPPER_INGOT, 10); v(Items.REDSTONE, 6);
        v(Items.LAPIS_LAZULI, 8); v(Items.QUARTZ, 12); v(Items.DIAMOND, 400); v(Items.EMERALD, 150);
        v(Items.NETHERITE_INGOT, 3500); v(Items.NETHERITE_SCRAP, 800); v(Items.ANCIENT_DEBRIS, 900);
        v(Items.BREAD, 10); v(Items.COOKED_BEEF, 14); v(Items.GOLDEN_APPLE, 250); v(Items.ENDER_PEARL, 60);
        v(Items.BLAZE_ROD, 40); v(Items.GHAST_TEAR, 200); v(Items.SLIME_BALL, 15); v(Items.GUNPOWDER, 15);
        v(Items.BONE, 5); v(Items.STRING, 4); v(Items.OBSIDIAN, 25); v(Items.TNT, 50); v(Items.ELYTRA, 5000);
        v(Items.TOTEM_OF_UNDYING, 1500); v(Items.DIAMOND_SWORD, 800); v(Items.DIAMOND_PICKAXE, 1200);
        v(Items.DIAMOND_CHESTPLATE, 3200); v(Items.NETHERITE_SWORD, 4500); v(Items.SHULKER_SHELL, 600);
        v(Items.EXPERIENCE_BOTTLE, 30); v(Items.ARROW, 2); v(Items.IRON_BLOCK, 360); v(Items.DIAMOND_BLOCK, 3600);
    }
    private static final List<Item> POOL = new ArrayList<>(VALUE.keySet());

    private final List<Listing> listings = new ArrayList<>();
    private final Random rnd = new Random();
    private long nextId = 1, nextBot = 0, nextCheck = 0, nextSave = 0;
    private Path file;
    private MinecraftServer server;

    public static long fair(ItemStack s) { return (long) VALUE.getOrDefault(s.getItem(), 10) * s.getCount(); }

    public synchronized List<Listing> all() { return new ArrayList<>(listings); }
    public synchronized int countOf(UUID u) {
        return (int) listings.stream().filter(l -> u.equals(l.sellerUuid)).count();
    }
    public int maxPlayerListings() { return MAX_PLAYER_LISTINGS; }

    public synchronized boolean remove(Listing l) { return listings.remove(l); }

    public synchronized void addPlayerListing(ServerPlayer p, ItemStack s, long price) {
        Listing l = new Listing();
        l.id = nextId++; l.seller = p.getGameProfile().name(); l.sellerUuid = p.getUUID();
        l.price = price; l.created = System.currentTimeMillis(); l.expires = Long.MAX_VALUE; l.stack = s;
        listings.add(l);
    }

    private void spawnBot() {
        long bots = listings.stream().filter(Listing::isBot).count();
        if (bots >= MAX_BOTS) return;
        Item it = POOL.get(rnd.nextInt(POOL.size()));
        int value = VALUE.get(it);
        int max = it.getDefaultMaxStackSize();
        int count;
        if (value <= 5) count = 16 + rnd.nextInt(49);
        else if (value <= 100) count = 1 + rnd.nextInt(16);
        else count = 1 + rnd.nextInt(3);
        count = Math.max(1, Math.min(count, max));
        ItemStack s = new ItemStack(it, count);
        Listing l = new Listing();
        l.id = nextId++; l.seller = NAMES[rnd.nextInt(NAMES.length)]; l.sellerUuid = null;
        l.price = Math.max(1, Math.round(fair(s) * (0.8 + rnd.nextDouble() * 0.9)));
        l.created = System.currentTimeMillis();
        l.expires = l.created + BOT_LIFE_MIN_MS + (long) (rnd.nextDouble() * (BOT_LIFE_MAX_MS - BOT_LIFE_MIN_MS));
        l.stack = s;
        listings.add(l);
    }

    private double saleChance(Listing l) {
        double r = (double) l.price / Math.max(1, fair(l.stack));
        if (r <= 0.8) return 0.15;
        if (r <= 1.1) return 0.07;
        if (r <= 1.6) return 0.025;
        if (r <= 3.0) return 0.004;
        return 0;
    }

    public synchronized void tick(MinecraftServer srv) {
        long now = System.currentTimeMillis();
        if (now >= nextBot) {
            spawnBot();
            nextBot = now + BOT_SPAWN_MIN_MS + (long) (rnd.nextDouble() * (BOT_SPAWN_MAX_MS - BOT_SPAWN_MIN_MS));
        }
        if (now >= nextCheck) {
            nextCheck = now + 5000;
            Iterator<Listing> it = listings.iterator();
            while (it.hasNext()) {
                Listing l = it.next();
                if (l.isBot()) {
                    if (now >= l.expires) it.remove();
                } else if (rnd.nextDouble() < saleChance(l)) {
                    it.remove();
                    DonutAh.economy.add(l.sellerUuid, l.price);
                    ServerPlayer p = srv.getPlayerList().getPlayer(l.sellerUuid);
                    if (p != null) {
                        p.sendSystemMessage(Component.literal("[AH] ").withStyle(ChatFormatting.GOLD)
                                .append(Component.literal("Sotildi: ").withStyle(ChatFormatting.GRAY))
                                .append(l.stack.getHoverName())
                                .append(Component.literal(" +" + Economy.fmt(l.price)).withStyle(ChatFormatting.GREEN)));
                    }
                }
            }
        }
        if (now >= nextSave) {
            nextSave = now + 60_000;
            save();
            DonutAh.economy.save();
        }
    }

    // ---- saqlash / yuklash ----
    public synchronized void load(MinecraftServer srv, Path p) {
        this.server = srv; this.file = p;
        var ops = srv.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        try {
            if (Files.exists(p)) {
                JsonObject root = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                nextId = root.get("nextId").getAsLong();
                for (JsonElement e : root.getAsJsonArray("listings")) {
                    JsonObject o = e.getAsJsonObject();
                    Listing l = new Listing();
                    l.id = o.get("id").getAsLong();
                    l.seller = o.get("seller").getAsString();
                    l.sellerUuid = o.has("uuid") ? UUID.fromString(o.get("uuid").getAsString()) : null;
                    l.price = o.get("price").getAsLong();
                    l.created = o.get("created").getAsLong();
                    l.expires = o.get("expires").getAsLong();
                    ItemStack.CODEC.parse(ops, o.get("item")).result().ifPresent(s -> l.stack = s);
                    if (l.stack != null) listings.add(l);
                }
            }
        } catch (Exception ex) { ex.printStackTrace(); }
        // boshida bir nechta bot e'loni
        for (int i = 0; i < 12; i++) spawnBot();
    }

    public synchronized void save() {
        if (file == null || server == null) return;
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        try {
            JsonObject root = new JsonObject();
            root.addProperty("nextId", nextId);
            JsonArray arr = new JsonArray();
            for (Listing l : listings) {
                if (l.isBot()) continue; // botlarni saqlash shart emas
                JsonObject o = new JsonObject();
                o.addProperty("id", l.id);
                o.addProperty("seller", l.seller);
                o.addProperty("uuid", l.sellerUuid.toString());
                o.addProperty("price", l.price);
                o.addProperty("created", l.created);
                o.addProperty("expires", l.expires);
                o.add("item", ItemStack.CODEC.encodeStart(ops, l.stack).getOrThrow());
                arr.add(o);
            }
            root.add("listings", arr);
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (Exception ex) { ex.printStackTrace(); }
    }
}
