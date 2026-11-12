package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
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
        new Descriptor(ROOT + "MTELargeChemicalReactor", ENHANCED, 1169, 1, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(ROOT + "MTEImplosionCompressor", EXTENDED, 1001, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR_GLOW),
        new Descriptor(ROOT + "MTEOilCracker", ENHANCED, 1160, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER, () -> Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER_GLOW),
        new Descriptor(ROOT + "MTEElectricBlastFurnace", ROOT + "MTEAbstractMultiFurnace", 1000, 0, 11,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE, () -> Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_GLOW),
        new Descriptor(ROOT + "MTEPyrolyseOven", EXTENDED, 15546, 8, 66,
            () -> Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN, () -> Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN_GLOW),
        new Descriptor(ROOT + "MTEDistillationTower", ENHANCED, 1126, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER, () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_GLOW),
        new Descriptor(ROOT + "MTECryogenicFreezer", EXTENDED, 15565, 0, 106,
            () -> TexturesGtBlock.oMCAIndustrialVacuumFreezer, () -> TexturesGtBlock.oMCAIndustrialVacuumFreezerGlow),
        new Descriptor(ROOT + "MTEMegaChemicalReactor", EXTENDED, 15515, 1, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_CHEMICAL_REACTOR_GLOW),
        new Descriptor(ROOT + "MTEIndustrialMolecularTransformer", EXTENDED, 15558, 0, 113,
            () -> TexturesGtBlock.oMCAIndustrialMolecularTransformer, () -> TexturesGtBlock.oMCAIndustrialMolecularTransformerGlow),
        new Descriptor(ROOT + "MTEThermalBoiler", EXTENDED, 15557, 0, 65,
            () -> TexturesGtBlock.oMCAThermalBoiler, () -> TexturesGtBlock.oMCAThermalBoilerGlow)
    };
    private GregTechStandardControllerTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return find(definition) != null; }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        Descriptor descriptor = find(definition);
        // Definition已由所属固定命名表按正式身份选出；重名热解炉的语义别名不等于原生构造名。
        if (descriptor == null || definition.pipe || definition.id != descriptor.id) throw gap("不是已核命名注册原型");
        descriptor.verify(definition.prototype().getClass());
        // 只在命中所属型号后解析图标；单个可选ABI缺口不使共享类型表初始化失败。
        try {
            return GregTechAlignedControllerCube.prepare(definition, state, descriptor.page, descriptor.index,
                descriptor.front.get(), descriptor.glow.get());
        } catch (LinkageError unavailable) {
            club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable);
            throw new VanillaBlockAppearance.Unavailable("控制器所属图标ABI不可用：" + descriptor.type, unavailable);
        }
    }
    private static Descriptor find(ForgeGregTechMachines.Definition definition) {
        if (definition == null || definition.prototype() == null) return null;
        String type = definition.prototype().getClass().getName();
        for (Descriptor descriptor : TYPES) if (descriptor.type.equals(type)) return descriptor;
        return null;
    }
    private static final class Descriptor {
        final String type, parent;
        final int id, page, index;
        final Supplier<IIconContainer> front, glow;
        Descriptor(String type, String parent, int id, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow) {
            this.type = type; this.parent = parent; this.id = id;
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
                club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable);
                throw new VanillaBlockAppearance.Unavailable("精确265控制器cube ABI不可用：" + unavailable.getMessage(), unavailable);
            }
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT标准控制器外观：" + reason);
    }
}
