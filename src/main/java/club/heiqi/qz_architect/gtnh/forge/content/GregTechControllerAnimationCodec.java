package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechControllerAnimationProfile;

/** 动画许可的来源与正常工具分别冻结；私有运行字段只读。 */
final class GregTechControllerAnimationCodec {
    private GregTechControllerAnimationCodec() {}
    static GregTechStandardControllerType descriptor(Object prototype) {
        GregTechStandardControllerType type = GregTechStandardControllerType.find(prototype);
        return type == GregTechStandardControllerType.LASER_ENGRAVER || type == GregTechStandardControllerType.NANO_FORGE
            || type == GregTechStandardControllerType.INDUSTRIAL_CUTTING
            || type == GregTechStandardControllerType.GTPP_CENTRIFUGE_LEGACY ? type : null;
    }
    static final class SourceFacts {
        final GregTechStandardController controller;
        final Class<?> type;
        final GregTechStandardControllerType descriptor;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final String key;
        final Field animationFlag, active;
        final Method save, usingAnimations;
        final boolean enabledPolarity;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            controller = new GregTechStandardController(prototype); type = prototype.getClass();
            descriptor = descriptor(prototype);
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, descriptor.machine, "控制器动画");
            carrier = GregTechMetaFacts.carrier(type);
            enabledPolarity = descriptor == GregTechStandardControllerType.GTPP_CENTRIFUGE_LEGACY;
            key = enabledPolarity ? "mIsAnimated"
                : descriptor == GregTechStandardControllerType.NANO_FORGE ? "renderDisabled" : "stopAllRendering";
            animationFlag = flag(type, key);
            usingAnimations = enabledPolarity ? method(type, "usingAnimations", type.getName(), boolean.class) : null;
            active = descriptor == GregTechStandardControllerType.NANO_FORGE ? flag(type, "renderActive") : null;
            save = method(type, "saveNBTData", type.getName(), void.class, NBTTagCompound.class);
            method(type, "loadNBTData", type.getName(), void.class, NBTTagCompound.class);
            if (!GregTechControllerAnimationProfile.values(false).equals(configuration(prototype))) throw gap("控制器动画原型默认值变化");
            if (active != null && (Boolean) read(active, prototype)) throw gap("纳米锻炉原型存在运行动画结构");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            controller.require(definition, meta);
            Object value = meta == null ? controller.prototype : meta;
            if (!registry.canonical.equals(call(registry.name, value))) throw gap("控制器动画运行身份变化");
            carrier.present(value, registry.id, definition.baseType, true, "控制器动画");
        }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey(key)) return GregTechControllerAnimationProfile.values(false);
            if (!raw.hasKey(key, 1) || raw.getByte(key) < 0 || raw.getByte(key) > 1) throw gap("控制器动画开关须为BOOLEAN BYTE：" + key);
            return GregTechControllerAnimationProfile.values(raw.getBoolean(key) ^ enabledPolarity);
        }
        SemanticValue configuration(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type) throw gap("控制器动画精确运行类变化");
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (!raw.hasKey(key)) throw gap("控制器原生保存缺动画开关");
            SemanticValue actual = source(raw);
            boolean stored = (Boolean) read(animationFlag, meta);
            if (!actual.equals(GregTechControllerAnimationProfile.values(stored ^ enabledPolarity))) throw gap("控制器动画字段与原生保存不符");
            if (usingAnimations != null && !Boolean.valueOf(stored).equals(call(usingAnimations, meta)))
                throw gap("控制器公开动画许可与原生保存不符");
            return actual;
        }
        void removal(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
            if (active == null) return;
            if (tile == null || tile.getClass() != carrier.carrierType) throw gap("纳米锻炉拆除载体变化");
            Object meta = call(carrier.meta, tile); require(definition, meta);
            if (carrier.live(meta, registry.id, definition.baseType, false, "控制器动画") != tile) throw gap("纳米锻炉拆除载体身份变化");
            // 原生onBlockDestroyed在动画激活时重建远处结构，超出单格施工边界。
            if ((Boolean) read(active, meta)) throw gap("纳米锻炉动画结构激活中，须先正常停用动画并等待原生回收后拆除");
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        final Method screw;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            if (source.enabledPolarity) {
                screw = method(source.type, "onModeChangeByScrewdriver", source.type.getName(), void.class,
                    ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class);
            } else {
                screw = method(source.type, "onScrewdriverRightClick", source.type.getName(), void.class,
                    ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            }
        }
        void requireActor(Object meta, EntityPlayer actor, int metadata) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else live(meta, actor, metadata);
        }
        private TileEntity live(Object meta, EntityPlayer actor, int metadata) throws IOException {
            TileEntity tile = source.carrier.live(meta, source.registry.id,
                metadata, false, "控制器动画");
            GregTechActors.require(tile.getWorldObj(), actor); return tile;
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor, int metadata) throws IOException {
            if (wanted.equals(source.configuration(meta))) return;
            TileEntity tile = live(meta, actor, metadata);
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before);
            boolean sneaking = actor.isSneaking();
            // 旧离心机的六参入口还会切换配方锁并刷新输入仓，只有五参叶回调负责动画。
            if (source.enabledPolarity) call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F);
            else call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
            SemanticValue actual = source.configuration(meta);
            if (live(meta, actor, metadata) != tile) throw gap("控制器动画工具改变载体");
            NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
            before.removeTag(source.key); after.removeTag(source.key);
            if (!wanted.equals(actual) || !before.equals(after) || actor.isSneaking() != sneaking) throw gap("控制器动画工具改变所属开关以外的持久状态");
            ((IInventory) meta).markDirty();
        }
    }
    private static Field flag(Class<?> type, String name) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name); int flags = field.getModifiers();
        if (field.getType() != boolean.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("控制器动画字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
    static void checked(SemanticValue value) throws IOException {
        String problem = GregTechControllerAnimationProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
    }
    static IOException gap(String problem) { return GregTechMetaFacts.gap("GT控制器动画：" + problem); }
}
