package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 精确265标准控制器的目标外观：新装inactive前脸，运行active状态不属于蓝图施工配置。 */
@SideOnly(Side.CLIENT)
final class GregTechStandardControllerTextures {
    private static final String ROOT = "gregtech.common.tileentities.machines.multi.",
        ENHANCED = "gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase",
        EXTENDED = "gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase";
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechStandardControllerTextures::gap);
    private static final Descriptor[] TYPES = {
        new Descriptor(ROOT + "MTELargeChemicalReactor", ENHANCED, 1169, "multimachine.chemicalreactor", 1, 48,
            Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(ROOT + "MTEImplosionCompressor", EXTENDED, 1001, "multimachine.implosioncompressor", 0, 16,
            Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR, Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR_GLOW)
    };
    private GregTechStandardControllerTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return find(definition) != null; }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        Descriptor descriptor = find(definition);
        if (descriptor == null || definition.pipe || definition.id != descriptor.id
            || !descriptor.machine.equals(SemanticFields.text(state, "machine"))) throw gap("不是已核命名注册原型");
        descriptor.verify(definition.prototype().getClass());
        return GregTechAlignedControllerCube.prepare(definition, state, descriptor.page, descriptor.index,
            descriptor.front, descriptor.glow);
    }
    private static Descriptor find(ForgeGregTechMachines.Definition definition) {
        if (definition == null || definition.prototype() == null) return null;
        String type = definition.prototype().getClass().getName();
        for (Descriptor descriptor : TYPES) if (descriptor.type.equals(type)) return descriptor;
        return null;
    }
    private static final class Descriptor {
        final String type, parent, machine;
        final int id, page, index;
        final IIconContainer front, glow;
        Descriptor(String type, String parent, int id, String machine, int page, int index, IIconContainer front, IIconContainer glow) {
            this.type = type; this.parent = parent; this.id = id; this.machine = machine;
            this.page = page; this.index = index; this.front = front; this.glow = glow;
        }
        void verify(Class<?> nativeType) {
            try {
                ABI.parents(nativeType, parent);
                ABI.method(nativeType, "getTexture", type, ITexture[].class, IGregTechTileEntity.class,
                    ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                ABI.method(nativeType, "getCasingTexture", type, ITexture.class);
                ABI.geometry(nativeType, true);
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
                throw gap("精确265控制器cube ABI不可用：" + unavailable.getClass().getSimpleName());
            }
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT标准控制器外观：" + reason);
    }
}
