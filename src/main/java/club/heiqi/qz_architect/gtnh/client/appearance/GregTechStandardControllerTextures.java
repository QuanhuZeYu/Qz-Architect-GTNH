package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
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
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType;

/** 精确265标准控制器的目标外观：新装inactive前脸，运行active状态不属于蓝图施工配置。 */
@SideOnly(Side.CLIENT)
final class GregTechStandardControllerTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechStandardControllerTextures::gap);
    private static final Descriptor[] TYPES = {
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
            () -> TexturesGtBlock.Overlay_Machine_Controller_Advanced, () -> null)
    };
    private GregTechStandardControllerTextures() {}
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
    static boolean matches(ForgeGregTechMachines.Definition definition) { return find(definition) != null; }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        Descriptor descriptor = find(definition);
        // Definition已由所属固定命名表按正式身份选出；重名热解炉的语义别名不等于原生构造名。
        if (descriptor == null || definition.pipe || definition.id != descriptor.type.id) throw gap("不是已核命名注册原型");
        descriptor.verify(definition.prototype().getClass());
        // 只在命中所属型号后解析图标；单个可选ABI缺口不使共享类型表初始化失败。
        try {
            if (descriptor.casingTextureMethod) {
                // 消费已核精确getter的只读结果，避免机壳枚举变更后重复维护页表索引。
                Object casing = definition.prototype().getClass().getMethod("getCasingTexture").invoke(definition.prototype());
                return GregTechAlignedControllerCube.prepare(definition, state, casing, descriptor.front.get(), descriptor.glow.get());
            }
            return GregTechAlignedControllerCube.prepare(definition, state, descriptor.page, descriptor.index,
                descriptor.front.get(), descriptor.glow.get());
        } catch (ReflectiveOperationException unavailable) {
            throw new VanillaBlockAppearance.Unavailable("控制器原生机壳读取失败：" + descriptor.type.type, unavailable);
        } catch (LinkageError unavailable) {
            club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable);
            throw new VanillaBlockAppearance.Unavailable("控制器所属图标ABI不可用：" + descriptor.type.type, unavailable);
        }
    }
    private static Descriptor find(ForgeGregTechMachines.Definition definition) {
        GregTechStandardControllerType type = definition == null ? null : GregTechStandardControllerType.find(definition.prototype());
        for (Descriptor descriptor : TYPES) if (descriptor.type == type) return descriptor;
        return null;
    }
    private enum GeometryScope { STANDARD_CUBE, CONTROLLER_BODY_WITH_RUNTIME_PARTS }

    private static final class Descriptor {
        final GregTechStandardControllerType type;
        final int page, index;
        final Supplier<IIconContainer> front, glow;
        final boolean casingTextureMethod;
        final GeometryScope geometryScope;
        Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow) {
            this(type, page, index, front, glow, true);
        }
        Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow,
            boolean casingTextureMethod) {
            this(type, page, index, front, glow, casingTextureMethod, GeometryScope.STANDARD_CUBE);
        }
        Descriptor(GregTechStandardControllerType type, int page, int index, Supplier<IIconContainer> front, Supplier<IIconContainer> glow,
            boolean casingTextureMethod, GeometryScope geometryScope) {
            this.type = type;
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
            if (geometryScope == GeometryScope.CONTROLLER_BODY_WITH_RUNTIME_PARTS) {
                if (!GregTechCubeAbi.hasType(nativeType, "gregtech.common.render.IMTERenderer")) throw gap("所属运行部件渲染接口缺席");
                ABI.method(nativeType, "renderTESR", type.type, void.class, double.class, double.class, double.class, float.class);
                ABI.method(nativeType, "getRenderBoundingBox", type.type, AxisAlignedBB.class, int.class, int.class, int.class);
                // 自有预览只表达新装控制器本体；形成态mMachine和锯片renderSawbladeTier未捕获，不绘制额外运行几何。
                ABI.cubeBody(nativeType);
            } else {
                ABI.geometry(nativeType, true);
            }
        }
        void verify(Class<?> nativeType) {
            try {
                ABI.parents(nativeType, type.parent);
                ABI.method(nativeType, "getTexture", type.textureOwner(), ITexture[].class, IGregTechTileEntity.class,
                    ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                // 旧热解炉与旧燃机直接在getTexture声明底纹；其余型号保留所属机壳getter的精确ABI。
                if (casingTextureMethod) ABI.method(nativeType, "getCasingTexture", type.textureOwner(), ITexture.class);
                if (type.steamFamily() || type.textureOwner().equals(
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
