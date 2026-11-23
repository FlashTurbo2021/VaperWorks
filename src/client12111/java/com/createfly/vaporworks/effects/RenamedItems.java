package com.createfly.vaporworks.effects;

import com.google.gson.Gson;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Name matching never changes the real inventory stack or its server components. */
public final class RenamedItems {
    public record Entry(String id, String base, List<String> names) {}
    private static final Map<String, Entry> NAMES = new HashMap<>();
    public static List<Entry> entries() { return NAMES.values().stream().distinct().sorted(Comparator.comparing(Entry::id)).toList(); }
    public static void load() {
        try (var stream = RenamedItems.class.getResourceAsStream("/assets/vaporfx/renames.json")) {
            if (stream == null) throw new IllegalStateException("Missing rename table");
            load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    public static void load(java.io.Reader reader) {
        Entry[] entries = new Gson().fromJson(reader, Entry[].class);
        Map<String,Entry> next=new HashMap<>();
        for(Entry entry:entries)for(String name:entry.names()) {
            Entry previous=next.put(normalize(name),entry);
            if(previous!=null&&!previous.id().equals(entry.id()))throw new IllegalArgumentException("Duplicate alias: "+name);
        }
        NAMES.clear();NAMES.putAll(next);
    }
    private static String normalize(String name) { return name.strip().toLowerCase(Locale.ROOT); }
    public static String id(ItemStack stack) {
        if (RecoveryRules.accepts(stack)) return "recovery_kit";
        var name = stack.get(DataComponents.CUSTOM_NAME);
        if (name == null || stack.isEmpty()) return null;
        Entry entry = NAMES.get(normalize(name.getString()));
        if (entry == null || !stack.is(entry.base().equals("glass_bottle") ? Items.GLASS_BOTTLE : entry.base().equals("potion") ? Items.POTION : Items.PAPER)) return null;
        return entry.id();
    }
    public static ItemStack forRender(ItemStack stack) {
        String id = id(stack);
        if (id == null) return stack;
        id = ClientUse.visualId(stack, id);
        if (ClientUse.isDrawing(stack) && id.startsWith("charged_vessel")) id += "_bubbling";
        id = VisualSync.visualId(stack, id);
        ItemStack copy = stack.copy();
        copy.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("vaporfx", id));
        return copy;
    }
}
