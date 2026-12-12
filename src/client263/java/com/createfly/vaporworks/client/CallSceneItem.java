package com.createfly.vaporworks.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Only components used to choose and tint the rendered model travel with a scene. */
record CallSceneItem(int id, String name, Identifier model, Integer dye, CustomModelData data) {
    private static final int MAX_VALUES = 8;
    private static final int MAX_TEXT = 128;

    static CallSceneItem capture(ItemStack stack) {
        var name = stack.get(DataComponents.CUSTOM_NAME);
        var model = stack.get(DataComponents.ITEM_MODEL);
        var dye = stack.get(DataComponents.DYED_COLOR);
        var data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        var defaults = stack.getItem().components();
        if (java.util.Objects.equals(model, defaults.get(DataComponents.ITEM_MODEL))) model = null;
        return new CallSceneItem(stack.isEmpty() ? -1 : BuiltInRegistries.ITEM.getId(stack.getItem()),
                name == null ? "" : shorten(name.getString()), model, dye == null ? null : dye.rgb(),
                data == null ? null : new CustomModelData(first(data.floats()), first(data.flags()),
                        first(data.strings()).stream().map(CallSceneItem::shorten).toList(), first(data.colors())));
    }

    boolean hasComponents() { return !name.isEmpty() || model != null || dye != null || data != null; }

    ItemStack stack() {
        var item = id < 0 ? null : BuiltInRegistries.ITEM.byId(id);
        if (item == null) return ItemStack.EMPTY;
        var stack = new ItemStack(item);
        if (!name.isEmpty()) stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        if (model != null) stack.set(DataComponents.ITEM_MODEL, model);
        if (dye != null) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(dye));
        if (data != null) stack.set(DataComponents.CUSTOM_MODEL_DATA, data);
        return stack;
    }

    void write(DataOutputStream out) throws IOException {
        out.writeInt(id);
        out.writeUTF(name);
        out.writeUTF(model == null ? "" : shorten(model.toString()));
        out.writeInt(dye == null ? -1 : dye & 0xffffff);
        out.writeBoolean(data != null);
        if (data == null) return;
        writeValues(out, data.floats(), out::writeFloat);
        writeValues(out, data.flags(), out::writeBoolean);
        writeValues(out, data.strings(), out::writeUTF);
        writeValues(out, data.colors(), out::writeInt);
    }

    static CallSceneItem read(DataInputStream in) throws IOException {
        int id = in.readInt();
        String name = readText(in);
        String model = readText(in);
        int dye = in.readInt();
        var data = in.readBoolean() ? new CustomModelData(readValues(in, in::readFloat),
                readValues(in, in::readBoolean), readValues(in, () -> readText(in)), readValues(in, in::readInt)) : null;
        return new CallSceneItem(id, name, model.isEmpty() ? null : Identifier.tryParse(model),
                dye < 0 ? null : dye & 0xffffff, data);
    }

    private static String shorten(String text) {
        return text.substring(0, Math.min(text.length(), MAX_TEXT));
    }

    private static String readText(DataInputStream in) throws IOException {
        String text = in.readUTF();
        if (text.length() > MAX_TEXT) throw new IOException("Phone scene item text");
        return text;
    }

    private static <T> List<T> first(List<T> values) {
        return List.copyOf(values.subList(0, Math.min(values.size(), MAX_VALUES)));
    }

    private static <T> void writeValues(DataOutputStream out, List<T> values, Writer<T> write) throws IOException {
        out.writeByte(values.size());
        for (var value : values) write.write(value);
    }

    private static <T> List<T> readValues(DataInputStream in, Reader<T> read) throws IOException {
        int count = in.readUnsignedByte();
        if (count > MAX_VALUES) throw new IOException("Phone scene item component count");
        var values = new ArrayList<T>(count);
        for (int i = 0; i < count; i++) values.add(read.read());
        return List.copyOf(values);
    }

    private interface Writer<T> { void write(T value) throws IOException; }
    private interface Reader<T> { T read() throws IOException; }
}
