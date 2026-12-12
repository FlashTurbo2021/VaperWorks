package com.createfly.vaporworks.client;

import com.createfly.vaporworks.clientonly.ClientMod;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;

/** Hardware appearance of a handset. Independent of its launcher theme and inventory slots. */
public record PhoneHandset(String model, Integer color, Integer caseColor) {
    public static final String MI_9T = "handset_014";
    public static final PhoneHandset DEFAULT = new PhoneHandset("handset_002", null, null);

    public static PhoneHandset local() {
        return from(PhoneHandMode.findPhone(Minecraft.getInstance()), true);
    }

    static PhoneHandset from(ItemStack stack, boolean local) {
        var device = ClientMod.device(stack);
        if (device == null || !supported(device.model().id())) return DEFAULT;
        String id = device.model().id();
        var data = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
        Integer paint = local ? PhoneClient.modelColor(id) : null;
        if (paint == null) paint = data.getColor(0);
        Integer casePaint = Boolean.TRUE.equals(data.getBoolean(0)) ? data.getColor(1) : null;
        if (Boolean.TRUE.equals(data.getBoolean(0)) && casePaint == null) casePaint = 0xffffff;
        return new PhoneHandset(id, paint, casePaint);
    }

    public ItemStack stack(String modelId) {
        var stack = new ItemStack(Items.IRON_INGOT);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("vaporworks", modelId));
        List<Integer> colors = caseColor != null ? List.of(color != null ? color : 0xffffff, caseColor)
                : color != null ? List.of(color) : List.of();
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(caseColor != null), List.of(), colors));
        return stack;
    }

    public JsonObject encode() {
        var appearance = new JsonObject();
        appearance.addProperty("model", model);
        if (color != null) appearance.addProperty("color", color & 0xffffff);
        if (caseColor != null) appearance.addProperty("case", caseColor & 0xffffff);
        return appearance;
    }

    public static PhoneHandset decode(JsonObject signal) {
        if (!(signal.get("handset") instanceof JsonObject appearance)
                || !(appearance.get("model") instanceof com.google.gson.JsonPrimitive id) || !id.isString()
                || !supported(id.getAsString())) return null;
        return new PhoneHandset(id.getAsString(), rgb(appearance, "color"), rgb(appearance, "case"));
    }

    private static Integer rgb(JsonObject appearance, String key) {
        if (!(appearance.get(key) instanceof com.google.gson.JsonPrimitive value) || !value.isNumber()) return null;
        try {
            int color = value.getAsBigDecimal().intValueExact();
            return color >= 0 && color <= 0xffffff ? color : null;
        } catch (ArithmeticException | NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean supported(String model) {
        return model.matches("handset_0(?:0[1-9]|1[0-4])");
    }
}
