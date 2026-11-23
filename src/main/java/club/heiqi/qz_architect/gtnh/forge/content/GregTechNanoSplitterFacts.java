package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechNanoSplitterProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.platform.forge.content.InventoryCapture;

/** 9510 的来源和正常粘贴分别冻结；原生 loader 只接收本次新建的深副本。 */
final class GregTechNanoSplitterFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.nanochip.modules.MTESplitterModule",
        NAME = "multimachine.nanochipmodule.splitter", COPY = "nacSplitter";
    static final int NATIVE_ID = 9510;
    private static final String BASE = "gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyModuleBase",
        RULE = "gregtech.common.tileentities.machines.multi.nanochip.util.SplitterRule";
    private GregTechNanoSplitterFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("Nano 分流规则：" + message); }

    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method create, save;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!BASE.equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, NATIVE_ID, NAME, "Nano 分流规则");
            carrier = GregTechMetaFacts.carrier(type);
            create = method(type, "createRulesTagList", TYPE, NBTTagList.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            Class<?> enumType = nativeClass(RULE + "$FilterType", type.getClassLoader());
            Object[] modes = enumType.getEnumConstants();
            String[] names = {"COLOR", "REDSTONE", "ITEM"};
            if (modes == null || modes.length != names.length) throw gap("FilterType 枚举域变化");
            for (int index = 0; index < names.length; index++)
                if (!(modes[index] instanceof Enum) || !names[index].equals(((Enum<?>) modes[index]).name())
                    || ((Enum<?>) modes[index]).ordinal() != index) throw gap("FilterType 原生序号变化");
            Field values = staticField(enumType, "VALUES", RULE + "$FilterType", java.lang.reflect.Array.newInstance(enumType, 0).getClass());
            Object[] exposed = (Object[]) read(values, null);
            if (!Arrays.equals(modes, exposed)) throw gap("FilterType VALUES 与原生枚举不一致");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("Nano 分流规则");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != NATIVE_ID)
                throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !NAME.equals(call(registry.name, actual))) throw gap("精确运行类型或命名变化");
            carrier.present(actual, NATIVE_ID, definition.baseType, true, "Nano 分流规则");
        }
        SemanticValue configuration(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("读取配置需要精确运行叶");
            Object result = call(create, meta);
            if (!(result instanceof NBTTagList)) throw gap("正常规则保存返回形状变化");
            SemanticValue value = decode((NBTTagList) ((NBTTagList) result).copy());
            NBTTagCompound persisted = new NBTTagCompound(); call(save, meta, persisted);
            if (!value.equals(capture(persisted))) throw gap("public 规则保存与持久 rules 根不一致");
            return value;
        }
        SemanticValue capture(NBTTagCompound source) throws IOException {
            // saveNBTData 必写 rules；来源缺根不是新机默认，保留原根并报告缺口。
            if (!source.hasKey("rules", 9)) throw gap("来源缺少完整 rules LIST");
            return decode((NBTTagList) source.getTag("rules").copy());
        }
    }

    static final class OperationFacts {
        final SourceFacts source;
        final Method load, paste, copiedIdentifier, saveRule;
        final Class<?> ruleType;
        final Field[] retained;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            load = method(source.type, "loadRulesTagList", TYPE, List.class, NBTTagList.class);
            paste = method(source.type, "pasteCopiedData", TYPE, boolean.class, EntityPlayer.class, NBTTagCompound.class);
            copiedIdentifier = method(source.type, "getCopiedDataIdentifier", TYPE, String.class, EntityPlayer.class);
            ruleType = nativeClass(RULE, source.type.getClassLoader());
            saveRule = method(ruleType, "saveToNBT", RULE, NBTTagCompound.class);
            List<Field> fields = new ArrayList<>();
            for (String name : Arrays.asList("currentEU", "euBufferSize", "baseMulti", "vacuumConveyorInputs", "vacuumConveyorOutputs",
                "redstoneHatches", "isConnected", "availableEUt", "outputColor", "fluidInputs")) fields.add(readable(source.type, BASE, name));
            fields.add(readable(source.type, TYPE, "redstoneChannelInfo"));
            retained = fields.toArray(new Field[0]);
        }
        void preflight(SemanticValue wanted) throws IOException {
            NBTTagList encoded = encode(wanted);
            // 原生 load 会强制修改 filterStacks.Size；绝不把来源树或共享目标交给它。
            Object loaded = call(load, source.registry.prototype, encoded.copy());
            if (!(loaded instanceof List)) throw gap("正常规则加载返回形状变化");
            NBTTagList saved = new NBTTagList();
            for (Object rule : (List<?>) loaded) {
                if (rule == null || rule.getClass() != ruleType) throw gap("正常加载生成的规则类型变化");
                Object raw = call(saveRule, rule);
                if (!(raw instanceof NBTTagCompound)) throw gap("正常规则保存结果变化");
                saved.appendTag(((NBTTagCompound) raw).copy());
            }
            if (!wanted.equals(decode(saved))) throw gap("完整规则经原生 loader/save 往返后发生损失");
        }
        void requireActor(Object meta, EntityPlayer actor, int metadata) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else {
                TileEntity tile = source.carrier.live(meta, NATIVE_ID, metadata, false, "Nano 分流规则");
                GregTechActors.require(tile.getWorldObj(), actor);
            }
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor, int metadata) throws IOException {
            preflight(wanted);
            if (wanted.equals(source.configuration(meta))) return;
            requireActor(meta, actor, metadata);
            if (!COPY.equals(call(copiedIdentifier, meta, actor))) throw gap("正常粘贴类型标识变化");
            Object[] before = new Object[retained.length];
            for (int index = 0; index < retained.length; index++) before[index] = read(retained[index], meta);
            NBTTagCompound data = new NBTTagCompound();
            data.setString("type", COPY); data.setTag("rules", encode(wanted));
            if (!Boolean.TRUE.equals(call(paste, meta, actor, data.copy()))) throw gap("正常规则粘贴未接受目标");
            for (int index = 0; index < retained.length; index++) {
                Object after = read(retained[index], meta);
                if (retained[index].getType().isPrimitive() ? !java.util.Objects.equals(before[index], after) : before[index] != after)
                    throw new IOException("Nano 正常规则粘贴改变了非配置现场：" + retained[index].getName());
            }
            if (!wanted.equals(source.configuration(meta))) throw new IOException("Nano 正常规则粘贴完整读回不符");
            // 原生 paste 只替换 rules/filter 对象，不发布 GUI notify；共同配置入口负责 markDirty 与方块更新。
        }
    }

    static SemanticValue decode(NBTTagList rules) throws IOException {
        requireCompoundList(rules, "rules");
        List<SemanticValue> values = new ArrayList<>();
        for (int index = 0; index < rules.tagCount(); index++) values.add(decodeRule((NBTTagCompound) rules.getCompoundTagAt(index).copy()));
        SemanticValue result = GregTechNanoSplitterProfile.values(SemanticValue.list(values));
        requireValues(result); return result;
    }
    private static SemanticValue decodeRule(NBTTagCompound raw) throws IOException {
        requireKeys(raw, "inputs", "outputs", "enabled", "filterStacks", "channel", "level");
        if (!raw.hasKey("inputs", 7) || !raw.hasKey("outputs", 7) || !raw.hasKey("enabled", 3) || !raw.hasKey("filterStacks", 10))
            throw gap("规则缺少原生保存必写的颜色、模式或过滤器字段");
        requireOptional(raw, "channel", 3); requireOptional(raw, "level", 3);
        if (raw.hasKey("level") != raw.hasKey("channel")) throw gap("来源 channel/level 不是完整保存的配对字段");
        List<SemanticValue.Property> fields = new ArrayList<>();
        fields.add(SemanticValue.property("inputs", SemanticValue.bytes(raw.getByteArray("inputs"))));
        fields.add(SemanticValue.property("outputs", SemanticValue.bytes(raw.getByteArray("outputs"))));
        fields.add(SemanticValue.property("enabled", SemanticValue.intValue(raw.getInteger("enabled"))));
        fields.add(SemanticValue.property("filters", decodeFilters(raw.getCompoundTag("filterStacks"))));
        if (raw.hasKey("channel")) {
            fields.add(SemanticValue.property("channel", SemanticValue.intValue(raw.getInteger("channel"))));
            fields.add(SemanticValue.property("level", SemanticValue.intValue(raw.getInteger("level"))));
        }
        return SemanticValue.properties(fields.toArray(new SemanticValue.Property[0]));
    }
    private static SemanticValue decodeFilters(NBTTagCompound raw) throws IOException {
        requireKeys(raw, "Size", "Items");
        if (!raw.hasKey("Size", 3) || !raw.hasKey("Items", 9)) throw gap("过滤器缺少完整 Size/Items");
        NBTTagList items = (NBTTagList) raw.getTag("Items"); requireCompoundList(items, "filterStacks.Items");
        List<SemanticValue> filters = new ArrayList<>();
        for (int slot = 0; slot < GregTechNanoSplitterProfile.FILTER_SLOTS; slot++) filters.add(SemanticValue.properties());
        Set<Integer> seen = new HashSet<>();
        for (int index = 0; index < items.tagCount(); index++) {
            NBTTagCompound stack = (NBTTagCompound) items.getCompoundTagAt(index).copy();
            if (!stack.hasKey("Slot", 3)) throw gap("幽灵过滤槽缺少 INT Slot");
            int slot = stack.getInteger("Slot");
            if (slot < 0 || slot >= filters.size() || !seen.add(slot)) throw gap("幽灵过滤槽越界或重复，不能静默覆盖");
            stack.removeTag("Slot");
            SemanticValue item = InventoryCapture.item(stack, true);
            if (item == null) throw gap("幽灵过滤物品身份、数量或 typed 标签不可完整解释");
            item = SemanticFields.without(item, "source");
            String problem = GregTechNanoSplitterProfile.itemProblem(item); if (!problem.isEmpty()) throw gap(problem);
            filters.set(slot, item);
        }
        return SemanticValue.list(filters);
    }
    static NBTTagList encode(SemanticValue value) throws IOException {
        requireValues(value);
        NBTTagList rules = new NBTTagList();
        for (SemanticValue rule : SemanticFields.get(value, "rules").list()) {
            NBTTagCompound raw = new NBTTagCompound();
            raw.setByteArray("inputs", SemanticFields.get(rule, "inputs").bytes());
            raw.setByteArray("outputs", SemanticFields.get(rule, "outputs").bytes());
            raw.setInteger("enabled", SemanticFields.integer(rule, "enabled", -1));
            if (SemanticFields.get(rule, "channel") != null) {
                raw.setInteger("channel", SemanticFields.integer(rule, "channel", 0));
                raw.setInteger("level", SemanticFields.integer(rule, "level", 0));
            }
            NBTTagCompound filters = new NBTTagCompound(); NBTTagList items = new NBTTagList();
            List<SemanticValue> values = SemanticFields.get(rule, "filters").list();
            for (int slot = 0; slot < values.size(); slot++) if (!values.get(slot).propertyValues().isEmpty()) {
                SemanticValue item = values.get(slot);
                NBTTagCompound stack = ForgeInventoryCodec.itemTag(item, true);
                // handler 自身保存 INT Count；数量不受 phantom GUI 槽限 1 的截断。
                stack.setInteger("Count", SemanticFields.integer(item, "count", 0)); stack.setInteger("Slot", slot);
                SemanticValue roundtrip = InventoryCapture.item(withoutSlot(stack), true);
                if (roundtrip == null || !item.equals(SemanticFields.without(roundtrip, "source"))) throw gap("完整 typed 幽灵物品编码不符");
                items.appendTag(stack);
            }
            filters.setInteger("Size", GregTechNanoSplitterProfile.FILTER_SLOTS); filters.setTag("Items", items);
            raw.setTag("filterStacks", filters); rules.appendTag(raw);
        }
        return rules;
    }
    static void requireValues(SemanticValue value) throws IOException {
        String problem = GregTechNanoSplitterProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
    }
    private static NBTTagCompound withoutSlot(NBTTagCompound stack) {
        NBTTagCompound copy = (NBTTagCompound) stack.copy(); copy.removeTag("Slot"); return copy;
    }
    private static void requireCompoundList(NBTTagList list, String key) throws IOException {
        if (list.tagCount() != 0 && list.func_150303_d() != 10) throw gap(key + " 需要 COMPOUND 列表");
    }
    private static void requireOptional(NBTTagCompound raw, String key, int type) throws IOException {
        if (raw.hasKey(key) && !raw.hasKey(key, type)) throw gap(key + " 的原生类型不符");
    }
    private static void requireKeys(NBTTagCompound raw, String... allowed) throws IOException {
        Set<String> names = new HashSet<>(Arrays.asList(allowed));
        for (Object key : raw.func_150296_c()) if (!names.contains(key)) throw gap("未解释的规则字段：" + key);
    }
    private static Field readable(Class<?> type, String owner, String name) throws ReflectiveOperationException, IOException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) try {
            Field field = current.getDeclaredField(name);
            if (!owner.equals(current.getName()) || Modifier.isStatic(field.getModifiers())) throw gap("现场保留字段 owner 变化：" + name);
            field.setAccessible(true); return field;
        } catch (NoSuchFieldException absent) { /* 只查最近的真实声明。 */ }
        throw new NoSuchFieldException(name);
    }
}
