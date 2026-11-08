package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOwnerDetectorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 模式字段只读；写入调用真人螺丝刀，UUID及在线输出交目标原生命周期。 */
final class GregTechOwnerDetectorCodec {
    static final String TYPE = "tectech.thing.metaTileEntity.single.MTEOwnerDetector";
    private static final String LABEL = "玩家检测器";
    private GregTechOwnerDetectorCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field mode;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final GregTechMetaFacts.ZeroSlotTiered layout;
        final Method electric, enetIn, enetOut, ampsIn, ampsOut, euIn, euOut, euStore, steamStore, minimum, facing;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); Class<?> ancestor = type;
            for (String expected : new String[] {TYPE, "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", GregTechMetaFacts.META, GregTechMetaFacts.COMMON}) {
                if (ancestor != nativeClass(expected)) throw gap("玩家检测器精确父链变化"); ancestor = ancestor.getSuperclass();
            }
            layout = new GregTechMetaFacts.ZeroSlotTiered(prototype);
            if (layout.level != GregTechOwnerDetectorProfile.TIER || layout.metadata != GregTechOwnerDetectorProfile.METADATA) throw gap("玩家检测器等级或metadata变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechOwnerDetectorProfile.NATIVE_ID, GregTechOwnerDetectorProfile.MACHINE, LABEL);
            carrier = GregTechMetaFacts.carrier(type);
            mode = type.getDeclaredField("interdimensional"); int flags = mode.getModifiers();
            if (mode.getType() != boolean.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("玩家检测器模式字段声明变化");
            mode.setAccessible(true);
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            electric = method(type, "isElectric", TYPE, boolean.class);
            enetIn = method(type, "isEnetInput", GregTechMetaFacts.META, boolean.class);
            enetOut = method(type, "isEnetOutput", GregTechMetaFacts.META, boolean.class);
            ampsIn = method(type, "maxAmperesIn", TYPE, long.class); ampsOut = method(type, "maxAmperesOut", TYPE, long.class);
            euIn = method(type, "maxEUInput", TYPE, long.class); minimum = method(type, "getMinimumStoredEU", TYPE, long.class);
            euOut = method(type, "maxEUOutput", GregTechMetaFacts.META, long.class);
            euStore = method(type, "maxEUStore", GregTechMetaFacts.META, long.class);
            steamStore = method(type, "maxSteamStore", GregTechMetaFacts.META, long.class);
            facing = method(type, "isFacingValid", TYPE, boolean.class, ForgeDirection.class);
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published(LABEL);
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || !registry.canonical.equals(definition.nativeCanonical) || !layout.matchesDefinition(definition.baseType, definition.circuitSlot)) throw gap("玩家检测器固定用途变化");
        }
        SemanticValue shape(Object value) throws IOException {
            registry.published(LABEL);
            if (value == null || value.getClass() != type || !registry.canonical.equals(call(registry.name, value))) throw gap("玩家检测器精确身份变化");
            layout.shape(value, GregTechOwnerDetectorProfile.TIER, LABEL);
            carrier.present(value, registry.id, layout.metadata, true, LABEL);
            if (!Boolean.FALSE.equals(call(electric, value)) || !Boolean.FALSE.equals(call(enetIn, value)) || !Boolean.FALSE.equals(call(enetOut, value))
                || !Long.valueOf(0).equals(call(ampsIn, value)) || !Long.valueOf(0).equals(call(ampsOut, value))
                || !Long.valueOf(Integer.MAX_VALUE).equals(call(euIn, value)) || !Long.valueOf(0).equals(call(minimum, value))
                || !Long.valueOf(0).equals(call(euOut, value)) || !Long.valueOf(0).equals(call(euStore, value)) || !Long.valueOf(0).equals(call(steamStore, value))) throw gap("玩家检测器零资源电气资格变化");
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) if (!Boolean.TRUE.equals(call(facing, value, side))) throw gap("玩家检测器六侧front资格变化");
            // 原型uuid尚可为null，不能为读取模式而触发saveNBTData写空身份缓存。
            return GregTechOwnerDetectorProfile.values((Boolean) read(mode, value));
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published(LABEL); GregTechMetaFacts.zeroSteamNoFluid(raw, LABEL);
            if (raw.hasKey("mStoredEnergy") && (!raw.hasKey("mStoredEnergy", 4) || raw.getLong("mStoredEnergy") != 0)) throw gap("玩家检测器来源含未承担的EU");
            GregTechMetaFacts.emptyInventory(raw, "玩家检测器库存类型错误", "玩家检测器零槽来源含库存");
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw);
            if (slots != 0 || !raw.hasKey("Inventory", 9)) throw gap("玩家检测器来源缺完整零槽Inventory");
            if (raw.hasKey("eUUID") && !raw.hasKey("eUUID", 8)) throw gap("玩家检测器身份缓存须为STRING");
            if (raw.hasKey("eInterDim") && (!raw.hasKey("eInterDim", 1) || raw.getByte("eInterDim") < 0 || raw.getByte("eInterDim") > 1)) throw gap("玩家检测器模式须为原生BOOLEAN BYTE");
            // 原生load缺根为false，区别于新机构造true。
            return GregTechOwnerDetectorProfile.values(raw.getBoolean("eInterDim"));
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            screw = method(source.type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
        }
        void requireActor(Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else { source.shape(meta); TileEntity tile = source.carrier.live(meta, source.registry.id, source.layout.metadata, false, LABEL); GregTechActors.require(tile.getWorldObj(), actor); }
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            if (wanted.equals(source.shape(meta))) return;
            requireActor(meta, actor);
            TileEntity tile = source.carrier.live(meta, source.registry.id, source.layout.metadata, false, LABEL);
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before); boolean sneaking = actor.isSneaking();
            call(screw, meta, ForgeDirection.UP, actor, .5F, .5F, .5F, null);
            requireActor(meta, actor);
            NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
            before.removeTag("eInterDim"); after.removeTag("eInterDim");
            if (!wanted.equals(source.shape(meta)) || !before.equals(after) || actor.isSneaking() != sneaking) throw gap("玩家检测器正常工具改变模式以外的完整状态");
            tile.markDirty();
        }
    }
    static void checked(SemanticValue value) throws IOException {
        String invalid = GregTechOwnerDetectorProfile.INSTANCE.validate(value); if (!invalid.isEmpty()) throw gap(invalid);
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
