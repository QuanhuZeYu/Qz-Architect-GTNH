package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.platform.forge.content.ForgeInventoryCodec;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType;

/** 精确265标准控制器的目标外观：新装inactive前脸，运行active状态不属于蓝图施工配置。 */
@SideOnly(Side.CLIENT)
final class GregTechStandardControllerTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechStandardControllerTextures::gap);
    // 随客户端策略注册固定型号索引；图标、机壳及原型探测仍由命中的型号按当前资源解析。
    private final Map<GregTechStandardControllerType, Descriptor> types = index(
        new Descriptor(GregTechStandardControllerType.ORE_FACTORY_LEGACY, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY, () -> Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY_GLOW),
        new Descriptor(GregTechStandardControllerType.ORE_FACTORY, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY, () -> Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY_GLOW),
        new Descriptor(GregTechStandardControllerType.NEUTRALIZATION_ENGINE, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LNE, () -> Textures.BlockIcons.OVERLAY_FRONT_LNE_GLOW, true, GeometryScope.NEUTRALIZATION_BODY),
        new Descriptor(GregTechStandardControllerType.WORMHOLE, 8, 0,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow),
        new Descriptor(GregTechStandardControllerType.EXOFOUNDRY, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_EXOFOUNDRY, () -> Textures.BlockIcons.OVERLAY_FRONT_EXOFOUNDRY_GLOW, true, GeometryScope.EXOFOUNDRY_BODY,
            () -> blockBody(gregtech.api.GregTechAPI.sBlockCasingsFoundry, 0)),
        new Descriptor(GregTechStandardControllerType.MOLECULAR_ASSEMBLER, 0, 48,
            () -> Textures.BlockIcons.OVERLAY_ME_HATCH, () -> Textures.BlockIcons.OVERLAY_ME_HATCH_GLOW),
        new Descriptor(GregTechStandardControllerType.BEAM_COLLIDER, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LHC, () -> null, false, GeometryScope.STANDARD_CUBE, GregTechStandardControllerTextures::colliderBody),
        new Descriptor(GregTechStandardControllerType.BEAM_CRAFTER, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_BEAMCRAFTER, () -> null, false, GeometryScope.STANDARD_CUBE, GregTechStandardControllerTextures::shieldedAcceleratorBody),
        new Descriptor(GregTechStandardControllerType.BEAM_STABILIZER, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_BEAM_STABILIZER, () -> null, false, GeometryScope.STANDARD_CUBE, GregTechStandardControllerTextures::shieldedAcceleratorBody),
        new Descriptor(GregTechStandardControllerType.NANO_COMPLEX, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_NANOCHIP_ASSEMBLY_COMPLEX, () -> Textures.BlockIcons.OVERLAY_FRONT_NANOCHIP_ASSEMBLY_COMPLEX_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_BOARD_PROCESSOR, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_BOARD_PROCESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_BOARD_PROCESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.CHARCOAL_PIT, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_CHARCOAL_PIT, () -> Textures.BlockIcons.OVERLAY_CHARCOAL_PIT_GLOW, true, GeometryScope.BASE_WORLD_UP),
        new Descriptor(GregTechStandardControllerType.CLEANROOM, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_TOP_CLEANROOM, () -> Textures.BlockIcons.OVERLAY_TOP_CLEANROOM_GLOW, true, GeometryScope.BASE_WORLD_ENDS),
        driller(GregTechStandardControllerType.OIL_DRILL_INFINITE, true),
        new Descriptor(GregTechStandardControllerType.PCB_FACTORY, () -> blockBody(gregtech.api.GregTechAPI.sBlockCasings8, 11),
            () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE, () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW),
        new Descriptor(GregTechStandardControllerType.PCB_BIO_CHAMBER, () -> blockBody(gregtech.api.GregTechAPI.sBlockCasings4, 1),
            () -> Textures.BlockIcons.OVERLAY_FRONT_PURIFICATION_PLANT, () -> Textures.BlockIcons.OVERLAY_FRONT_PURIFICATION_PLANT_GLOW),
        new Descriptor(GregTechStandardControllerType.PCB_COOLING_TOWER, () -> blockBody(gregtech.api.GregTechAPI.sBlockCasings8, 12),
            () -> Textures.BlockIcons.OVERLAY_FRONT_PURIFICATION_PLANT, () -> Textures.BlockIcons.OVERLAY_FRONT_PURIFICATION_PLANT_GLOW),
        new Descriptor(GregTechStandardControllerType.FLOTATION_CELL, () -> casingBody("FlotationCellCasings"),
            () -> TexturesGtBlock.oMCDFrothFlotationCell, () -> TexturesGtBlock.oMCDFrothFlotationCellGlow),
        new Descriptor(GregTechStandardControllerType.HIP_COMPRESSOR, () -> blockBody(gregtech.api.GregTechAPI.sBlockCasings10, 4),
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_COMPRESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_COMPRESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.BLACK_HOLE_COMPRESSOR, () -> blockBody(gregtech.api.GregTechAPI.sBlockCasings10, 11),
            () -> Textures.BlockIcons.OVERLAY_MULTI_BLACKHOLE, () -> Textures.BlockIcons.OVERLAY_MULTI_BLACKHOLE_GLOW),
        new Descriptor(GregTechStandardControllerType.PLASMA_FORGE, () -> Textures.BlockIcons.casingTexturePages[0][14],
            () -> Textures.BlockIcons.OVERLAY_DTPF_OFF, () -> Textures.BlockIcons.OVERLAY_DTPF_OFF_GLOW),
        new Descriptor(GregTechStandardControllerType.TT_CHEMICAL_ENGINE, () -> casingBody("StableTitaniumMachineCasing"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.TT_FUEL_REFINERY, () -> Textures.BlockIcons.getCasingTextureForId(179),
            () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE, () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW),
        new Descriptor(GregTechStandardControllerType.TT_NAQUADAH_REACTOR, () -> casingBody("NaquadahReactorCasing"),
            () -> Textures.BlockIcons.NAQUADAH_REACTOR_SOLID_FRONT, () -> Textures.BlockIcons.NAQUADAH_REACTOR_SOLID_FRONT_GLOW),
        new Descriptor(GregTechStandardControllerType.SPINMATRON, () -> blockBody(gregtech.api.GregTechAPI.sBlockCasings12, 9),
            () -> spinFront("TEXTURE_CONTROLLER"), () -> spinFront("TEXTURE_CONTROLLER_GLOW")),
        new Descriptor(GregTechStandardControllerType.DECAY_WAREHOUSE, () -> casingBody("RadiationProofMachineCasing"),
            () -> Textures.BlockIcons.DECAY_WAREHOUSE_BACKGROUND, () -> Textures.BlockIcons.VOID),
        new Descriptor(GregTechStandardControllerType.FLOTATION_CELL_LEGACY, 0, 0,
            () -> TexturesGtBlock.oMCDFrothFlotationCell, () -> TexturesGtBlock.oMCDFrothFlotationCellGlow, false, GeometryScope.STANDARD_CUBE,
            () -> Textures.BlockIcons.getCasingTextureForId(gregtech.api.enums.TAE.getIndexFromPage(2, 1))),
        new Descriptor(GregTechStandardControllerType.QUANTUM_FORCE_TRANSFORMER, 0, 0,
            () -> TexturesGtBlock.oMCAQFT, () -> TexturesGtBlock.oMCAQFTGlow, true, GeometryScope.QUANTUM_FORCE_BODY,
            () -> Textures.BlockIcons.getCasingTextureForId(gregtech.api.enums.TAE.getIndexFromPage(0, 10))),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_PLANT,
            () -> Textures.BlockIcons.getCasingTextureForId(gregtech.api.util.GTUtility.getCasingTextureIndex(gregtech.api.GregTechAPI.sBlockCasings9, 4)),
            () -> Textures.BlockIcons.OVERLAY_FRONT_PURIFICATION_PLANT, () -> Textures.BlockIcons.OVERLAY_FRONT_PURIFICATION_PLANT_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_CLARIFIER,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_CLARIFIER, "CASING_TEXTURE_INDEX"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER, () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_OZONATION,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_OZONATION, "MAIN_CASING_INDEX"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_FLOCCULATION,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_FLOCCULATION, "MAIN_CASING_INDEX"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_PH_ADJUSTMENT,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_PH_ADJUSTMENT, "CASING_INDEX_MIDDLE"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_PLASMA_HEATER,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_PLASMA_HEATER, "CASING_INDEX_HEATER"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_UV_TREATMENT,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_UV_TREATMENT, "CASING_INDEX_MAIN"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_DEGASSER,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_DEGASSER, "CASING_INDEX_MAIN"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.PURIFICATION_BARYONIC,
            () -> purificationBody(GregTechStandardControllerType.PURIFICATION_BARYONIC, "CASING_INDEX_MAIN"),
            () -> Textures.BlockIcons.OVERLAY_FRONT_WATER_T8, () -> Textures.BlockIcons.OVERLAY_FRONT_WATER_T8_GLOW),
        new Descriptor(GregTechStandardControllerType.PLASMA_MIXER, 0, 12,
            () -> Textures.BlockIcons.OVERLAY_DTPF_OFF, () -> null, false),
        new Descriptor(GregTechStandardControllerType.RESEARCH_COMPLETER, 1, 56,
            () -> Textures.BlockIcons.OVERLAY_FRONT_RESEARCH_COMPLETER, () -> Textures.BlockIcons.OVERLAY_FRONT_RESEARCH_COMPLETER_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_SPLITTER, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_SPLITTER, () -> Textures.BlockIcons.OVERLAY_FRONT_SPLITTER_GLOW),
        // Solar未成型mTier0合法；只读原型机壳getter返回49，不把ProcessingLogic内部并行当公开容量。
        new Descriptor(GregTechStandardControllerType.SOLAR_FACTORY, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_SOLAR_FACTORY_INACTIVE, () -> Textures.BlockIcons.OVERLAY_FRONT_SOLAR_FACTORY_INACTIVE_GLOW),
        new Descriptor(GregTechStandardControllerType.AIR_FILTER1, 0, 57,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.AIR_FILTER2, 0, 59,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.AIR_FILTER3, 0, 60,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.BEAM_MIRROR, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_BEAM_MIRROR, () -> null, false, GeometryScope.STANDARD_CUBE,
            GregTechStandardControllerTextures::shieldedAcceleratorBody),
        new Descriptor(GregTechStandardControllerType.BEAM_SPLITTER, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_BEAM_SPLITTER, () -> null, false, GeometryScope.STANDARD_CUBE,
            GregTechStandardControllerTextures::shieldedAcceleratorBody),
        new Descriptor(GregTechStandardControllerType.MODERN_XL_TURBINE_STEAM, 0, 0,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.MODERN_XL_BODY),
        new Descriptor(GregTechStandardControllerType.MODERN_XL_TURBINE_HP_STEAM, 0, 0,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.MODERN_XL_BODY),
        new Descriptor(GregTechStandardControllerType.MODERN_XL_TURBINE_SC_STEAM, 0, 0,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.MODERN_XL_BODY),
        new Descriptor(GregTechStandardControllerType.MODERN_XL_TURBINE_GAS, 0, 0,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.MODERN_XL_BODY),
        new Descriptor(GregTechStandardControllerType.MODERN_XL_TURBINE_PLASMA, 0, 0,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.MODERN_XL_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_STEAM_LEGACY, 0, 57,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_GAS_LEGACY, 0, 58,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_HP_STEAM_LEGACY, 0, 59,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_PLASMA_LEGACY, 0, 60,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_STEAM, 0, 57,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_HP_STEAM, 0, 59,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_SC_STEAM, 0, 0,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_GAS, 0, 58,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.TURBINE_PLASMA, 0, 60,
            () -> Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5,
            () -> null, false, GeometryScope.TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.XL_TURBINE_STEAM, 0, 57,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.XL_TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.XL_TURBINE_HP_STEAM, 0, 59,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.XL_TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.XL_TURBINE_GAS, 0, 58,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.XL_TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.XL_TURBINE_PLASMA, 0, 60,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.XL_TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.XL_TURBINE_SC_STEAM, 0, 1538,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced_Glow, true, GeometryScope.XL_TURBINE_BODY),
        new Descriptor(GregTechStandardControllerType.CHEMICAL, 1, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.IMPLOSION, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.CRACKER, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER, () -> Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER_GLOW),
        new Descriptor(GregTechStandardControllerType.BLAST, 0, 11,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE, () -> Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_GLOW),
        new Descriptor(GregTechStandardControllerType.PYROLYSE, 8, 66,
            () -> Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN, () -> Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN_GLOW),
        new Descriptor(GregTechStandardControllerType.DISTILLATION, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER, () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_GLOW),
        new Descriptor(GregTechStandardControllerType.CRYOGENIC, 0, 106,
            () -> TexturesGtBlock.oMCAIndustrialVacuumFreezer, () -> TexturesGtBlock.oMCAIndustrialVacuumFreezerGlow),
        new Descriptor(GregTechStandardControllerType.MEGA_CHEMICAL, 1, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_CHEMICAL_REACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_CHEMICAL_REACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.MOLECULAR, 0, 113,
            () -> TexturesGtBlock.oMCAIndustrialMolecularTransformer, () -> TexturesGtBlock.oMCAIndustrialMolecularTransformerGlow),
        new Descriptor(GregTechStandardControllerType.MOLECULAR_LEGACY, 0, 113,
            () -> TexturesGtBlock.oMCAIndustrialMolecularTransformer, () -> TexturesGtBlock.oMCAIndustrialMolecularTransformerGlow),
        new Descriptor(GregTechStandardControllerType.BOILER_BRONZE_LEGACY, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_STEEL_LEGACY, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_TITANIUM_LEGACY, 0, 50,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_TUNGSTEN_STEEL_LEGACY, 0, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_BRONZE, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_STEEL, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_TITANIUM, 0, 50,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.BOILER_TUNGSTEN_STEEL, 0, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER, () -> Textures.BlockIcons.OVERLAY_FRONT_LARGE_BOILER_GLOW),
        new Descriptor(GregTechStandardControllerType.THERMAL, 0, 65,
            () -> TexturesGtBlock.oMCAThermalBoiler, () -> TexturesGtBlock.oMCAThermalBoilerGlow),
        new Descriptor(GregTechStandardControllerType.PYROLYSE_LEGACY, 8, 66,
            () -> Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN, () -> Textures.BlockIcons.OVERLAY_FRONT_PYROLYSE_OVEN_GLOW, false),
        new Descriptor(GregTechStandardControllerType.ASSEMBLY_LINE, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE, () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW),
        new Descriptor(GregTechStandardControllerType.TREE_FARM, 0, 95,
            () -> TexturesGtBlock.oMCATreeFarm, () -> TexturesGtBlock.oMCATreeFarmGlow),
        new Descriptor(GregTechStandardControllerType.ALGAE_POND, 16, 95,
            () -> TexturesGtBlock.oMCDAlgaePondBase, () -> TexturesGtBlock.oMCDAlgaePondBaseGlow),
        new Descriptor(GregTechStandardControllerType.MEGA_CRACKER, 16, 117,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_OIL_CRACKER, () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_OIL_CRACKER_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_ELECTROLYZER, 0, 69,
            () -> TexturesGtBlock.oMCDIndustrialElectrolyzer, () -> TexturesGtBlock.oMCDIndustrialElectrolyzerGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_SIFTER, 0, 85,
            () -> TexturesGtBlock.oMCDIndustrialSifter, () -> TexturesGtBlock.oMCDIndustrialSifterGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_MIXER, 16, 93,
            () -> TexturesGtBlock.oMCDIndustrialMixer, () -> TexturesGtBlock.oMCDIndustrialMixerGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_WIREMILL, 0, 70,
            () -> TexturesGtBlock.oMCDIndustrialWireMill, () -> TexturesGtBlock.oMCDIndustrialWireMillGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_BENDER, 0, 50,
            () -> TexturesGtBlock.oMCDIndustrialPlatePress, () -> TexturesGtBlock.oMCDIndustrialPlatePressGlow),
        // blockCasings2Misc/meta4单独沿TAE.registerTexture(3,2)注册，不能按普通meta循环推算。
        new Descriptor(GregTechStandardControllerType.ORE_WASHING, 0, 114,
            () -> TexturesGtBlock.oMCDIndustrialWashPlant, () -> TexturesGtBlock.oMCDIndustrialWashPlantGlow),
        new Descriptor(GregTechStandardControllerType.AMAZON_DEPOT, 0, 105,
            () -> TexturesGtBlock.oMCAAmazonPackager, () -> TexturesGtBlock.oMCAAmazonPackagerGlow),
        new Descriptor(GregTechStandardControllerType.ELECTROMAGNETIC_SEPARATOR, 16, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_EMS, () -> Textures.BlockIcons.OVERLAY_FRONT_EMS_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_EXTRUDER, 16, 118,
            () -> TexturesGtBlock.oMCDIndustrialExtruder, () -> TexturesGtBlock.oMCDIndustrialExtruderGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_BREWERY, 16, 63,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_BREWERY, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_BREWERY_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_FORMING_PRESS, 0, 50,
            () -> TexturesGtBlock.oMCDIndustrialPlatePress, () -> TexturesGtBlock.oMCDIndustrialPlatePressGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_CHEMICAL_BATH, 0, 114,
            () -> TexturesGtBlock.oMCDIndustrialWashPlant, () -> TexturesGtBlock.oMCDIndustrialWashPlantGlow),
        new Descriptor(GregTechStandardControllerType.FLUID_SHAPER, 16, 61,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER_GLOW),
        new Descriptor(GregTechStandardControllerType.MULTI_CANNER, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_ROCK_BREAKER, 0, 80,
            () -> TexturesGtBlock.oMCAIndustrialRockBreaker, () -> TexturesGtBlock.oMCAIndustrialRockBreakerGlow),
        new Descriptor(GregTechStandardControllerType.ADVANCED_IMPLOSION, 0, 48,
            () -> TexturesGtBlock.oMCAAdvancedImplosion, () -> TexturesGtBlock.oMCAAdvancedImplosionGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_FISHING_POND, 0, 96,
            () -> Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER, () -> Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_COMPRESSOR, 16, 52,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_COMPRESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_COMPRESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_CUTTING, 0, 93,
            () -> TexturesGtBlock.oMCDIndustrialCuttingMachine, () -> TexturesGtBlock.oMCDIndustrialCuttingMachineGlow,
            true, GeometryScope.CONTROLLER_BODY_WITH_RUNTIME_PARTS),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_CHISEL, 0, 90,
            () -> TexturesGtBlock.oMCAIndustrialChisel, () -> TexturesGtBlock.oMCAIndustrialChiselGlow),
        new Descriptor(GregTechStandardControllerType.MASS_SOLIDIFIER, 16, 61,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MASS_SOLIDIFIER, () -> Textures.BlockIcons.OVERLAY_FRONT_MASS_SOLIDIFIER_GLOW),
        new Descriptor(GregTechStandardControllerType.ELECTRIC_IMPLOSION, 1, 90,
            () -> Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_IMPLOSION_COMPRESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.MULTI_FURNACE, 0, 11,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_SMELTER, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_SMELTER_GLOW),
        new Descriptor(GregTechStandardControllerType.LATEX, 1, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_LATEX, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_LATEX_GLOW),
        // 目标为正常新装控制器；纳米锻炉结构等级由原生扫描重建，不恢复运行中的高阶动画结构。
        new Descriptor(GregTechStandardControllerType.NANO_FORGE, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE, () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW),
        new Descriptor(GregTechStandardControllerType.LASER_ENGRAVER, 0, 0,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ENGRAVER, () -> Textures.BlockIcons.OVERLAY_FRONT_ENGRAVER_GLOW),
        new Descriptor(GregTechStandardControllerType.LARGE_FLUID_EXTRACTOR, 0, 48,
            () -> TexturesGtBlock.oMCALargeFluidExtractor, () -> TexturesGtBlock.oMCALargeFluidExtractorGlow),
        new Descriptor(GregTechStandardControllerType.MULTI_LATHE, 0, 16,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_LATHE, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_LATHE_GLOW),
        new Descriptor(GregTechStandardControllerType.MULTI_AUTOCLAVE, 16, 51,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_AUTOCLAVE, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_AUTOCLAVE_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_EXTRACTOR, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_INDUSTRIAL_EXTRACTOR, () -> Textures.BlockIcons.OVERLAY_FRONT_INDUSTRIAL_EXTRACTOR_GLOW),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_FORGE_HAMMER, 1, 43,
            () -> TexturesGtBlock.oMCAIndustrialForgeHammer, () -> TexturesGtBlock.oMCAIndustrialForgeHammerGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_THERMAL_CENTRIFUGE, 0, 80,
            () -> TexturesGtBlock.oMCDIndustrialThermalCentrifuge, () -> TexturesGtBlock.oMCDIndustrialThermalCentrifugeGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_COKE_OVEN, 0, 65,
            () -> TexturesGtBlock.oMCACokeOven, () -> TexturesGtBlock.oMCACokeOvenGlow),
        new Descriptor(GregTechStandardControllerType.INDUSTRIAL_CENTRIFUGE, 0, 64,
            () -> Textures.BlockIcons.LARGETURBINE_NEW5, () -> null),
        // 旧离心机观察停机时的中心，原生3×3票据归实际机器生命周期。
        new Descriptor(GregTechStandardControllerType.GTPP_CENTRIFUGE_LEGACY, 0, 64,
            () -> Textures.BlockIcons.LARGETURBINE_NEW5, () -> null),
        new Descriptor(GregTechStandardControllerType.MEGA_ALLOY_BLAST, 0, 79,
            () -> TexturesGtBlock.oMCAMegaAlloyBlastSmelter, () -> TexturesGtBlock.oMCAMegaAlloyBlastSmelterGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_FLUID_HEATER, 0, 65,
            () -> TexturesGtBlock.oMCAFluidHeater, () -> TexturesGtBlock.oMCAFluidHeaterGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_SOLAR_TOWER, 0, 76,
            () -> TexturesGtBlock.oMCDSolarTower, () -> null, false, GeometryScope.SOLAR_WORLD_ENDS),
        new Descriptor(GregTechStandardControllerType.HEAT_EXCHANGER, 0, 50,
            () -> Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER, () -> Textures.BlockIcons.OVERLAY_FRONT_HEAT_EXCHANGER_GLOW),
        // 硫化床叶getTexture会访问carrier；新装直接表达已核静态底材与前脸。
        new Descriptor(GregTechStandardControllerType.GTPP_NUCLEAR_REACTOR, 0, 76,
            () -> Textures.BlockIcons.OVERLAY_FRONT_NUCLEAR_REACTOR, () -> null, false),
        new Descriptor(GregTechStandardControllerType.GTPP_ARC_FURNACE_LEGACY, 0, 115,
            () -> TexturesGtBlock.oMCDIndustrialArcFurnace, () -> TexturesGtBlock.oMCDIndustrialArcFurnaceGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ROCKET_ENGINE, 0, 123,
            () -> TexturesGtBlock.oMCALargeRocketEngine, () -> TexturesGtBlock.oMCALargeRocketEngineGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_CHEMICAL_PLANT, 0, 10,
            () -> TexturesGtBlock.oMCAChemicalPlant, () -> TexturesGtBlock.oMCAChemicalPlantGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ADVANCED_HEAT_EXCHANGER, 0, 92,
            () -> TexturesGtBlock.oMCAAdvancedHeatExchanger, () -> TexturesGtBlock.oMCAAdvancedHeatExchangerGlow),
        driller(GregTechStandardControllerType.OIL_DRILL1, true),
        driller(GregTechStandardControllerType.OIL_DRILL2, true),
        driller(GregTechStandardControllerType.OIL_DRILL3, true),
        driller(GregTechStandardControllerType.OIL_DRILL4, true),
        driller(GregTechStandardControllerType.OIL_DRILL_INFINITE_LEGACY, true),
        driller(GregTechStandardControllerType.ORE_DRILL1, false),
        driller(GregTechStandardControllerType.ORE_DRILL2, false),
        driller(GregTechStandardControllerType.ORE_DRILL3, false),
        driller(GregTechStandardControllerType.ORE_DRILL4, false),
        driller(GregTechStandardControllerType.BACKFILLER1, false),
        driller(GregTechStandardControllerType.BACKFILLER2, false),
        // Nano九叶共用动态白色本体，idle正面只叠所属基础图标与glow。
        new Descriptor(GregTechStandardControllerType.NANO_ASSEMBLY_MATRIX, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_MATRIX, () -> Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_MATRIX_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_PART_PROCESSOR, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_PART_PROCESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_PART_PROCESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_ETCHING_ARRAY, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ETCHING_ARRAY, () -> Textures.BlockIcons.OVERLAY_FRONT_ETCHING_ARRAY_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_CUTTING_CHAMBER, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER, () -> Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_WIRE_TRACER, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_WIRE_TRACER, () -> Textures.BlockIcons.OVERLAY_FRONT_WIRE_TRACER_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_SUPERCONDUCTOR_SPLITTER, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_SUPERCONDUCTOR_SPLITTER, () -> Textures.BlockIcons.OVERLAY_FRONT_SUPERCONDUCTOR_SPLITTER_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_OPTICAL_ORGANIZER, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_OPTICAL_ORGANIZER, () -> Textures.BlockIcons.OVERLAY_FRONT_OPTICAL_ORGANIZER_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_ENCASEMENT_WRAPPER, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_ENCASEMENT_WRAPPER, () -> Textures.BlockIcons.OVERLAY_FRONT_ENCASEMENT_WRAPPER_GLOW),
        new Descriptor(GregTechStandardControllerType.NANO_BIOLOGICAL_COORDINATION, GregTechStandardControllerTextures::nanoBody,
            () -> Textures.BlockIcons.OVERLAY_FRONT_BIOLOGICAL_COORDINATION, () -> Textures.BlockIcons.OVERLAY_FRONT_BIOLOGICAL_COORDINATION_GLOW),
        // 粉碎机新装structureTier=0取钛壳，二级结构外观由现场扫描决定。
        new Descriptor(GregTechStandardControllerType.GTPP_MACERATOR_LEGACY, 0, 50,
            () -> TexturesGtBlock.Overlay_MatterFab, () -> TexturesGtBlock.Overlay_MatterFab_Glow),
        new Descriptor(GregTechStandardControllerType.FUSION_MK1,
            () -> gregtech.api.render.TextureFactory.of(Textures.BlockIcons.MACHINE_CASING_FUSION_GLASS),
            () -> Textures.BlockIcons.OVERLAY_FUSION1, () -> Textures.BlockIcons.OVERLAY_FUSION1_GLOW),
        new Descriptor(GregTechStandardControllerType.FUSION_MK2,
            () -> gregtech.api.render.TextureFactory.of(Textures.BlockIcons.MACHINE_CASING_FUSION_GLASS),
            () -> Textures.BlockIcons.OVERLAY_FUSION2, () -> Textures.BlockIcons.OVERLAY_FUSION2_GLOW),
        new Descriptor(GregTechStandardControllerType.FUSION_MK3,
            () -> gregtech.api.render.TextureFactory.of(Textures.BlockIcons.MACHINE_CASING_FUSION_GLASS),
            () -> Textures.BlockIcons.OVERLAY_FUSION3, () -> Textures.BlockIcons.OVERLAY_FUSION3_GLOW),
        new Descriptor(GregTechStandardControllerType.FUSION_MK4,
            () -> gregtech.api.render.TextureFactory.of(Textures.BlockIcons.MACHINE_CASING_FUSION_GLASS),
            () -> TexturesGtBlock.Casing_Machine_Screen_1, () -> null),
        new Descriptor(GregTechStandardControllerType.FUSION_MK5,
            () -> gregtech.api.render.TextureFactory.of(Textures.BlockIcons.MACHINE_CASING_FUSION_GLASS),
            () -> TexturesGtBlock.Casing_Machine_Screen_1, () -> null),
        // Cyclotron的inactive getter依赖carrier.isActive；直接消费已核图标，避免调用裸原型。
        new Descriptor(GregTechStandardControllerType.GTPP_CYCLOTRON, 0, 44,
            () -> TexturesGtBlock.Overlay_MatterFab_Animated, () -> TexturesGtBlock.Overlay_MatterFab_Animated_Glow),
        new Descriptor(GregTechStandardControllerType.GTPP_TREE_FARM_LEGACY, 0, 95,
            () -> TexturesGtBlock.oMCATreeFarm, () -> null),
        // IsaMill的九格覆盖票由客户端生命周期维护，蓝图自有网格只表达控制器本体。
        new Descriptor(GregTechStandardControllerType.GTPP_ISA_MILL, 0, 66,
            GregTechStandardControllerTextures::isaMillFront, () -> null),
        new Descriptor(GregTechStandardControllerType.NEUTRONIUM_COMPRESSOR, 16, 54,
            () -> Textures.BlockIcons.OVERLAY_MULTI_NEUTRONIUM, () -> Textures.BlockIcons.OVERLAY_MULTI_NEUTRONIUM_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_REFINERY, 0, 82,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_SMELTER, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_SMELTER_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_ELEMENTAL_DUPLICATOR, 0, 67,
            () -> TexturesGtBlock.oMCAElementalDuplicator, () -> TexturesGtBlock.oMCAElementalDuplicatorGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ALLOY_SMELTER, 0, 97,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_SMELTER, () -> Textures.BlockIcons.OVERLAY_FRONT_MULTI_SMELTER_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_ALLOY_BLAST, 0, 79,
            () -> TexturesGtBlock.oMCDAlloyBlastSmelter, () -> TexturesGtBlock.oMCDAlloyBlastSmelterGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ELECTROLYZER_LEGACY, 0, 69,
            () -> TexturesGtBlock.oMCDIndustrialElectrolyzer, () -> TexturesGtBlock.oMCDIndustrialElectrolyzerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_SIFTER_LEGACY, 0, 85,
            () -> TexturesGtBlock.oMCDIndustrialSifter, () -> TexturesGtBlock.oMCDIndustrialSifterGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_EXTRUDER_LEGACY, 0, 97,
            () -> TexturesGtBlock.oMCDIndustrialExtruder, () -> TexturesGtBlock.oMCDIndustrialExtruderGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_CUTTER_LEGACY, 0, 93,
            () -> TexturesGtBlock.oMCDIndustrialCuttingMachine, () -> TexturesGtBlock.oMCDIndustrialCuttingMachineGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_THERMAL_CENTRIFUGE_LEGACY, 0, 80,
            () -> TexturesGtBlock.oMCDIndustrialThermalCentrifuge, () -> TexturesGtBlock.oMCDIndustrialThermalCentrifugeGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ROCK_BREAKER_LEGACY, 0, 80,
            () -> TexturesGtBlock.oMCAIndustrialRockBreaker, () -> TexturesGtBlock.oMCAIndustrialRockBreakerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_FORGE_HAMMER_LEGACY, 0, 91,
            () -> TexturesGtBlock.oMCAIndustrialForgeHammer, () -> TexturesGtBlock.oMCAIndustrialForgeHammerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_COKE_OVEN_LEGACY, 0, 65,
            () -> TexturesGtBlock.oMCACokeOven, () -> TexturesGtBlock.oMCACokeOvenGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_WIREMILL_LEGACY, 0, 70,
            () -> TexturesGtBlock.oMCDIndustrialWireMill, () -> TexturesGtBlock.oMCDIndustrialWireMillGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_MIXER_LEGACY, 0, 98,
            () -> TexturesGtBlock.oMCDIndustrialMixer, () -> TexturesGtBlock.oMCDIndustrialMixerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_PLATE_PRESS_LEGACY, 0, 50,
            () -> TexturesGtBlock.oMCDIndustrialPlatePress, () -> TexturesGtBlock.oMCDIndustrialPlatePressGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_PACKAGER_LEGACY, 0, 105,
            () -> TexturesGtBlock.oMCAAmazonPackager, () -> TexturesGtBlock.oMCAAmazonPackagerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_FREEZER_LEGACY, 0, 106,
            () -> TexturesGtBlock.oMCAIndustrialVacuumFreezer, () -> TexturesGtBlock.oMCAIndustrialVacuumFreezerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ADVANCED_IMPLOSION_LEGACY, 0, 48,
            () -> TexturesGtBlock.oMCAAdvancedImplosion, () -> TexturesGtBlock.oMCAAdvancedImplosionGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_AUTO_CRAFTER, 0, 74,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DISASSEMBLER, () -> Textures.BlockIcons.OVERLAY_FRONT_DISASSEMBLER_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_NUCLEAR_SALT, 0, 74,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DISASSEMBLER, () -> Textures.BlockIcons.OVERLAY_FRONT_DISASSEMBLER_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_ADVANCED_EBF, 0, 107,
            () -> TexturesGtBlock.oMCAAdvancedEBF, () -> TexturesGtBlock.oMCAAdvancedEBFGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_DEHYDRATOR, 0, 122,
            () -> TexturesGtBlock.oMCAIndustrialDehydrator, () -> TexturesGtBlock.oMCAIndustrialDehydratorGlow),
        new Descriptor(GregTechStandardControllerType.DIESEL_ENGINE_LEGACY, 0, 50,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW, false),
        new Descriptor(GregTechStandardControllerType.EXTREME_DIESEL_ENGINE_LEGACY, 0, 60,
            () -> Textures.BlockIcons.OVERLAY_FRONT_EXTREME_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_EXTREME_DIESEL_ENGINE_GLOW, false),
        new Descriptor(GregTechStandardControllerType.LARGE_COMBUSTION_ENGINE, 0, 50,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.EXTREME_COMBUSTION_ENGINE, 0, 48,
            () -> Textures.BlockIcons.OVERLAY_FRONT_EXTREME_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_EXTREME_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_SEMIFLUID_GENERATOR, 0, 50,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE, () -> Textures.BlockIcons.OVERLAY_FRONT_DIESEL_ENGINE_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_ALGAE_POND_LEGACY, 0, 95,
            () -> TexturesGtBlock.oMCDAlgaePondBase, () -> TexturesGtBlock.oMCDAlgaePondBaseGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_ADVANCED_DISTILLATION, 0, 49,
            () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER, () -> Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_MASS_FABRICATOR, 0, 73,
            () -> TexturesGtBlock.Overlay_MatterFab_Animated, () -> TexturesGtBlock.Overlay_MatterFab_Animated_Glow),
        new Descriptor(GregTechStandardControllerType.GTPP_SPARGE_TOWER, 0, 68,
            () -> TexturesGtBlock.oMCASpargeTower, () -> TexturesGtBlock.oMCASpargeTowerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_WASH_PLANT_LEGACY, 0, 114,
            () -> TexturesGtBlock.oMCDIndustrialWashPlant, () -> TexturesGtBlock.oMCDIndustrialWashPlantGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_FISHING_POND_LEGACY, 0, 96,
            () -> Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER, () -> Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_GLOW),
        new Descriptor(GregTechStandardControllerType.GTPP_THERMAL_BOILER_LEGACY, 0, 65,
            () -> TexturesGtBlock.oMCAThermalBoiler, () -> TexturesGtBlock.oMCAThermalBoilerGlow),
        new Descriptor(GregTechStandardControllerType.GTPP_CHISEL_LEGACY, 0, 90,
            () -> TexturesGtBlock.oMCAIndustrialChisel, () -> TexturesGtBlock.oMCAIndustrialChiselGlow),
        // 水泵覆盖Steam父的getCurrentCasing，真实原型返回木壳；钢框架不改变控制器底纹。
        new Descriptor(GregTechStandardControllerType.STEAM_WATER_PUMP, 16, 18,
            () -> Textures.BlockIcons.OVERLAY_FRONT_WATER_PUMP, () -> Textures.BlockIcons.OVERLAY_FRONT_WATER_PUMP_GLOW),
        // 新建蒸汽加工机按原型显示铜壳；源tier结构缓存不参与正式蓝图配置或新装外观。
        new Descriptor(GregTechStandardControllerType.STEAM_WASHER, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_WASHER, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_WASHER_GLOW),
        // Mixer生产inactive图标名为CENTRIFUGE；按实际getInactiveOverlay规格消费。
        new Descriptor(GregTechStandardControllerType.STEAM_MIXER, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_CENTRIFUGE, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_CENTRIFUGE_GLOW),
        new Descriptor(GregTechStandardControllerType.STEAM_MACERATOR, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_TOP_STEAM_MACERATOR, () -> Textures.BlockIcons.OVERLAY_TOP_STEAM_MACERATOR_GLOW),
        new Descriptor(GregTechStandardControllerType.STEAM_COMPRESSOR, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_COMPRESSOR, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_COMPRESSOR_GLOW),
        new Descriptor(GregTechStandardControllerType.STEAM_CENTRIFUGE, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_CENTRIFUGE, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_CENTRIFUGE_GLOW),
        new Descriptor(GregTechStandardControllerType.STEAM_FORGE_HAMMER, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_FORGE_HAMMER, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_FORGE_HAMMER_GLOW),
        // 本体预览只画新装默认铜壳；形成态高压钢壳由原生结构重扫，tierMachineCasing缓存不迁移。
        new Descriptor(GregTechStandardControllerType.STEAM_FURNACE, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_FURNACE_MULTI, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_FURNACE_MULTI_GLOW),
        new Descriptor(GregTechStandardControllerType.STEAM_ALLOY_SMELTER, 0, 10,
            () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_ALLOY_SMELTER_MULTI, () -> Textures.BlockIcons.OVERLAY_FRONT_STEAM_ALLOY_SMELTER_MULTI_GLOW),
        new Descriptor(GregTechStandardControllerType.MEGA_DISTILLATION_TOWER, 16, 117,
            () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_DISTILLATION_TOWER, () -> Textures.BlockIcons.OVERLAY_FRONT_MEGA_DISTILLATION_TOWER_GLOW),
        new Descriptor(GregTechStandardControllerType.ENDOTHERMIC_FRIDGE, 16, 116,
            () -> Textures.BlockIcons.OVERLAY_FRONT_FRIDGE, () -> Textures.BlockIcons.OVERLAY_FRONT_FRIDGE_GLOW),
        new Descriptor(GregTechStandardControllerType.EXOTHERMIC_HEARTH, 16, 115,
            () -> Textures.BlockIcons.OVERLAY_FRONT_HEARTH, () -> Textures.BlockIcons.OVERLAY_FRONT_HEARTH_GLOW),
        // 熵处理器新装为Thaumium背景；来源casingTier仍是结构/外观缓存，不提升为玩家配置。
        new Descriptor(GregTechStandardControllerType.ENTROPIC_PROCESSOR, 16, 90,
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> null));

    private static Map<GregTechStandardControllerType, Descriptor> index(Descriptor... descriptors) {
        Map<GregTechStandardControllerType, Descriptor> index = new IdentityHashMap<>(descriptors.length);
        for (Descriptor descriptor : descriptors) {
            if (index.put(descriptor.type, descriptor) != null)
                throw new IllegalStateException("重复控制器外观：" + descriptor.type.type);
        }
        return index;
    }

    private static Descriptor driller(GregTechStandardControllerType type, boolean oil) {
        // 底材沿已构造原型的Driller只读getter；油钻三型保留原生动态机壳注册号。
        return new Descriptor(type, 0, 0, oil ? () -> Textures.BlockIcons.OVERLAY_FRONT_OIL_DRILL : () -> Textures.BlockIcons.OVERLAY_FRONT_ORE_DRILL,
            oil ? () -> Textures.BlockIcons.OVERLAY_FRONT_OIL_DRILL_GLOW : () -> Textures.BlockIcons.OVERLAY_FRONT_ORE_DRILL_GLOW,
            true, GeometryScope.DRILLER_BODY);
    }
    /** LHC的底材是叶静态注册号；冷态前脸不随两种处理策略变化。 */
    private static Object colliderBody() {
        try {
            Class<?> owner = Class.forName(GregTechStandardControllerType.BEAM_COLLIDER.type, false, GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = owner.getDeclaredField("ColliderCasingTextureID");
            int flags = field.getModifiers();
            if (field.getType() != int.class || !java.lang.reflect.Modifier.isPrivate(flags)
                || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags)) throw gap("LHC静态机壳声明变化");
            field.setAccessible(true);
            int id = field.getInt(null);
            Object body = id < 0 ? null : Textures.BlockIcons.getCasingTextureForId(id);
            if (body == null) throw gap("LHC机壳底纹缺席");
            return body;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("LHC所属静态机壳不可用", unavailable);
        }
    }
    private static Object blockBody(net.minecraft.block.Block block, int meta) {
        return Textures.BlockIcons.getCasingTextureForId(gregtech.api.util.GTUtility.getCasingTextureIndex(block, meta));
    }
    /** 精确已注册Casings枚举只读底材，避免lazy getter改写运行缓存。 */
    private static Object casingBody(String name) {
        try {
            Class<?> owner = Class.forName("gregtech.api.casing.Casings", false, GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = owner.getDeclaredField(name);
            int flags = field.getModifiers();
            if (field.getType() != owner || !java.lang.reflect.Modifier.isPublic(flags)
                || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags)) throw gap("静态机壳声明变化：" + name);
            Object casing = field.get(null);
            int id = ABI.immutableField(owner, "textureId", owner.getName(), int.class).getInt(casing);
            if (id < 0) throw gap("静态机壳纹理号未注册：" + name);
            Object body = Textures.BlockIcons.getCasingTextureForId(id);
            if (body == null) throw gap("静态机壳底纹缺席：" + name);
            return body;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("所属静态机壳不可用：" + name, unavailable);
        }
    }
    private static IIconContainer spinFront(String name) {
        try {
            Class<?> owner = Class.forName(GregTechStandardControllerType.SPINMATRON.type, false, GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = owner.getDeclaredField(name);
            int flags = field.getModifiers();
            if (field.getType() != IIconContainer.class || !java.lang.reflect.Modifier.isPrivate(flags)
                || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags)) throw gap("Spin静态图标声明变化");
            field.setAccessible(true);
            Object icon = field.get(null);
            if (!(icon instanceof IIconContainer)) throw gap("Spin静态图标缺席");
            return (IIconContainer) icon;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("Spin所属静态图标不可用", unavailable);
        }
    }

    /** 净水每叶机壳getter仅引用该私有静态常量；只读注册号，纹理交自有网格表达。 */
    private static Object purificationBody(GregTechStandardControllerType type, String name) {
        try {
            Class<?> owner = Class.forName(type.type, false, GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = owner.getDeclaredField(name);
            int flags = field.getModifiers();
            if (field.getDeclaringClass() != owner || field.getType() != int.class || !java.lang.reflect.Modifier.isPrivate(flags)
                || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags))
                throw gap("净水本体纹理号声明变化");
            field.setAccessible(true);
            int index = field.getInt(null);
            if (index < 0) throw gap("净水本体纹理号未注册");
            Object body = Textures.BlockIcons.getCasingTextureForId(index);
            if (body == null) throw gap("净水本体纹理缺席");
            return body;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("净水所属本体纹理不可用", unavailable);
        }
    }

    /** Complex运行时注册的本体纹理号；避免把开发闭包之外的Casings父接口带入静态链接。 */
    private static Object nanoBody() {
        try {
            Class<?> owner = Class.forName("gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyComplex", false,
                GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = owner.getField("CASING_INDEX_WHITE");
            int flags = field.getModifiers();
            if (field.getDeclaringClass() != owner || field.getType() != int.class
                || !java.lang.reflect.Modifier.isPublic(flags) || !java.lang.reflect.Modifier.isStatic(flags)
                || !java.lang.reflect.Modifier.isFinal(flags)) throw gap("Nano本体纹理号声明变化");
            int index = field.getInt(null);
            if (index < 0) throw gap("Nano本体纹理号未注册");
            Object body = Textures.BlockIcons.getCasingTextureForId(index);
            if (body == null) throw gap("Nano本体纹理缺席");
            return body;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("Nano所属本体纹理不可用", unavailable);
        }
    }
    /** 束流两台原生getTexture直接引用此静态机壳；只读枚举纹理号，交自有网格解释。 */
    private static Object shieldedAcceleratorBody() {
        try {
            Class<?> casings = Class.forName("gregtech.api.casing.Casings", false, GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = casings.getField("ShieldedAcceleratorCasing");
            int flags = field.getModifiers();
            if (field.getDeclaringClass() != casings || field.getType() != casings || !java.lang.reflect.Modifier.isPublic(flags)
                || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags))
                throw gap("束流静态机壳声明变化");
            Object casing = field.get(null);
            if (casing == null) throw gap("束流静态机壳缺席");
            int textureId = ABI.immutableField(casings, "textureId", casings.getName(), int.class).getInt(casing);
            if (textureId < 0) throw gap("束流机壳纹理号未注册");
            Object body = Textures.BlockIcons.getCasingTextureForId(textureId);
            if (body == null) throw gap("束流机壳底纹缺席");
            return body;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("束流机壳材质不可用", unavailable);
        }
    }

    /** 复用叶类已注册的静态图标；不另建CustomIcon或调用覆盖层/renderer。 */
    private static IIconContainer isaMillFront() {
        try {
            Class<?> owner = Class.forName(GregTechStandardControllerType.GTPP_ISA_MILL.type, false, GregTechStandardControllerTextures.class.getClassLoader());
            java.lang.reflect.Field field = owner.getDeclaredField("frontFace");
            int flags = field.getModifiers();
            if (field.getType() != IIconContainer.class || !java.lang.reflect.Modifier.isPrivate(flags)
                || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags))
                throw gap("IsaMill所属静态图标声明变化");
            field.setAccessible(true);
            Object icon = field.get(null);
            if (!(icon instanceof IIconContainer)) throw gap("IsaMill所属静态图标缺席");
            return (IIconContainer) icon;
        } catch (ReflectiveOperationException | SecurityException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("IsaMill所属静态图标不可用", unavailable);
        }
    }
    boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition != null && definition.id == GregTechStandardControllerType.POWER_SUBSTATION.id || find(definition) != null;
    }
    IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (definition != null && definition.id == GregTechStandardControllerType.POWER_SUBSTATION.id)
            return GregTechPowerSubstationTextures.prepare(definition, state);
        Descriptor descriptor = find(definition);
        // Definition已由所属固定命名表按正式身份选出；重名热解炉的语义别名不等于原生构造名。
        if (descriptor == null || definition.pipe || definition.id != descriptor.type.id) throw gap("不是已核命名注册原型");
        Method casingGetter = descriptor.verify(definition.prototype().getClass());
        // 只在命中所属型号后解析图标；单个可选ABI缺口不使共享类型表初始化失败。
        try {
            if (descriptor.geometryScope == GeometryScope.NEUTRALIZATION_BODY) {
                SemanticValue tier = SemanticFields.get(SemanticFields.get(state, "properties"), "structureTier");
                if (tier == null || tier.type != SemanticValue.Type.BYTE) throw gap("中和引擎本体需要完整BYTE结构tier来源");
                int index = tier.bits() == 2 ? 2134 : tier.bits() == 3 ? 2135 : 2133;
                Object body = Textures.BlockIcons.getCasingTextureForId(index);
                return GregTechAlignedControllerCube.prepare(definition, state, body, descriptor.front.get(), descriptor.glow.get());
            }
            if (descriptor.geometryScope == GeometryScope.BASE_WORLD_UP || descriptor.geometryScope == GeometryScope.BASE_WORLD_ENDS) {
                Object casing = casingGetter.invoke(definition.prototype());
                return GregTechAlignedControllerCube.prepare(definition, state, casing, descriptor.front.get(), descriptor.glow.get(),
                    side -> side == ForgeDirection.UP.ordinal() || descriptor.geometryScope == GeometryScope.BASE_WORLD_ENDS && side == ForgeDirection.DOWN.ordinal());
            }
            if (descriptor.geometryScope == GeometryScope.SOLAR_WORLD_ENDS) {
                // 原生按世界UP/DOWN选两端；图标沿固定世界面UV，不读取继承的GTPP默认机壳0或结构壳121。
                return GregTechAlignedControllerCube.prepare(definition, state, Textures.BlockIcons.getCasingTextureForId(descriptor.index),
                    descriptor.front.get(), null, side -> side == ForgeDirection.UP.ordinal() || side == ForgeDirection.DOWN.ordinal());
            }
            if (descriptor.body != null) return GregTechAlignedControllerCube.prepare(definition, state, descriptor.body.get(),
                descriptor.front.get(), descriptor.glow.get());
            if (descriptor.geometryScope == GeometryScope.TURBINE_BODY) return prepareTurbine(definition, state, descriptor);
            if (descriptor.casingTextureMethod) {
                // 消费已核精确getter的只读结果，避免机壳枚举变更后重复维护页表索引。
                Object casing = casingGetter.invoke(definition.prototype());
                return GregTechAlignedControllerCube.prepare(definition, state, casing, descriptor.front.get(), descriptor.glow.get());
            }
            return GregTechAlignedControllerCube.prepare(definition, state, descriptor.page, descriptor.index,
                descriptor.front.get(), descriptor.glow.get());
        } catch (ReflectiveOperationException | IOException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("控制器原生机壳读取失败：" + descriptor.type.type, unavailable);
        } catch (LinkageError unavailable) {
            club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable);
            throw new VanillaBlockAppearance.Unavailable("控制器所属图标ABI不可用：" + descriptor.type.type, unavailable);
        }
    }
    /** 普通九台只表达保存槽1决定的静态同格前脸，active动画与周围整面转子不属于本体scope。 */
    private static IntFunction<List<GregTechMachineTextures.Layer>> prepareTurbine(ForgeGregTechMachines.Definition definition,
        SemanticValue state, Descriptor descriptor) throws ReflectiveOperationException, IOException {
        Class<?> nativeType = definition.prototype().getClass();
        boolean modern = descriptor.type.id >= 15524 && descriptor.type.id <= 15528;
        boolean supercritical = descriptor.type == GregTechStandardControllerType.TURBINE_SC_STEAM;
        Object casing;
        if (modern) {
            java.lang.reflect.Method method = nativeType.getMethod("getTurbineCasing");
            Object value = method.invoke(definition.prototype());
            Class<?> casings = Class.forName("gregtech.api.casing.Casings", false, nativeType.getClassLoader());
            if (!casings.isInstance(value)) throw gap("涡轮机壳枚举缺失");
            // Casings实现的宿主接口不属于本仓开发闭包；只读精确公开final纹理号，沿自有ITexture解析。
            int textureId = ABI.immutableField(casings, "textureId", casings.getName(), int.class).getInt(value);
            if (textureId < 0) throw gap("涡轮机壳未声明纹理号");
            casing = Textures.BlockIcons.getCasingTextureForId(textureId);
        } else {
            int index = ((Number) nativeType.getMethod("getCasingTextureIndex").invoke(definition.prototype())).intValue();
            if (index != descriptor.index) throw gap("传统涡轮机壳索引偏离所属型号");
            casing = Textures.BlockIcons.getCasingTextureForId(index);
        }
        ItemStack rotor = null;
        SemanticValue inventory = SemanticFields.get(state, "inventory");
        if (inventory != null) {
            if (SemanticFields.integer(inventory, "slots", -1) != 2) throw gap("涡轮本地库存须保留两个真实槽");
            ForgeInventoryCodec.write(inventory, "IntSlot", true);
            for (SemanticValue entry : SemanticFields.get(inventory, "items").list())
                if (SemanticFields.integer(entry, "slot", -1) == 1) rotor = ForgeInventoryCodec.stack(SemanticFields.get(entry, "item"));
        }
        // 完整ItemStackNBT只在自有正式库存codec解码；效率getter纯读，不加载原型库存、修改NBT或触发配方。
        boolean full = ((Number) nativeType.getMethod("getMaxEfficiency", ItemStack.class).invoke(definition.prototype(), rotor)).intValue() > 0;
        IIconContainer front = supercritical ? scTurbineFront(nativeType, full)
            : full ? Textures.BlockIcons.LARGETURBINE_NEW5 : Textures.BlockIcons.LARGETURBINE_NEW_EMPTY5;
        Object background = casing;
        if (!supercritical) {
            int color = SemanticFields.integer(state, "color", -1);
            Object[][] colors = Textures.BlockIcons.MACHINE_CASINGS;
            if (color < -1 || color > 15 || colors == null || colors.length <= 1 || colors[1] == null
                || colors[1].length <= color + 1 || colors[1][color + 1] == null) throw gap("涡轮机器底纹或染色索引不可用");
            background = colors[1][color + 1];
        }
        IntFunction<List<GregTechMachineTextures.Layer>> body = GregTechAlignedControllerCube.prepare(definition, state, background, front, null);
        int forward = GregTechMetaState.SIDES.indexOf(SemanticFields.text(GregTechMetaProfiles.values(state, GregTechAlignmentProfile.ID), "forward"));
        @SuppressWarnings("unchecked")
        List<GregTechMachineTextures.Layer>[] faces = (List<GregTechMachineTextures.Layer>[]) new List<?>[6];
        for (int side = 0; side < faces.length; side++) {
            List<GregTechMachineTextures.Layer> layers = new ArrayList<>(body.apply(side));
            // 非前面叠所属机壳：保留原生MACHINE_CASINGS底，不把普通涡轮误画成整面机壳。
            if (side != forward) layers.addAll(GregTechMachineTextures.layers(new Object[] {casing}, side));
            faces[side] = Collections.unmodifiableList(layers);
        }
        return GregTechResourceModels.faces(GregTechMachineResources.revision(), GregTechStandardControllerTextures::gap, side -> faces[side]);
    }
    private static IIconContainer scTurbineFront(Class<?> type, boolean full) throws ReflectiveOperationException {
        // 复用叶类已注册TURBINE_15/25中心图标，只读静态容器，不另建CustomIcon或调用getTexture。
        java.lang.reflect.Field field = type.getDeclaredField(full ? "TURBINE_OFF" : "TURBINE_EMPTY");
        int flags = field.getModifiers();
        if (field.getType() != IIconContainer[].class || !java.lang.reflect.Modifier.isPrivate(flags)
            || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags)) throw gap("SC涡轮静态图标声明变化");
        field.setAccessible(true);
        IIconContainer[] values = (IIconContainer[]) field.get(null);
        if (values == null || values.length != 1 || values[0] == null) throw gap("SC涡轮中心图标缺失");
        return values[0];
    }

    private Descriptor find(ForgeGregTechMachines.Definition definition) {
        return definition == null ? null : types.get(GregTechStandardControllerType.find(definition.prototype()));
    }
    private enum GeometryScope { NEUTRALIZATION_BODY, EXOFOUNDRY_BODY, BASE_WORLD_UP, BASE_WORLD_ENDS, QUANTUM_FORCE_BODY, MODERN_XL_BODY, SOLAR_WORLD_ENDS, DRILLER_BODY, STANDARD_CUBE, CONTROLLER_BODY_WITH_RUNTIME_PARTS, TURBINE_BODY, XL_TURBINE_BODY }

    private static final class Descriptor {
        final GregTechStandardControllerType type;
        final int page, index;
        final Supplier<IIconContainer> front, glow;
        final Supplier<Object> body;
        final boolean casingTextureMethod;
        final GeometryScope geometryScope;
        private Class<?> verifiedType;
        private Method casingGetter;
        Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow) {
            this(type, page, index, front, glow, true);
        }
        Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow,
            boolean casingTextureMethod) {
            this(type, page, index, front, glow, casingTextureMethod, GeometryScope.STANDARD_CUBE);
        }
        Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow,
            boolean casingTextureMethod, GeometryScope geometryScope) {
            this(type, page, index, front, glow, casingTextureMethod, geometryScope, null);
        }
        /** 所属动态本体纹理；结构机壳及形成态运行覆盖层不进入新装预览。 */
        Descriptor(GregTechStandardControllerType type, Supplier<Object> body, Supplier<IIconContainer> front, Supplier<IIconContainer> glow) {
            this(type, 0, 0, front, glow, true, GeometryScope.STANDARD_CUBE, body);
        }
        private Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow,
            boolean casingTextureMethod, GeometryScope geometryScope, Supplier<Object> body) {
            this.type = type; this.body = body;
            this.page = page; this.index = index; this.front = front; this.glow = glow; this.casingTextureMethod = casingTextureMethod;
            this.geometryScope = geometryScope;
        }
        private static void requireProtected(Class<?> owner, String name, Class<?> result) throws ReflectiveOperationException {
            java.lang.reflect.Method method = owner.getDeclaredMethod(name);
            int flags = method.getModifiers();
            if (method.getReturnType() != result || !java.lang.reflect.Modifier.isProtected(flags)
                || java.lang.reflect.Modifier.isStatic(flags)) throw gap("所属控制器纹理声明变化：" + name);
        }
        private void verifyGeometry(Class<?> nativeType) throws ReflectiveOperationException {
            if (geometryScope == GeometryScope.QUANTUM_FORCE_BODY) {
                // QFT运行force-field不属于新装inactive本体；严格核叶renderer声明但不执行它。
                ABI.method(nativeType, "renderInWorld", type.type, boolean.class, gregtech.api.render.ISBRWorldContext.class);
                ABI.method(nativeType, "getCollisionBoundingBoxFromPool", "gregtech.api.metatileentity.CommonMetaTileEntity",
                    AxisAlignedBB.class, net.minecraft.world.World.class, int.class, int.class, int.class);
            } else if (geometryScope == GeometryScope.TURBINE_BODY || geometryScope == GeometryScope.XL_TURBINE_BODY) {
                // 只画控制器同格本体。原生overlay票、整面转子与外仓运行动画由原生现场维护，不迁移到蓝图网格。
                ABI.cubeBody(nativeType);
            } else if (geometryScope == GeometryScope.CONTROLLER_BODY_WITH_RUNTIME_PARTS || geometryScope == GeometryScope.EXOFOUNDRY_BODY) {
                if (geometryScope == GeometryScope.EXOFOUNDRY_BODY
                    && !GregTechCubeAbi.hasType(nativeType, "com.gtnewhorizon.gtnhlib.client.renderer.postprocessing.I3DGeometryRenderer"))
                    throw gap("铸造厂运行后处理几何接口缺席");
                if (!GregTechCubeAbi.hasType(nativeType, "gregtech.common.render.IMTERenderer")) throw gap("所属运行部件渲染接口缺席");
                ABI.method(nativeType, "renderTESR", type.type, void.class, double.class, double.class, double.class, float.class);
                ABI.method(nativeType, "getRenderBoundingBox", type.type, AxisAlignedBB.class, int.class, int.class, int.class);
                // 自有网格仅表达同格本体；锯片与铸造厂形成态后处理几何沿现场原生生命周期，不进入本体票。
                ABI.cubeBody(nativeType);
            } else {
                ABI.geometry(nativeType, !type.baseFacingFamily());
            }
        }
        // 每个型号只保留最近一次完整核验通过的类声明，不持有原型、机壳或图标。
        synchronized Method verify(Class<?> nativeType) {
            if (verifiedType == nativeType) return casingGetter;
            try {
                GregTechStandardControllerType.NativeLayout layout = type.layout(nativeType);
                ABI.parents(nativeType, layout.parent);
                ABI.method(nativeType, "getTexture", layout.textureOwner, ITexture[].class, IGregTechTileEntity.class,
                    ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                // 旧热解炉与旧燃机直接在getTexture声明底纹；其余型号保留所属机壳getter的精确ABI。
                Method getter = null;
                if (casingTextureMethod) {
                    String owner = geometryScope == GeometryScope.DRILLER_BODY
                        ? "gregtech.common.tileentities.machines.multi.MTEDrillerBase"
                        : body != null ? type.staticBodyCasingOwner() : layout.textureOwner;
                    getter = ABI.method(nativeType, "getCasingTexture", owner, ITexture.class);
                }
                if (geometryScope == GeometryScope.MODERN_XL_BODY) {
                    Class<?> casingOwner = type == GregTechStandardControllerType.MODERN_XL_TURBINE_STEAM ? nativeType.getSuperclass() : nativeType;
                    requireProtected(casingOwner, "getCasing", Class.forName("gregtech.api.casing.Casings", false, nativeType.getClassLoader()));
                }
                if (geometryScope == GeometryScope.DRILLER_BODY) requireProtected(nativeType, "getCasingTextureIndex", int.class);
                if (geometryScope == GeometryScope.TURBINE_BODY) {
                    ABI.method(nativeType, "getMaxEfficiency", type.parent, int.class, ItemStack.class);
                    if (type.id >= 15524 && type.id <= 15528)
                        ABI.method(nativeType, "getTurbineCasing", type.type,
                            Class.forName("gregtech.api.casing.Casings", false, nativeType.getClassLoader()));
                    else ABI.method(nativeType, "getCasingTextureIndex", type.type, int.class);
                }
                if (type.steamFamily() || layout.textureOwner.equals(
                    "gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase")) {
                    // 共同cube只消费叶图标与所属机壳getter；蒸汽机壳ID留在Steam父，压力判定留在叶。
                    for (String name : new String[] {"getActiveOverlay", "getInactiveOverlay"})
                        requireProtected(nativeType, name, IIconContainer.class);
                    Class<?> glowOwner = type == GregTechStandardControllerType.GTPP_CENTRIFUGE_LEGACY
                        || type == GregTechStandardControllerType.GTPP_TREE_FARM_LEGACY || type == GregTechStandardControllerType.GTPP_ISA_MILL
                        ? nativeType.getSuperclass() : nativeType;
                    for (String name : new String[] {"getActiveGlowOverlay", "getInactiveGlowOverlay"})
                        requireProtected(glowOwner, name, IIconContainer.class);
                    requireProtected(type.steamFamily() ? nativeType.getSuperclass() : nativeType, "getCasingTextureId", int.class);
                    if (type.steamFamily()) requireProtected(nativeType, "isHighPressure", boolean.class);
                    if (type == GregTechStandardControllerType.STEAM_WATER_PUMP)
                        requireProtected(nativeType, "getCurrentCasing", gregtech.api.casing.Casings.class);
                }
                verifyGeometry(nativeType);
                verifiedType = nativeType;
                casingGetter = getter;
                return getter;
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
