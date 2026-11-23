package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPCBConfigurationProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** PCB真实配置与链接载体的只读ABI；没有私有链接或整机重载写入口。 */
final class GregTechPCBConfigurationFacts {
    static final String PREFIX = "gregtech.common.tileentities.machines.multi.pcb.", FACTORY = PREFIX + "MTEPCBFactory", UPGRADE = PREFIX + "MTEPCBUpgradeBase";
    static final String[] FACTORY_ROOTS = { GregTechPCBConfigurationProfile.ROUGHNESS, "compatMode", "mSetTier", "mBioUpgrade", "mOCTier1Upgrade", "mOCTier2Upgrade",
        "mOCTier1OffsetX", "mOCTier1OffsetZ", "mOCTier2OffsetX", "mOCTier2OffsetZ", "mBioChamber", "mCoolingTower" };
    private GregTechPCBConfigurationFacts() {}
    static int index(Object prototype) {
        if (prototype == null) return -1;
        return Arrays.asList(FACTORY, PREFIX + "MTEPCBBioChamber", PREFIX + "MTEPCBCoolingTower").indexOf(prototype.getClass().getName());
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("PCB配置：" + detail); }
    static SemanticValue checked(SemanticValue value, String kind) throws IOException {
        String problem = GregTechPCBConfigurationProfile.INSTANCE.validate(value);
        if (!problem.isEmpty()) throw gap(problem);
        if (!kind.equals(SemanticFields.text(value, "kind"))) throw gap("配置与固定型号不符");
        return value;
    }
    static NBTTagCompound intent(SemanticValue value) throws IOException {
        SemanticValue encoded = SemanticFields.get(value, "intent");
        NBTTagCompound decoded = ForgeSemanticNbt.compound(encoded);
        if (!encoded.equals(ForgeSemanticNbt.project(decoded))) throw gap("typed配置无法无损往返");
        return decoded;
    }
    static void requireUnlinked(NBTTagCompound raw, boolean factory) throws IOException {
        if (factory) {
            for (Object key : raw.func_150296_c()) {
                String root = (String) key;
                if (root.equals(GregTechPCBConfigurationProfile.ROUGHNESS)) continue;
                if (!Arrays.asList(FACTORY_ROOTS).contains(root)) throw gap("配置含未声明的原根：" + root);
                // compatMode存在本身会在原生load设isSet；旧compat/链接意图也不能降为空。
                throw gap("已保留旧Compat或升级链接完整意图；当前仅恢复无Compat且未链接的PCB Factory");
            }
            if (!raw.hasKey(GregTechPCBConfigurationProfile.ROUGHNESS, 5)
                || GregTechPCBConfigurationProfile.traceSize(ForgeSemanticNbt.project(raw.getTag(GregTechPCBConfigurationProfile.ROUGHNESS))) < 0)
                throw gap("粗糙度原FLOAT不在正常setTraceSize的50..200唯一映射，完整原位已保留");
        } else {
            for (Object root : raw.func_150296_c()) if (!"controllers".equals(root)) throw gap("升级链接含未声明的原根");
            if (raw.hasKey("controllers") && (!raw.hasKey("controllers", 11) || raw.getIntArray("controllers").length != 0))
                throw gap("已保留controllers完整typed链接意图；当前仅恢复未链接升级，不能删除或重建数据棒绑定");
        }
    }
    static final class Source {
        final Class<?> type;
        final int index;
        final String kind, owner;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method save;
        final Field roughness, compat, bio, cooling, coords;
        final Field[] upgradeCoordinates;
        final Field compatSet;
        Source(Object prototype) throws ReflectiveOperationException, IOException {
            index = index(prototype); if (index < 0) throw gap("未声明的精确型号");
            type = prototype.getClass(); kind = new String[] { "factory", "bio_chamber", "cooling_tower" }[index];
            owner = index == 0 ? FACTORY : UPGRADE;
            String parent = index == 0 ? "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase" : UPGRADE;
            if (!parent.equals(type.getSuperclass().getName())) throw gap("精确直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, type.getName(), new int[] { 356, 730, 731 }[index],
                new String[] { "multimachine.pcbfactory", "multimachine.pcbbiochamber", "multimachine.pcbcoolingtower" }[index], "PCB配置");
            carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", owner, void.class, NBTTagCompound.class);
            if (index == 0) {
                roughness = privateField(type, "mRoughnessMultiplier", float.class);
                Class<?> compatType = nativeClass(FACTORY + "$CompatMode");
                compat = privateField(type, "compatMode", compatType);
                compatSet = compatType.getDeclaredField("isSet");
                if (compatSet.getType() != boolean.class || Modifier.isStatic(compatSet.getModifiers()) || Modifier.isFinal(compatSet.getModifiers())) throw gap("Compat isSet声明变化");
                compatSet.setAccessible(true);
                bio = privateField(type, "mBioChamber", nativeClass(PREFIX + "MTEPCBBioChamber"));
                cooling = privateField(type, "mCoolingTower", nativeClass(PREFIX + "MTEPCBCoolingTower"));
                upgradeCoordinates = new Field[6]; int position = 0;
                for (String prefix : new String[] { "mBioChamber", "mCoolingTower" }) for (String axis : new String[] { "X", "Y", "Z" })
                    upgradeCoordinates[position++] = privateField(type, prefix + axis, int.class);
                coords = null;
            } else {
                roughness = compat = bio = cooling = compatSet = null; upgradeCoordinates = new Field[0];
                coords = type.getSuperclass().getDeclaredField("controllerCoords"); int flags = coords.getModifiers();
                if (coords.getDeclaringClass() != type.getSuperclass() || coords.getType() != Set.class || !Modifier.isProtected(flags)
                    || !Modifier.isFinal(flags) || Modifier.isStatic(flags)) throw gap("升级controllerCoords声明变化");
                coords.setAccessible(true);
            }
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("PCB配置");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确现场身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "PCB配置");
        }
        SemanticValue capture(NBTTagCompound raw) throws IOException {
            if (raw == null) throw gap("来源NBT缺席");
            NBTTagCompound selected = new NBTTagCompound();
            for (String root : index == 0 ? FACTORY_ROOTS : new String[] { "controllers" }) if (raw.hasKey(root)) selected.setTag(root, raw.getTag(root).copy());
            // 原生load缺根getFloat为0，不能伪造构造默认1。
            if (index == 0 && !raw.hasKey(GregTechPCBConfigurationProfile.ROUGHNESS)) selected.setFloat(GregTechPCBConfigurationProfile.ROUGHNESS, 0f);
            return GregTechPCBConfigurationProfile.values(kind, ForgeSemanticNbt.project(selected));
        }
        void requireTarget(SemanticValue state) throws IOException {
            requireValue(GregTechMetaProfiles.values(state, GregTechPCBConfigurationProfile.ID));
            SemanticValue properties = SemanticFields.get(state, "properties");
            if (properties != null) {
                NBTTagCompound original = ForgeSemanticNbt.compound(properties);
                NBTTagCompound selected = intent(capture(original));
                // 原来源缺粗糙度按原生0保留缺口，目标修改不能吞掉坏原证据。
                requireUnlinked(selected, index == 0);
            }
        }
        void requireValue(SemanticValue value) throws IOException { requireUnlinked(intent(checked(value, kind)), index == 0); }
        SemanticValue live(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (index == 0) {
                if (!raw.hasKey(GregTechPCBConfigurationProfile.ROUGHNESS, 5)
                    || Float.floatToRawIntBits((Float) read(roughness, meta)) != Float.floatToRawIntBits(raw.getFloat(GregTechPCBConfigurationProfile.ROUGHNESS))) throw gap("现场粗糙度与save不一致");
            }
            return capture(raw);
        }
        void requireUnlinkedLive(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            if (index == 0) {
                Object mode = read(compat, meta);
                if (mode == null || Boolean.TRUE.equals(read(compatSet, mode)) || read(bio, meta) != null || read(cooling, meta) != null) throw gap("现场存在Compat或升级引用");
                for (Field coordinate : upgradeCoordinates) if ((Integer) read(coordinate, meta) != 0) throw gap("现场保留待解析升级坐标");
            } else {
                Object actual = read(coords, meta);
                if (!(actual instanceof Set) || !((Set<?>) actual).isEmpty()) throw gap("现场升级仍持有controller绑定，不能覆盖或移除");
            }
            requireValue(live(meta));
        }
    }
    static final class Operations {
        final Source source;
        final Method setter, getter;
        final GregTechControllerOwners owners;
        Operations(Source source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.type, "loadNBTData", source.owner, void.class, NBTTagCompound.class);
            method(source.type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            method(source.type, "onRemoval", "gregtech.api.metatileentity.implementations.MTEMultiBlockBase", void.class);
            method(source.type, "onBlockDestroyed", source.owner, void.class);
            method(source.type, "onFirstTick", GregTechMetaFacts.COMMON, void.class, nativeClass(GregTechMetaFacts.TILE));
            setter = source.index == 0 ? method(source.type, "setTraceSize", FACTORY, void.class, int.class) : null;
            getter = source.index == 0 ? method(source.type, "getTraceSize", FACTORY, int.class) : null;
            owners = new GregTechControllerOwners(source.carrier, "PCB配置");
            source.requireUnlinkedLive(source.registry.prototype);
        }
        void apply(Object meta, SemanticValue value) throws IOException {
            source.requireValue(value); source.requireUnlinkedLive(meta);
            if (source.index == 0) {
                SemanticValue raw = SemanticFields.get(SemanticFields.get(value, "intent"), GregTechPCBConfigurationProfile.ROUGHNESS);
                int width = GregTechPCBConfigurationProfile.traceSize(raw);
                call(setter, meta, width);
                float restored = (Float) read(source.roughness, meta);
                if (Float.floatToRawIntBits(restored) != (int) raw.bits()
                    || !Integer.valueOf((int) ((1f / restored) * 100f)).equals(call(getter, meta))) throw gap("正常setter粗糙度回证不一致");
                SemanticValue saved = SemanticFields.get(SemanticFields.get(source.live(meta), "intent"), GregTechPCBConfigurationProfile.ROUGHNESS);
                if (!raw.equals(saved)) throw gap("正常setter保存根未保持FLOAT原位");
            }
        }
    }
    private static Field privateField(Class<?> type, String name, Class<?> value) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getDeclaringClass() != type || field.getType() != value || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("私字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
}
