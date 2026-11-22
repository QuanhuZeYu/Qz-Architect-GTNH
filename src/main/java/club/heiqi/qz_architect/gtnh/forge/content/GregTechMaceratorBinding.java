package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.EnumSet;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.instance.MaterialContainer;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaceratorProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.instance.ForgeStoredItems;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import static club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaceratorProfile.*;

/** 两代粉碎机等级由各自原生放置、掉落与存档回调携带，共用控制器处理姿态、开关和库存。 */
public final class GregTechMaceratorBinding implements GregTechMetaBindings.Binding {
    public static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEIndustrialMacerator";
    private static final String LABEL = "工业粉碎机", TIER_TAG = "mTier", STRUCTURE_TIER_TAG = "structureTier";
    private static final GregTechConfiguration.Declaration CONFIGURATION = new GregTechConfiguration.Declaration(
        Collections.emptySet(), Collections.emptySet(), false, EnumSet.allOf(GregTechConfiguration.Role.class));

    private final SourceFacts source;
    private final ProductFacts products;
    private final GregTechControllerOwners owners;
    private final GregTechResourceOperations.LocalAction upgrade;
    private final String sourceProblem, productProblem, ownerProblem;

    public GregTechMaceratorBinding() {
        source = null;
        products = null;
        owners = null;
        upgrade = null;
        sourceProblem = productProblem = ownerProblem = LABEL + "尚未绑定固定原型";
    }

    private GregTechMaceratorBinding(Object prototype) {
        SourceFacts captured = null;
        String failed = "";
        try {
            captured = new SourceFacts(prototype);
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) {
            failed = LABEL + "来源不可用：" + expectedFailure(unavailable);
        }
        source = captured;
        sourceProblem = failed;
        ProductFacts normal = null;
        if (captured != null) try {
            normal = new ProductFacts(captured);
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) {
            failed = LABEL + "正常成品不可用：" + expectedFailure(unavailable);
        }
        products = normal;
        productProblem = failed;
        GregTechControllerOwners ownership = null;
        failed = sourceProblem;
        if (captured != null) try {
            ownership = new GregTechControllerOwners(captured.carrier, LABEL);
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError unavailable) {
            failed = LABEL + "原生所有者接口不可用：" + expectedFailure(unavailable);
        }
        owners = ownership;
        upgrade = GregTechMaceratorUpgrade.bind(prototype);
        ownerProblem = failed;
    }

    public static boolean supported(Object prototype) {
        return GregTechMaceratorType.find(prototype) != null;
    }

    private static boolean owns(ForgeGregTechMachines.Definition definition) {
        return definition != null && (definition.id == GregTechMaceratorType.MODERN.id
            || definition.id == GregTechMaceratorType.LEGACY.id || supported(definition.prototype()));
    }

    @Override public boolean probe(Object prototype) { return supported(prototype); }
    @Override public boolean requiresConfiguration() { return true; }
    @Override public GregTechMetaBindings.Binding bindEntry(Object prototype) {
        return supported(prototype) ? new GregTechMaceratorBinding(prototype) : null;
    }
    @Override public GregTechResourceOperations.LocalAction localResourceAction(ForgeGregTechMachines.Definition definition) {
        return upgrade;
    }
    @Override public GregTechConfiguration.Declaration configurationDeclaration() { return CONFIGURATION; }

    private SourceFacts source(ForgeGregTechMachines.Definition definition) throws IOException {
        if (source == null) throw gap(sourceProblem);
        source.registry.published(LABEL);
        if (definition == null || definition.prototype() != source.registry.prototype || definition.id != source.model.id
            || definition.pipe || definition.baseType != source.metadata || !source.model.canonical.equals(definition.nativeCanonical)
            || definition.profiles.binding(ID) != this) throw gap("固定用途或成品身份变化");
        return source;
    }

    private ProductFacts products(ForgeGregTechMachines.Definition definition) throws IOException {
        source(definition);
        if (products == null) throw gap(productProblem);
        return products;
    }

    @Override public void preflightCarrierRemoval(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        SourceFacts fixed = source(definition);
        if (owners == null) throw gap(ownerProblem);
        owners.preflightRemoval(tile, fixed.carrierMeta(tile), fixed.model.id, fixed.metadata);
    }

    @Override public void prepareNewCarrier(ForgeGregTechMachines.Definition definition, TileEntity tile, EntityPlayer actor) throws IOException {
        SourceFacts fixed = source(definition);
        if (owners == null) throw gap(ownerProblem);
        owners.prepareNew(tile, fixed.carrierMeta(tile), fixed.model.id, fixed.metadata, actor);
    }

    private static GregTechMaceratorBinding bound(ForgeGregTechMachines.Definition definition) throws IOException {
        GregTechMetaBindings.Binding binding = definition.profiles.binding(ID);
        if (!(binding instanceof GregTechMaceratorBinding)) throw gap("缺少固定所属 binding");
        return (GregTechMaceratorBinding) binding;
    }

