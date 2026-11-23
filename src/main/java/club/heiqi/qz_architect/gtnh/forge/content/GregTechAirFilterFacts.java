package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirFilterProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAirFilterResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 三叶固定来源、正常工具与独立滤芯保护；反射字段只有只读入口。 */
final class GregTechAirFilterFacts {
    static final String BASE = "gregtech.common.tileentities.machines.multi.MTEAirFilterBase";
    static final String LOADED = GregTechAirFilterResources.LOADED, REMAINING = GregTechAirFilterResources.REMAINING;
    private GregTechAirFilterFacts() {}
    static int tier(Object prototype) {
        if (prototype != null) for (int tier = 1; tier <= 3; tier++)
            if (("gregtech.common.tileentities.machines.multi.MTEAirFilter" + tier).equals(prototype.getClass().getName())) return tier;
        return 0;
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("空气过滤：" + message); }
    static int number(SemanticValue value, String key) { return (int) SemanticFields.get(value, key).bits(); }
    static final class SourceFacts {
        final Class<?> type; final int tier, maximum;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field nativeTier, mode, size, cursor, loaded, remaining;
        final Method save, slots;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            tier = tier(prototype); if (tier == 0) throw gap("未声明的精确叶");
            type = prototype.getClass(); maximum = 2 * tier + 1;
            if (!BASE.equals(type.getSuperclass().getName()) || !"gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase".equals(type.getSuperclass().getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, type.getName(), 12019 + tier, "multimachine.airfilter.0" + tier, "空气过滤");
            carrier = GregTechMetaFacts.carrier(type);
            nativeTier = field(type, "multiTier", int.class); mode = field(type, "mode", int.class); size = field(type, "size", int.class);
            cursor = field(type, "chunkIndex", int.class); loaded = field(type, LOADED, boolean.class); remaining = field(type, REMAINING, int.class);
            save = method(type, "saveNBTData", BASE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            shape(prototype);
            if (!Integer.valueOf(0).equals(read(mode, prototype)) || !Integer.valueOf(0).equals(read(size, prototype))) throw gap("原型配置缺省变化");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(tier).equals(read(nativeTier, meta)) || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确运行类型、等级或两槽布局变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("空气过滤");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定原型用途变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("canonical变化");
            carrier.present(actual, registry.id, definition.baseType, true, "空气过滤");
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechAirFilterProfile.INSTANCE.validate(value, maximum); if (!problem.isEmpty()) throw gap(problem); return value;
        }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            int mode = numeric(raw, "mode"), size = numeric(raw, "size");
            return checked(GregTechAirFilterProfile.values(mode, size == 0 ? maximum : size));
        }
        NBTTagCompound saved(Object meta) throws IOException { shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw); return raw; }
        SemanticValue configuration(Object meta) throws IOException {
            NBTTagCompound raw = saved(meta);
            if (raw.getInteger("mode") != (Integer) read(mode, meta) || raw.getInteger("size") != (Integer) read(size, meta) || raw.getInteger("chunkIndex") != (Integer) read(cursor, meta)) throw gap("配置保存与只读字段不符");
            return source(raw);
        }
        NBTTagCompound observeResources(Object meta) throws IOException {
            NBTTagCompound raw = saved(meta);
            if (raw.getBoolean(LOADED) != (Boolean) read(loaded, meta) || raw.getInteger(REMAINING) != (Integer) read(remaining, meta)) throw gap("滤芯保存与只读字段不符");
            return raw;
        }
        void emptyLive(Object meta) throws IOException { requireEmpty(observeResources(meta)); }
        void targetResources(SemanticValue state) throws IOException {
            SemanticValue filter = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechAirFilterResources.FILTER);
            if (filter == null) throw gap("目标缺少滤芯资源证据");
            NBTTagCompound raw = ForgeSemanticNbt.compound(filter);
            if (!filter.equals(ForgeSemanticNbt.project(raw)) || raw.func_150296_c().size() != 2 || !raw.hasKey(LOADED) || !raw.hasKey(REMAINING)) throw gap("目标滤芯typed资源无法完整往返");
            requireEmpty(raw);
            NBTTagCompound evidence = new NBTTagCompound();
            for (String root : new String[] {LOADED, REMAINING}) {
                SemanticValue value = SemanticFields.get(SemanticFields.get(state, "properties"), root);
                if (value != null) evidence.setTag(root, ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(root, value))).getTag(root));
            }
            requireEmpty(evidence);
        }
    }
    static final class ResourceOperations {
        final SourceFacts source;
        ResourceOperations(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; method(source.type, "loadNBTData", BASE, void.class, NBTTagCompound.class); source.emptyLive(source.registry.prototype);
        }
        void empty(Object meta) throws IOException { source.emptyLive(meta); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw, first, owner, privateAccess;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            screw = method(source.type, "onScrewdriverRightClick", BASE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            Class<?> carrierInterface = Class.forName("gregtech.api.interfaces.tileentity.IGregTechTileEntity", false, source.type.getClassLoader());
            first = method(source.type, "onPreTick", BASE, void.class, carrierInterface, long.class);
            // 精确生产父链该回调落到Common空实现；只用于新装size0默认初始化。
            Class<?> parent = source.type.getSuperclass().getSuperclass();
            method(parent, "onPreTick", GregTechMetaFacts.COMMON, void.class, carrierInterface, long.class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, java.util.UUID.class);
            privateAccess = method(source.carrier.carrierType, "privateAccess", GregTechMetaFacts.BASE, boolean.class);
            method(source.type, "loadNBTData", BASE, void.class, NBTTagCompound.class);
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            source.require(definition, meta); return source.carrier.live(meta, source.registry.id, definition.baseType, false, "空气过滤配置");
        }
        void actor(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            TileEntity tile = live(definition, meta); GregTechActors.require(tile.getWorldObj(), actor);
            if (Boolean.TRUE.equals(call(privateAccess, tile)) && !actor.getUniqueID().equals(call(owner, tile))) throw gap("正常工具操作者不是当前载体所有者");
        }
        void initialize(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            TileEntity tile = live(definition, meta);
            if ((Integer) read(source.size, meta) != 0) return;
            NBTTagCompound before = full(tile), expected = (NBTTagCompound) before.copy(); expected.setInteger("size", source.maximum);
            // 生产AirFilter.onPreTick仅补size最大值，父Common回调为空；不调用污染/处理/postTick。
            call(first, meta, tile, 0L);
            if ((Integer) read(source.size, meta) != source.maximum || !expected.equals(full(tile))) throw gap("新装正常默认初始化改变size以外的状态");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            source.checked(wanted); if (meta == null) { actor(definition, null, actor); return; }
            SemanticValue current = source.configuration(meta);
            if (!wanted.equals(current)) {
                actor(definition, meta, actor);
                if ((Integer) read(source.size, meta) == 0 && number(wanted, "size") != source.maximum) throw gap("原位范围尚待原生首次tick初始化后调整");
            }
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor); SemanticValue current = source.configuration(meta);
            if (wanted.equals(current)) return;
            actor(definition, meta, actor); boolean sneaking = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            try {
                for (int step = 0; number(current, "size") != number(wanted, "size") && step <= source.tier; step++) {
                    tool(definition, meta, actor, true); current = source.configuration(meta);
                }
                if (number(current, "mode") != number(wanted, "mode")) tool(definition, meta, actor, false);
                if (!wanted.equals(source.configuration(meta))) throw gap("正常工具配置回证不符");
                if (actor.rotationYaw != yaw || actor.rotationPitch != pitch) throw gap("正常工具改变玩家朝向");
            } finally { actor.setSneaking(sneaking); }
        }
        private void tool(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor, boolean sneaking) throws IOException {
            actor(definition, meta, actor); TileEntity tile = live(definition, meta);
            int oldMode = (Integer) read(source.mode, meta), oldSize = (Integer) read(source.size, meta), oldCursor = (Integer) read(source.cursor, meta);
            int mode = sneaking ? oldMode : oldMode == 1 ? 0 : 1;
            int size = sneaking ? oldSize == 1 ? source.maximum : oldSize - 2 : oldSize;
            int cursor = sneaking || mode == 0 ? 0 : oldCursor;
            NBTTagCompound expected = full(tile); expected.setInteger("mode", mode); expected.setInteger("size", size); expected.setInteger("chunkIndex", cursor);
            actor.setSneaking(sneaking); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
            if ((Integer) read(source.mode, meta) != mode || (Integer) read(source.size, meta) != size || (Integer) read(source.cursor, meta) != cursor || !expected.equals(full(tile))) throw gap("正常螺丝刀改变配置与规定游标以外的状态");
        }
    }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    static SemanticValue resources(NBTTagCompound raw) throws IOException {
        NBTTagCompound pair = new NBTTagCompound(); pair.setBoolean(LOADED, false); pair.setInteger(REMAINING, 0);
        for (String key : new String[] {LOADED, REMAINING}) if (raw.hasKey(key)) pair.setTag(key, raw.getTag(key).copy());
        return GregTechAirFilterResources.resources(ForgeSemanticNbt.project(pair));
    }
    static void requireEmpty(NBTTagCompound raw) throws IOException {
        if (raw.hasKey(LOADED) && !raw.hasKey(LOADED, 99)) throw gap("滤芯loaded非数值原根已保留");
        int remaining = numeric(raw, REMAINING);
        if (raw.getBoolean(LOADED) || remaining != 0) throw gap("当前仅支持未加载且余量为零；已付滤芯或残余历史完整保留");
    }
    private static int numeric(NBTTagCompound raw, String key) throws IOException {
        if (raw.hasKey(key) && !raw.hasKey(key, 99)) throw gap(key + "非原生数值来源，完整证据保留");
        return raw.getInteger(key);
    }
    private static Field field(Class<?> type, String name, Class<?> value) throws ReflectiveOperationException, IOException {
        for (Class<?> cursor = type; cursor != null; cursor = cursor.getSuperclass()) try {
            Field field = cursor.getDeclaredField(name);
            if (!BASE.equals(cursor.getName()) || field.getType() != value || !Modifier.isProtected(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) throw gap("只读字段最近owner或形状变化：" + name);
            field.setAccessible(true); return field;
        } catch (NoSuchFieldException absent) { /* 仅沿已核父链查最近只读声明。 */ }
        throw new NoSuchFieldException(name);
    }
}
