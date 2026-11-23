package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechQuantumForceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 两姿态螺丝刀是实际玩家配置入口；缓存、增益和外置仓库存不写。 */
final class GregTechQuantumForceFacts {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTEQuantumForceTransformer";
    private GregTechQuantumForceFacts() {}
    static boolean matches(Object prototype) { return prototype != null && TYPE.equals(prototype.getClass().getName()); }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap("量子转换器：" + detail); }
    static boolean flag(SemanticValue value, String key) { return SemanticFields.get(value, key).bits() != 0; }
    static SemanticValue checked(SemanticValue value) throws IOException {
        String problem = GregTechQuantumForceProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem); return value;
    }
    static SemanticValue capture(NBTTagCompound raw) throws IOException {
        if (raw == null) throw gap("来源NBT缺席");
        for (String key : GregTechQuantumForceProfile.INSTANCE.sourceFields()) if (raw.hasKey(key) && !raw.hasKey(key, 1)) throw gap("玩家开关不是原生BYTE，来源证据保留");
        return GregTechQuantumForceProfile.values(raw.getBoolean("mFluidMode"), raw.getBoolean("renderDisabled"));
    }
    static final class SourceFacts {
        final Class<?> type;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Method save;
        final Field fluid, animation, inventory, housings;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            if (!matches(prototype)) throw gap("未声明的精确叶"); type = prototype.getClass();
            if (!"gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase".equals(type.getSuperclass().getName())) throw gap("直接父类变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, 31151, "quantumforcetransformer.controller.tier.single", "量子转换器");
            carrier = GregTechMetaFacts.carrier(type); save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            fluid = declared(type, "mFluidMode", boolean.class, Modifier.PRIVATE, false);
            animation = declared(type, "renderDisabled", boolean.class, Modifier.PRIVATE, false);
            inventory = declared(nativeClass(GregTechMetaFacts.COMMON), "mInventory", ItemStack[].class, Modifier.PUBLIC, true);
            housings = declared(type, "catalystHousings", ArrayList.class, Modifier.PRIVATE, true);
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("量子转换器");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定用途变化");
            Object actual = meta == null ? registry.prototype : meta;
            if (actual.getClass() != type || !registry.canonical.equals(call(registry.name, actual))) throw gap("精确现场身份变化");
            carrier.present(actual, registry.id, definition.baseType, true, "量子转换器");
        }
        SemanticValue configuration(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("精确运行类变化");
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            SemanticValue actual = GregTechQuantumForceProfile.values((Boolean) read(fluid, meta), (Boolean) read(animation, meta));
            if (!raw.hasKey("mFluidMode", 1) || !raw.hasKey("renderDisabled", 1) || !actual.equals(capture(raw))) throw gap("私字段与原生save配置不一致");
            return actual;
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        final Method screw, owner, privateAccess;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            screw = method(source.type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            owner = method(source.carrier.carrierType, "getOwnerUuid", GregTechMetaFacts.BASE, java.util.UUID.class);
            privateAccess = method(source.carrier.carrierType, "privateAccess", GregTechMetaFacts.BASE, boolean.class);
            method(source.type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            if (!GregTechQuantumForceProfile.values(false, false).equals(source.configuration(source.registry.prototype))) throw gap("构造双工具缺省变化");
        }
        TileEntity live(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            source.require(definition, meta); return source.carrier.live(meta, source.registry.id, definition.baseType, false, "量子工具");
        }
        void actor(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) { GregTechActors.require(actor == null ? null : actor.worldObj, actor); return; }
            TileEntity tile = live(definition, meta); GregTechActors.require(tile.getWorldObj(), actor);
            if ((Boolean) call(privateAccess, tile) && !actor.getUniqueID().equals(call(owner, tile)) || !tile.getWorldObj().canMineBlock(actor, tile.xCoord, tile.yCoord, tile.zCoord)
                || !actor.canPlayerEdit(tile.xCoord, tile.yCoord, tile.zCoord, ForgeDirection.UP.ordinal(), actor.getHeldItem())) throw gap("正常工具需要满足原生私有访问规则及目标编辑权限");
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            checked(wanted);
            if (meta == null) { actor(definition, null, actor); return; }
            if (!wanted.equals(source.configuration(meta))) { actor(definition, meta, actor); new Preserved(source, meta); }
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            preflight(definition, meta, wanted, actor);
            SemanticValue current = source.configuration(meta); if (wanted.equals(current)) return;
            boolean sneaking = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            try {
                if (flag(wanted, "mFluidMode") != flag(current, "mFluidMode")) tool(definition, meta, actor, false);
                if (flag(wanted, "renderDisabled") != flag(current, "renderDisabled")) tool(definition, meta, actor, true);
                if (!wanted.equals(source.configuration(meta)) || actor.rotationYaw != yaw || actor.rotationPitch != pitch) throw gap("正常两姿态工具回证或玩家朝向不符");
            } finally { actor.setSneaking(sneaking); }
        }
        private void tool(ForgeGregTechMachines.Definition definition, Object meta, EntityPlayer actor, boolean sneaking) throws IOException {
            actor(definition, meta, actor); TileEntity tile = live(definition, meta); Preserved preserved = new Preserved(source, meta);
            String key = sneaking ? "renderDisabled" : "mFluidMode";
            SemanticValue current = source.configuration(meta); NBTTagCompound expected = full(tile); expected.setBoolean(key, !flag(current, key));
            actor.setSneaking(sneaking); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
            preserved.verify();
            if (live(definition, meta) != tile || !expected.equals(full(tile)) || flag(source.configuration(meta), key) == flag(current, key)) throw gap("正常工具改变目标开关以外的完整NBT或载体");
        }
    }
    /** 玩家库存槽引用和外置仓引用均不由工具替换；外置催化剂资产仍属于各仓方块。 */
    static final class Preserved {
        final SourceFacts source; final Object meta, inventory, housings; final ItemStack[] slots, copies; final Object[] hatchRefs;
        Preserved(SourceFacts source, Object meta) throws IOException {
            this.source = source; this.meta = meta; inventory = read(source.inventory, meta); housings = read(source.housings, meta);
            if (!(inventory instanceof ItemStack[]) || ((ItemStack[]) inventory).length != 2 || !(housings instanceof List)) throw gap("普通两槽或结构仓列表变化");
            slots = ((ItemStack[]) inventory).clone(); copies = new ItemStack[slots.length];
            for (int i = 0; i < slots.length; i++) copies[i] = slots[i] == null ? null : slots[i].copy();
            hatchRefs = ((List<?>) housings).toArray();
        }
        void verify() throws IOException {
            if (read(source.inventory, meta) != inventory || read(source.housings, meta) != housings || ((List<?>) housings).size() != hatchRefs.length) throw gap("工具改变库存或结构仓容器引用");
            for (int i = 0; i < slots.length; i++) if (((ItemStack[]) inventory)[i] != slots[i] || !ItemStack.areItemStacksEqual(copies[i], slots[i])) throw gap("工具改变普通槽实物或引用");
            for (int i = 0; i < hatchRefs.length; i++) if (((List<?>) housings).get(i) != hatchRefs[i]) throw gap("工具改变外置仓扫描引用");
        }
    }
    static NBTTagCompound full(TileEntity tile) { NBTTagCompound raw = new NBTTagCompound(); tile.writeToNBT(raw); return raw; }
    static Field declared(Class<?> type, String name, Class<?> value, int visibility, boolean immutable) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getDeclaringClass() != type || field.getType() != value || (flags & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE)) != visibility
            || Modifier.isStatic(flags) || Modifier.isFinal(flags) != immutable) throw gap("字段owner/type/flags变化：" + name);
        field.setAccessible(true); return field;
    }
}