    /** 报价和实际放置按同一个固定成品键消费，升级标签已经包含芯片成本。 */
    public static MaterialContainer.Key productKey(ForgeGregTechMachines.Definition definition, SemanticValue state,
        MaterialContainer.Key ordinary) throws IOException {
        if (!owns(definition)) return ordinary;
        ProductFacts fixed = bound(definition).products(definition);
        byte tier = bound(definition).stateTier(state);
        if (ordinary == null || !fixed.base.key.equals(ordinary.key) || !fixed.base.sameIdentity(ordinary))
            throw gap("注册成品键变化");
        if (Item.itemRegistry.getObject(ordinary.identity) != fixed.item) throw gap("成品物品注册变化");
        return tier == BASE ? fixed.base : fixed.upgraded;
    }

    private byte stateTier(SemanticValue state) throws IOException {
        if (source == null) throw gap(sourceProblem);
        if (!source.model.blueprintMachine.equals(SemanticFields.text(state, "machine")))
            throw gap("等级状态与固定型号不符");
        SemanticValue values = GregTechMetaProfiles.values(state, ID);
        String invalid = INSTANCE.validate(values, state);
        if (!invalid.isEmpty()) throw gap(invalid);
        return tier(values);
    }

    @Override public String requiredStateProblem(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        try {
            GregTechMaceratorBinding fixed = bound(definition);
            fixed.products(definition);
            fixed.stateTier(state);
            return "";
        } catch (IOException unavailable) {
            return unavailable.getMessage();
        }
    }

    @Override public boolean permitsLocalDefaultModes(ForgeGregTechMachines.Definition definition, String owner) {
        if (source == null || !source.model.type.equals(owner)) return false;
        try {
            products(definition);
            return true;
        } catch (IOException unavailable) {
            return false;
        }
    }

    @Override public SemanticValue capture(ForgeGregTechMachines.Definition definition, NBTTagCompound raw,
        NBTTagCompound physical, int slots) throws IOException {
        source(definition);
        return values(savedTier(raw));
    }

    @Override public SemanticValue observeConfiguration(ForgeGregTechMachines.Definition definition, Object meta,
        SemanticValue saved) throws IOException {
        byte actual = source(definition).tier(meta);
        if (actual != tier(saved)) throw gap("来源等级与现场读回不符");
        return values(actual);
    }

    @Override public void preflight(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        ProductFacts fixed = products(definition);
        String invalid = INSTANCE.validate(values);
        if (!invalid.isEmpty()) throw gap(invalid);
        if (meta != null && fixed.source.tier(meta) != tier(values)) throw gap("现场成品等级与目标不符");
    }

    @Override public void apply(ForgeGregTechMachines.Definition definition, SemanticValue values, Object meta) throws IOException {
        preflight(definition, values, meta);
    }

    @Override public void write(ForgeGregTechMachines.Definition definition, SemanticValue values, NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        tag.removeTag(STRUCTURE_TIER_TAG);
        tag.setByte(TIER_TAG, tier(values));
    }

    @Override public void clearSource(GregTechMetaProfiles.Profile profile, NBTTagCompound tag) {
        // 同载体编码需先核对旧等级，随后由所属写入入口统一覆盖。
    }

    @Override public void writeExisting(ForgeGregTechMachines.Definition definition, SemanticValue values,
        NBTTagCompound tag) throws IOException {
        preflight(definition, values, null);
        if (savedTier(tag) != tier(values)) throw gap("同载体重载要求保留成品等级");
        tag.setByte(TIER_TAG, tier(values));
    }

