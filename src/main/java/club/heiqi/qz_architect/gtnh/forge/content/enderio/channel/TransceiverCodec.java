package club.heiqi.qz_architect.gtnh.forge.content.enderio.channel;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.ChannelLinks;
import club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverFilter;
import club.heiqi.qz_architect.gtnh.forge.content.enderio.machine.MachineControlCodec;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;
import crazypants.enderio.conduit.item.filter.FuzzyMode;
import crazypants.enderio.conduit.item.filter.ItemFilter;
import crazypants.enderio.machine.transceiver.TileTransceiver;

/** 只读公开配置，不调用会清除同步标志的整机序列化。过滤器直接构造，绝不按外部类名加载。 */
final class TransceiverCodec {
    private TransceiverCodec() {}

    static SemanticValue configuration(TileTransceiver tile) throws IOException {
        Map<String, SemanticValue> fields = new TreeMap<>(MachineControlCodec.read(tile).propertyValues());
        fields.put("block_entity", SemanticValue.bool(true));
        fields.put("semantic_complete", SemanticValue.bool(true));
        fields.put("buffer_stacks", SemanticValue.bool(tile.isBufferStacks()));
        fields.put(TransceiverFilter.SEND, read(tile.getSendItemFilter()));
        fields.put(TransceiverFilter.RECEIVE, read(tile.getReceiveItemFilter()));
        fields.put(ChannelLinks.LINKS, SemanticValue.properties());
        return SemanticFields.value(fields);
    }

    static SemanticValue gap(String reason) {
        return SemanticValue.properties(
            SemanticValue.property("block_entity", SemanticValue.bool(true)),
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)));
    }

    private static SemanticValue read(ItemFilter filter) throws HostEncodingGap {
        if (filter == null || filter.getClass() != ItemFilter.class || !filter.isAdvanced()
            || filter.getSizeInventory() != TransceiverFilter.SLOTS || filter.getFuzzyMode() == null) {
            throw new HostEncodingGap("收发器内置高级过滤器类型或槽数不符");
        }
        Map<String, SemanticValue> templates = new TreeMap<>();
        for (int slot = 0; slot < TransceiverFilter.SLOTS; slot++) {
            ItemStack stack = filter.getStackInSlot(slot);
            if (stack == null) continue;
            if (stack.hasTagCompound()) throw new HostEncodingGap("收发器过滤模板带有未声明的物品标签");
            Item item = stack.getItem();
            String name = item == null ? null : (String) Item.itemRegistry.getNameForObject(item);
            if (name == null || Item.itemRegistry.getObject(name) != item) {
                throw new HostEncodingGap("收发器过滤模板没有可核对的注册名");
            }
            templates.put(Integer.toString(slot), SemanticValue.properties(
                SemanticValue.property("identity", SemanticValue.text(name)),
                SemanticValue.property("damage", SemanticValue.intValue(stack.getItemDamage()))));
        }
        return SemanticValue.properties(
            SemanticValue.property("blacklist", SemanticValue.bool(filter.isBlacklist())),
            SemanticValue.property("match_meta", SemanticValue.bool(filter.isMatchMeta())),
            SemanticValue.property("match_nbt", SemanticValue.bool(filter.isMatchNBT())),
            SemanticValue.property("ore_dictionary", SemanticValue.bool(filter.isUseOreDict())),
            SemanticValue.property("sticky", SemanticValue.bool(filter.isSticky())),
            SemanticValue.property("fuzzy_mode", SemanticValue.text(filter.getFuzzyMode().name())),
            SemanticValue.property("templates", SemanticFields.value(templates)));
    }

    static ItemFilter prepare(SemanticValue filter) throws HostEncodingGap {
        ItemFilter result = new ItemFilter(true);
        result.setBlacklist(SemanticFields.flag(filter, "blacklist"));
        result.setMatchMeta(SemanticFields.flag(filter, "match_meta"));
        result.setMatchNBT(SemanticFields.flag(filter, "match_nbt"));
        result.setUseOreDict(SemanticFields.flag(filter, "ore_dictionary"));
        result.setSticky(SemanticFields.flag(filter, "sticky"));
        result.setFuzzyMode(FuzzyMode.valueOf(SemanticFields.text(filter, "fuzzy_mode")));
        SemanticValue slots = SemanticFields.get(filter, "templates");
        for (Map.Entry<String, SemanticValue> entry : slots.propertyValues().entrySet()) {
            SemanticValue template = entry.getValue();
            String name = SemanticFields.text(template, "identity");
            Object item = Item.itemRegistry.getObject(name);
            if (!(item instanceof Item) || !name.equals(Item.itemRegistry.getNameForObject(item))) {
                throw new HostEncodingGap("宿主缺少收发器过滤模板物品：" + name);
            }
            // 原生幽灵槽以零堆叠数表示匹配模板，不能送入机器的输入输出库存。
            int damage = SemanticFields.integer(template, "damage", -1);
            result.setInventorySlotContents(Integer.parseInt(entry.getKey()), new ItemStack((Item) item, 0, damage));
        }
        if (!read(result).equals(filter)) throw new HostEncodingGap("宿主不能精确表达收发器过滤模板");
        return result;
    }
}
