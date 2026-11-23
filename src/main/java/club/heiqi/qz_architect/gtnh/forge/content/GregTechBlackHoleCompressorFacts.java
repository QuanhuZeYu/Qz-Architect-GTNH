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
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlackHoleCompressorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBlackHoleCompressorResources;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 来源、正常render工具与资源恢复资格分别固定，不触发催化和处理tick。 */
final class GregTechBlackHoleCompressorFacts {
    static final String TYPE = "gregtech.common.tileentities.machines.multi.compressor.MTEBlackHoleCompressor";
    static final String[] ROOTS = {"blackHoleStatus", "blackHoleStability", "catalyzingCounter", "catalyzingCostModifier"};
    private GregTechBlackHoleCompressorFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("黑洞压缩机：" + message); }
    static boolean render(SemanticValue value) { return SemanticFields.get(value, "shouldRender").bits() != 0; }
    static NBTTagCompound cold() {
        NBTTagCompound raw = new NBTTagCompound(); raw.setByte("blackHoleStatus", (byte) 1); raw.setFloat("blackHoleStability", 100F);
        raw.setInteger("catalyzingCounter", 0); raw.setInteger("catalyzingCostModifier", 1); return raw;
    }
    static SemanticValue resource(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        NBTTagCompound rights = new NBTTagCompound();
        // 缺根不补构造值：保存原证据并交独立资格诊断，不能把历史残态归成新机。
        for (String root : ROOTS) if (raw.hasKey(root)) rights.setTag(root, raw.getTag(root).copy());
        return GregTechBlackHoleCompressorResources.resources(ForgeSemanticNbt.project(rights));
    }
    static void requireCold(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        for (String root : ROOTS) if (!raw.hasKey(root, 99)) throw gap(root + "缺席或非数值，完整原证据已保留");
        if (raw.getByte("blackHoleStatus") != 1 || raw.getFloat("blackHoleStability") != 100F
            || raw.getInteger("catalyzingCounter") != 0 || raw.getInteger("catalyzingCostModifier") != 1)
            throw gap("催化权益非原生完整冷态1/100/0/1，尚无迁移能力");
    }
    static final class SourceFacts {
        final Class<?> type; final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save, slots, capacity; final Field status, stability, counter, cost, render;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("不是精确BHC叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父链变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 3008, "multimachine.blackholecompressor", "黑洞压缩机");
            carrier = GregTechMetaFacts.carrier(type); save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            capacity = method(type, "maxEUStore", "gregtech.api.metatileentity.MetaTileEntity", long.class);
            status = field(type, "blackHoleStatus", byte.class); stability = field(type, "blackHoleStability", float.class);
            counter = field(type, "catalyzingCounter", int.class); cost = field(type, "catalyzingCostModifier", int.class); render = field(type, "shouldRender", boolean.class);
            shape(prototype); checked(configuration(prototype));
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta)) || !Long.valueOf(0L).equals(call(capacity, meta))) throw gap("精确运行类、两槽或独立零储能容量变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("黑洞压缩机");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定原型身份变化");
            Object actual = meta == null ? registry.prototype : meta; shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("canonical变化");
            carrier.present(actual, registry.id, definition.baseType, true, "黑洞压缩机");
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechBlackHoleCompressorProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem); return value;
        }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (raw.hasKey("shouldRender") && !raw.hasKey("shouldRender", 99)) throw gap("shouldRender不是可读取的数值原根");
            // native load含hasKey；缺根保持构造true。
            return GregTechBlackHoleCompressorProfile.values(!raw.hasKey("shouldRender") || raw.getBoolean("shouldRender"));
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            SemanticValue value = source(raw); if (render(value) != (Boolean) read(render, meta)) throw gap("render保存与只读字段不符"); return value;
        }
        NBTTagCompound snapshot(Object meta) throws IOException {
            shape(meta); NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (raw.getByte("blackHoleStatus") != (Byte) read(status, meta)
                || Float.floatToRawIntBits(raw.getFloat("blackHoleStability")) != Float.floatToRawIntBits((Float) read(stability, meta))
                || raw.getInteger("catalyzingCounter") != (Integer) read(counter, meta) || raw.getInteger("catalyzingCostModifier") != (Integer) read(cost, meta)) throw gap("权益保存与只读字段不符");
            return raw;
        }
        void requireZeroLive(Object meta) throws IOException { requireCold(snapshot(meta)); }
        void requireTarget(SemanticValue state) throws IOException {
            SemanticValue rights = SemanticFields.get(SemanticFields.get(state, "resources"), GregTechBlackHoleCompressorResources.CATALYSIS);
            if (rights == null) throw gap("目标缺少完整催化资源"); NBTTagCompound raw = ForgeSemanticNbt.compound(rights);
            if (!rights.equals(ForgeSemanticNbt.project(raw)) || raw.func_150296_c().size() != ROOTS.length) throw gap("权益typed资源无法完整往返");
            requireCold(raw);
            SemanticValue props = SemanticFields.get(state, "properties"); NBTTagCompound evidence = new NBTTagCompound();
            for (String root : ROOTS) {
                SemanticValue value = SemanticFields.get(props, root);
                if (value != null) evidence.setTag(root, ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(root, value))).getTag(root));
            }
            requireCold(evidence);
        }
    }
    /** 根据真实输入EU、叶状态与独立等级算法计算并行，不用原生返回值当期望值。 */
    static final class IndependentParallelFacts {
        final Method input, parallel; final Field status, stability, ordinaryRecipe; final long minimumVoltage;
        IndependentParallelFacts(Class<?> type) throws ReflectiveOperationException, IOException {
            input = method(type, "getMaxInputEu", "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase", long.class);
            parallel = method(type, "getMaxParallelRecipes", TYPE, int.class);
            status = field(type, "blackHoleStatus", byte.class); stability = field(type, "blackHoleStability", float.class);
            ordinaryRecipe = field(type, "isNotBlackHoleRecipe", boolean.class);
            Class<?> values = Class.forName("gregtech.api.enums.GTValues", false, type.getClassLoader()); Field table = values.getField("V");
            if (table.getType() != long[].class || !Modifier.isStatic(table.getModifiers())) throw gap("电压等级表声明变化");
            long[] levels = ((long[]) read(table, null)).clone(); if (levels.length == 0 || levels[0] < 0) throw gap("最低电压无效");
            minimumVoltage = levels[0];
        }
        int maximum(Object meta) throws IOException {
            long eu = (Long) call(input, meta); if (eu < 0) throw gap("实际输入EU为负");
            int tier = eu <= minimumVoltage ? 0 : (64 - Long.numberOfLeadingZeros(eu - 1) - 2) / 2;
            int expected = 8 * tier; byte state = (Byte) read(status, meta); float stable = (Float) read(stability, meta);
            boolean ordinary = (Boolean) read(ordinaryRecipe, meta);
            if (state == 4) expected = ordinary ? Integer.MAX_VALUE : expected * 4;
            else {
                if (state == 5) expected *= 4;
                if (stable < 50F) {
                    expected *= 2;
                    if (stable < 20F) expected = ordinary ? Integer.MAX_VALUE : expected * 2;
                }
            }
            if (!Integer.valueOf(expected).equals(call(parallel, meta))) throw gap("独立输入EU/黑洞状态并行公式回证不符");
            return expected;
        }
    }
    static final class ResourceOperations {
        final SourceFacts source;
        ResourceOperations(SourceFacts source) throws ReflectiveOperationException, IOException { this.source = source; method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class); source.requireZeroLive(source.registry.prototype); }
        void requireZero(Object meta) throws IOException { source.requireZeroLive(meta); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw, owner, privateAccess;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            screw = method(source.type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, java.util.UUID.class);
            privateAccess = method(source.carrier.carrierType, "privateAccess", GregTechMetaFacts.BASE, boolean.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            source.require(definition, meta); return source.carrier.live(meta, source.registry.id, definition.baseType, false, "黑洞render配置");
        }
        void actor(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            TileEntity tile = live(definition, meta); GregTechActors.require(tile.getWorldObj(), actor);
            if (Boolean.TRUE.equals(call(privateAccess, tile)) && !actor.getUniqueID().equals(call(owner, tile))) throw gap("正常工具操作者不是当前所有者");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            source.checked(wanted); if (meta == null) { actor(definition, null, actor); return; }
            if (!wanted.equals(source.configuration(meta))) {
                actor(definition, meta, actor);
                // 冷态正常工具不创建世界黑洞；有黑洞时由资源guard拒绝迁移，配置仍可沿原生工具切换。
            }
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor); if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = live(definition, meta); boolean sneaking = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            NBTTagCompound expected = full(tile); expected.setBoolean("shouldRender", render(wanted));
            try {
                actor.setSneaking(false); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
                if (!wanted.equals(source.configuration(meta)) || !expected.equals(full(tile))) throw gap("正常render工具改变配置以外的完整NBT");
                if (actor.rotationYaw != yaw || actor.rotationPitch != pitch) throw gap("正常工具改变玩家朝向");
            } finally { actor.setSneaking(sneaking); }
        }
    }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    private static Field field(Class<?> type, String name, Class<?> expected) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != expected || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("私有只读字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
}