    @Override public void preflightReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        byte target = stateTier(state);
        ProductFacts fixed = products(definition);
        if (role == GregTechConfiguration.Role.EXISTING_LOAD && fixed.source.tier(meta) != target)
            throw gap("同载体重载要求保留成品等级");
    }

    @Override public void verifyReload(ForgeGregTechMachines.Definition definition, SemanticValue state, TileEntity tile,
        Object meta, GregTechConfiguration.Role role) throws IOException {
        if (products(definition).source.tier(meta) != stateTier(state)) throw gap("原生加载的成品等级读回不符");
    }

    private static byte savedTier(NBTTagCompound tag) throws IOException {
        // 原生世界加载的历史缺省值为二级，未贴标签的成品放置则从一级开始。
        if (!tag.hasKey(TIER_TAG)) return UPGRADED;
        if (!tag.hasKey(TIER_TAG, 1) || !legalTier(tag.getByte(TIER_TAG))) throw gap("来源 mTier 须为 BYTE 1 或 2");
        return tag.getByte(TIER_TAG);
    }

    private static final class SourceFacts {
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field controllerTier;
        final Class<?> type;
        final GregTechMaceratorType model;
        final int metadata;

        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            model = GregTechMaceratorType.find(prototype);
            if (model == null) throw gap("原型精确类不符");
            type = prototype.getClass();
            if (!model.parent.equals(type.getSuperclass().getName())) throw gap("精确父类变化");
            registry = GregTechMetaFacts.registry(prototype, model.type, model.id, model.canonical, LABEL);
            carrier = GregTechMetaFacts.carrier(type);
            Method baseType = method(type, "getTileEntityBaseType", GregTechStandardControllerType.MULTI, byte.class);
            metadata = (Byte) call(baseType, prototype);
            controllerTier = type.getDeclaredField("controllerTier");
            int modifiers = controllerTier.getModifiers();
            if (controllerTier.getType() != int.class || !Modifier.isPrivate(modifiers) || Modifier.isStatic(modifiers)
                || Modifier.isFinal(modifiers)) throw gap("原生控制器等级字段变化");
            controllerTier.setAccessible(true);
            method(type, "saveNBTData", model.type, void.class, NBTTagCompound.class);
            if (tier(prototype) != BASE) throw gap("原型等级变化");
        }

        private void requireMeta(Object meta) throws IOException {
            registry.published(LABEL);
            if (meta == null || meta.getClass() != type || !model.canonical.equals(call(registry.name, meta))) throw gap("控制器身份变化");
        }

        Object carrierMeta(TileEntity tile) throws IOException {
            if (tile == null || tile.getClass() != carrier.carrierType) throw gap("所有者载体精确类变化");
            Object meta = call(carrier.meta, tile);
            requireMeta(meta);
            if (meta == registry.prototype) throw gap("所有者操作需要独立控制器载体");
            return meta;
        }

        byte tier(Object meta) throws IOException {
            requireMeta(meta);
            carrier.present(meta, model.id, metadata, true, LABEL);
            int value = (Integer) read(controllerTier, meta);
            if (!legalTier(value)) throw gap("现场控制器等级越界");
            return (byte) value;
        }
    }

    private static final class ProductFacts {
        final SourceFacts source;
        final MaterialContainer.Key base, upgraded;
        final Item item;

        ProductFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            Class<?> type = source.type;
            Object prototype = source.registry.prototype;
            Method stack = method(type, "getStackForm", GregTechMetaFacts.META, ItemStack.class, long.class);
            Method construct = method(type, "newMetaEntity", source.model.type, nativeClass(GregTechMetaFacts.MTE), nativeClass(GregTechMetaFacts.TILE));
            Method defaults = method(type, "initDefaultModes", source.model.type, void.class, NBTTagCompound.class);
            Method itemNbt = method(type, "setItemNBT", source.model.type, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", source.model.type, void.class, NBTTagCompound.class);
            ItemStack plain = (ItemStack) call(stack, prototype, 1L);
            if (plain == null || plain.stackSize != 1 || plain.getItemDamage() != source.model.id || plain.hasTagCompound()
                || plain.getItem() == null || plain.getItem().getClass() != nativeClass("gregtech.common.blocks.ItemMachines"))
                throw gap("缺少原注册成品");
            item = plain.getItem();
            base = key(plain);

            // 在独立的未挂载实例上核对原生 ItemMachines 所用的默认回调及原生掉落标签。
            Object detached = call(construct, prototype, (Object) null);
            if (detached == null || detached == prototype || detached.getClass() != type || source.carrier.tile(detached) != null
                || !source.model.canonical.equals(call(source.registry.name, detached))) throw gap("独立控制器构造身份变化");
            NBTTagCompound baseTag = new NBTTagCompound();
            call(defaults, detached, (Object) null);
            call(itemNbt, detached, baseTag);
            if ((Integer) read(source.controllerTier, detached) != BASE || !baseTag.hasNoTags()) throw gap("一级成品标签变化");

            NBTTagCompound expected = new NBTTagCompound();
            expected.setByte(TIER_TAG, UPGRADED);
            NBTTagCompound actual = new NBTTagCompound();
            call(defaults, detached, expected.copy());
            call(itemNbt, detached, actual);
            if ((Integer) read(source.controllerTier, detached) != UPGRADED || !expected.equals(actual)) throw gap("二级成品标签变化");
            ItemStack tagged = plain.copy();
            tagged.setTagCompound(actual);
            upgraded = key(tagged);
        }

        private MaterialContainer.Key key(ItemStack stack) throws IOException {
            MaterialContainer.Key key = ForgeStoredItems.key(stack);
            if (key == null || key.hasData() != stack.hasTagCompound()) throw gap("成品缺少完整材料键");
            ItemStack restored = ForgeStoredItems.restore(key, 1);
            if (restored == null || restored.getItem() != item || restored.getItemDamage() != source.model.id
                || restored.stackSize != 1 || !ItemStack.areItemStackTagsEqual(stack, restored)) throw gap("完整成品键重建不符");
            return key;
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) {
        return new ForgeBlockContent.HostEncodingGap(LABEL + "：" + message);
    }
}
