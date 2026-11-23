package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFlotationMaterialLockProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 两代材料锁完整保真；成品安装不读锁，首版仅恢复空身份。 */
final class GregTechFlotationMaterialLockFacts {
    static final String MODERN = "gregtech.common.tileentities.machines.multi.MTEFrothFlotationCell";
    static final String LEGACY = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTEFrothFlotationCellLegacy";
    static final String ROOT = GregTechFlotationMaterialLockProfile.ROOT;
    private GregTechFlotationMaterialLockFacts() {}
    static boolean matches(Object prototype) { return prototype != null && (MODERN.equals(prototype.getClass().getName()) || LEGACY.equals(prototype.getClass().getName())); }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("浮选材料锁：" + detail); }
    static SemanticValue checked(SemanticValue value) throws IOException {
        String problem = GregTechFlotationMaterialLockProfile.INSTANCE.validate(value);
        if (!problem.isEmpty()) throw gap(problem); return value;
    }
    static SemanticValue decode(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        if (raw.hasKey(ROOT) && !raw.hasKey(ROOT, 8)) throw gap("lockedMaterialName不是STRING，原始证据已保留");
        return GregTechFlotationMaterialLockProfile.values(raw.hasKey(ROOT) ? raw.getString(ROOT) : null);
    }
    static void requireEmpty(SemanticValue value) throws IOException {
        checked(value);
        if (!GregTechFlotationMaterialLockProfile.material(value).isEmpty())
            throw gap("已保留非空材料身份；当前缺少携带原生成品锁的完整材料与安装合同，不能免费换料或重建锁");
    }
    static void requireTarget(SemanticValue state) throws IOException {
        requireEmpty(GregTechMetaProfiles.values(state, GregTechFlotationMaterialLockProfile.ID));
        SemanticValue original = SemanticFields.get(SemanticFields.get(state, "properties"), ROOT);
        if (original != null) {
            NBTTagCompound evidence = ForgeSemanticNbt.compound(SemanticValue.properties(SemanticValue.property(ROOT, original)));
            requireEmpty(decode(evidence));
        }
    }
    static final class Source {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field material;
        final Method save, itemNbt, locking;
        Source(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确类");
            type = prototype.getClass(); boolean modern = MODERN.equals(type.getName());
            String parent = modern ? "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase"
                : "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase";
            if (!parent.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, type.getName(), modern ? 15560 : 31028, "gtpp.multimachine.flotationcell", "浮选材料锁");
            carrier = GregTechMetaFacts.carrier(type);
            material = type.getDeclaredField(ROOT); int flags = material.getModifiers();
            if (material.getDeclaringClass() != type || material.getType() != String.class || !Modifier.isPrivate(flags)
                || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("private String最近owner或flags变化");
            material.setAccessible(true);
            save = method(type, "saveNBTData", type.getName(), void.class, NBTTagCompound.class);
            itemNbt = method(type, "setItemNBT", type.getName(), void.class, NBTTagCompound.class);
            locking = method(type, "isRecipeLockingEnabled", type.getName(), boolean.class);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("浮选材料锁");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确现场身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "浮选材料锁");
        }
        SemanticValue configuration(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            String name = (String) read(material, meta);
            boolean locked = name != null && !name.isEmpty();
            if (!Boolean.valueOf(locked).equals(call(locking, meta))) throw gap("材料身份与原生锁判定不符");
            NBTTagCompound raw = new NBTTagCompound(), product = new NBTTagCompound();
            call(save, meta, raw); call(itemNbt, meta, product);
            // 任意非null STRING均进入原生成品，不将非法前缀名称擅自改为空。
            if (name == null ? raw.hasKey(ROOT) || product.hasKey(ROOT)
                : !raw.hasKey(ROOT, 8) || !product.hasKey(ROOT, 8) || !name.equals(raw.getString(ROOT)) || !name.equals(product.getString(ROOT)))
                throw gap("现场私字段与save/成品NBT不一致");
            return GregTechFlotationMaterialLockProfile.values(name);
        }
        void requireEmptyLive(Object meta) throws IOException { requireEmpty(configuration(meta)); }
    }
    static final class Operations {
        final Source source;
        final GregTechControllerOwners owners;
        Operations(Source source) throws ReflectiveOperationException, IOException {
            this.source = source;
            method(source.type, "loadNBTData", source.type.getName(), void.class, NBTTagCompound.class);
            // Common默认回调为空；不能把带锁ItemNBT误认成会自动恢复锁的成品安装。
            method(source.type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            method(source.type, "onRemoval", "gregtech.api.metatileentity.implementations.MTEMultiBlockBase", void.class);
            method(source.type, "onBlockDestroyed", GregTechMetaFacts.META, void.class);
            method(source.type, "onFirstTick", GregTechMetaFacts.COMMON, void.class, nativeClass(GregTechMetaFacts.TILE));
            owners = new GregTechControllerOwners(source.carrier, "浮选材料锁");
            source.requireEmptyLive(source.registry.prototype);
        }
    }
}
