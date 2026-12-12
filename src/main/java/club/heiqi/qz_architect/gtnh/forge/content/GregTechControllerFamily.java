package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.ENHANCED;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.EXTENDED;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.GTPP;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.MULTI;

/** 表内精确控制器族的不可变owner事实；不据运行时继承扩大型号准入。 */
enum GregTechControllerFamily {
    BASE_FACING(GregTechBaseFacingFacts.TOOLTIP, MULTI, false),
    NANO_COMPLEX(GregTechStandardControllerType.EXTENDED, ENHANCED, false),
    PCB_UPGRADE(GregTechPCBConfigurationFacts.UPGRADE, ENHANCED, false),
    TT_FUEL(GregTechTtFuelControllerFacts.TT, EXTENDED, false),
    PURIFICATION_UNIT(GregTechPurificationFacts.UNIT, EXTENDED, true),
    AIR_FILTER(GregTechAirFilterFacts.BASE, ENHANCED, true),
    LEGACY_BOILER("gregtech.common.tileentities.machines.multi.MTELargeBoiler", ENHANCED, true),
    OIL_DRILL("gregtech.common.tileentities.machines.multi.MTEOilDrillBase", GregTechDrillerFacts.BASE, false),
    ORE_DRILL("gregtech.common.tileentities.machines.multi.MTEOreDrillingPlantBase", GregTechDrillerFacts.BASE, false),
    BACKFILLER("gregtech.common.tileentities.machines.multi.MTEConcreteBackfillerBase", GregTechDrillerFacts.BASE, false),
    NANO_MODULE("gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyModuleBase", EXTENDED, false),
    FUSION("gregtech.common.tileentities.machines.multi.MTEFusionComputer", ENHANCED, false),
    MODERN_BOILER("gregtech.common.tileentities.machines.multi.MTELargeBoilerBase", EXTENDED, false),
    LEGACY_TURBINE("gregtech.common.tileentities.machines.multi.MTELargeTurbineLegacy", ENHANCED, true),
    MODERN_XL_TURBINE(GregTechModernTurbineResourceFacts.BASE, EXTENDED, true),
    MODERN_TURBINE("gregtech.common.tileentities.machines.multi.turbines.MTELargeTurbineBase", EXTENDED, true),
    XL_TURBINE("gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.turbines.MTELargerTurbineBaseLegacy", GTPP, false);

    final String parent, nextParent;
    private final boolean recipeLockAtParent;

    GregTechControllerFamily(String parent, String nextParent, boolean recipeLockAtParent) {
        this.parent = parent;
        this.nextParent = nextParent;
        this.recipeLockAtParent = recipeLockAtParent;
    }

    /** 仅声明族相对公共实现有差异的调用归属。 */
    String configurationOwner(GregTechStandardControllerType.Configuration key) {
        switch (key) {
            case BATCH:
                if (this == XL_TURBINE) return parent;
                break;
            case VOID_PROTECTION:
                if (this == FUSION || this == OIL_DRILL || this == ORE_DRILL) return parent;
                if (this == XL_TURBINE) return GTPP;
                break;
            case RECIPE_LOCK:
                if (recipeLockAtParent || this == XL_TURBINE) return parent;
                break;
            case POWER_PANEL:
                if (this == BASE_FACING || this == NANO_COMPLEX || this == LEGACY_TURBINE || this == MODERN_TURBINE
                    || this == FUSION || this == NANO_MODULE || this == OIL_DRILL || this == ORE_DRILL || this == BACKFILLER)
                    return MULTI;
                return parent;
            case VOIDING_MODES:
                if (this == FUSION || this == PURIFICATION_UNIT) return parent;
                break;
            default:
                break;
        }
        return key.defaultOwner();
    }
}
