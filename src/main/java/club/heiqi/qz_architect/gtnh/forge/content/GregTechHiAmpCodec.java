package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 高安培Transformer来源与真人工具分开冻结；私有半倍率字段仅只读。 */
final class GregTechHiAmpCodec {
    static final String TYPE = "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTETransformerHiAmp";
    private GregTechHiAmpCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field half; final Method save;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final GregTechMetaFacts.ZeroSlotTiered layout; final int tier, metadata;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            Class<?> ancestor = type;
            for (String expected : new String[] {TYPE, GregTechEnergyModeBindings.TRANSFORMER, "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", GregTechMetaFacts.META, GregTechMetaFacts.COMMON}) {
                if (ancestor != nativeClass(expected)) throw gap("高安培Transformer精确父链变化"); ancestor = ancestor.getSuperclass();
            }
            layout = new GregTechMetaFacts.ZeroSlotTiered(prototype); tier = layout.level; metadata = layout.metadata;
            String canonical = (String) call(method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class), prototype);
            int id = GregTechHiAmpProfile.nativeId(canonical);
            if (GregTechHiAmpProfile.tier(id) != tier || tier < 0 || metadata != club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEnergyModeProfiles.transformerMetadata(tier)) throw gap("高安培Transformer型号或等级变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, canonical, "高安培Transformer"); carrier = GregTechMetaFacts.carrier(type);
            half = type.getDeclaredField("mHalfMode"); int flags = half.getModifiers();
            if (half.getType() != boolean.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("高安培Transformer半倍率字段声明变化");
            half.setAccessible(true);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("高安培Transformer");
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || !registry.canonical.equals(definition.nativeCanonical) || !layout.matchesDefinition(definition.baseType, definition.circuitSlot)) throw gap("高安培Transformer固定用途变化");
        }
        /** 同次校形返回已核配置；工具前后仍分别读取。 */
        SemanticValue shape(Object value) throws IOException {
            return shape(value, null);
        }
        /** 同一次模式观察交入原生叶保存；独立来源入口仍自行保存。 */
        SemanticValue shape(Object value, NBTTagCompound observed) throws IOException {
            registry.published("高安培Transformer");
            if (value == null || value.getClass() != type || !registry.canonical.equals(call(registry.name, value))) throw gap("高安培Transformer精确身份变化");
            layout.shape(value, tier, "高安培Transformer");
            // replacement写前token可以只读未入世界的载体；实际工具写入另核live与actor。
            carrier.present(value, registry.id, metadata, true, "高安培Transformer");
            NBTTagCompound tag = observed;
            if (tag == null) { tag = new NBTTagCompound(); call(save, value, tag); }
            if (!tag.func_150296_c().equals(Collections.singleton("mHalfMode"))) throw gap("高安培Transformer叶保存超出单根");
            SemanticValue actual = sourceValue(tag);
            if (!actual.equals(GregTechHiAmpProfile.values((Boolean) read(half, value)))) throw gap("高安培Transformer字段与原生保存不符");
            return actual;
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("高安培Transformer"); GregTechMetaFacts.zeroSteamNoFluid(raw, "高安培Transformer");
            GregTechMetaFacts.emptyInventory(raw, "高安培Transformer库存类型错误", "高安培Transformer零槽来源含库存");
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw);
            if (slots != 0 || !raw.hasKey("Inventory", 9)) throw gap("高安培Transformer来源缺完整零槽Inventory");
            return sourceValue(raw);
        }
        SemanticValue configuration(Object value) throws IOException { return shape(value); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            screw = method(source.type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
        }
        void requireActor(Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else { source.shape(meta); requireLiveActor(meta, actor); }
        }
        /** 当前调用已完成来源观察后，只重核实际工具所需的live载体与权限。 */
        private TileEntity requireLiveActor(Object meta, EntityPlayer actor) throws IOException {
            TileEntity tile = source.carrier.live(meta, source.registry.id, source.metadata, false, "高安培Transformer");
            GregTechActors.require(tile.getWorldObj(), actor); return tile;
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            SemanticValue current = source.configuration(meta); if (wanted.equals(current)) return;
            TileEntity tile = requireLiveActor(meta, actor);
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before);
            boolean sneaking = actor.isSneaking();
            // 原回调忽略潜行，仅翻转半倍率；不临时改玩家状态，也不load整机或重放资源。
            call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
            SemanticValue actual = source.configuration(meta);
            if (requireLiveActor(meta, actor) != tile) throw gap("高安培Transformer正常工具改变载体");
            NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
            before.removeTag("mHalfMode"); after.removeTag("mHalfMode");
            if (!wanted.equals(actual) || !before.equals(after) || actor.isSneaking() != sneaking) throw gap("高安培Transformer正常工具改变半倍率以外的完整状态");
            ((IInventory) meta).markDirty();
        }
    }
    static SemanticValue sourceValue(NBTTagCompound raw) throws IOException {
        if (!raw.hasKey("mHalfMode", 1) || raw.getByte("mHalfMode") < 0 || raw.getByte("mHalfMode") > 1) throw gap("高安培Transformer半倍率须为原生BOOLEAN BYTE");
        return GregTechHiAmpProfile.values(raw.getBoolean("mHalfMode"));
    }
    static void checked(SemanticValue value) throws IOException { String problem = GregTechHiAmpProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem); }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
