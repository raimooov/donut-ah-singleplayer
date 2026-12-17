package uz.donutah;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;

public class Economy {
    public static final long START = 5000;
    private final Map<UUID, Long> bal = new HashMap<>();
    private Path file;

    public static String fmt(long n) { return String.format("$%,d", n); }

    public void load(Path p) {
        file = p;
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                for (var e : o.entrySet()) bal.put(UUID.fromString(e.getKey()), e.getValue().getAsLong());
            }
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    public long get(UUID u) { return bal.computeIfAbsent(u, k -> START); }
    public void add(UUID u, long a) { bal.put(u, get(u) + a); }
    public boolean take(UUID u, long a) {
        if (get(u) < a) return false;
        bal.put(u, get(u) - a);
        return true;
    }

    public void save() {
        if (file == null) return;
        try {
            JsonObject o = new JsonObject();
            bal.forEach((k, v) -> o.addProperty(k.toString(), v));
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ex) { ex.printStackTrace(); }
    }
}
