package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.item.Item;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 同次机器发布共享的不可变物品身份；用途重组复用，执行仍核原生注册漂移。 */
final class GregTechItemNames {
    private final Map<String, Entry> names;
    private GregTechItemNames(Map<String, Entry> names) { this.names = Collections.unmodifiableMap(names); }

    static GregTechItemNames capture() throws IOException {
        Map<String, Entry> names = new HashMap<>();
        for (Object value : Item.itemRegistry) {
            if (!(value instanceof Item)) continue;
            Item item = (Item) value;
            String name = (String) Item.itemRegistry.getNameForObject(item);
            int id = Item.getIdFromItem(item);
            if (name == null || id < 0 || Item.itemRegistry.getObject(name) != item || Item.getItemById(id) != item
                || names.put(name, new Entry(item, id)) != null) throw gap("GT物品命名发布身份不唯一或不可往返");
        }
        return new GregTechItemNames(names);
    }

    /** 仅注册发布边界比较事实；普通用途重组复用已发布实例。 */
    boolean sameFacts(GregTechItemNames other) {
        if (this == other) return true;
        if (other == null || names.size() != other.names.size()) return false;
        for (Map.Entry<String, Entry> entry : names.entrySet()) {
            Entry next = other.names.get(entry.getKey()), previous = entry.getValue();
            if (next == null || next.item != previous.item || next.id != previous.id) return false;
        }
        return true;
    }

    /** 命名模板只依固定名称与原生引用；数字化库存的ID往返由require/id另行核对。 */
    Item requireReference(String name) throws IOException {
        Entry entry = names.get(name);
        if (entry == null) throw gap("GT物品不在本次固定命名发布内：" + name);
        if (Item.itemRegistry.getObject(name) != entry.item || !name.equals(Item.itemRegistry.getNameForObject(entry.item)))
            throw gap("GT物品原生名称或引用已变化：" + name);
        return entry.item;
    }
    Item require(String name) throws IOException { return entry(name).item; }
    int id(String name) throws IOException { return entry(name).id; }
    private Entry entry(String name) throws IOException {
        Entry entry = names.get(name);
        if (entry == null) throw gap("GT物品不在本次固定命名发布内：" + name);
        if (Item.itemRegistry.getObject(name) != entry.item || !name.equals(Item.itemRegistry.getNameForObject(entry.item))
            || Item.getIdFromItem(entry.item) != entry.id || Item.getItemById(entry.id) != entry.item)
            throw gap("GT物品原生名称、引用或ID已变化：" + name);
        return entry;
    }
    private static final class Entry {
        final Item item;
        final int id;
        Entry(Item item, int id) { this.item = item; this.id = id; }
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
