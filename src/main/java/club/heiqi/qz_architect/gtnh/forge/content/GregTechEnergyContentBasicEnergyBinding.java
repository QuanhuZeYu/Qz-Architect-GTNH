package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;

/** MIT；已审 basic 能源 ABI 分类，只描述原生类与父链，不维护型号或 ID 表。 */
final class GregTechEnergyContentBasicEnergyBinding {
    static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    static final String BRONZE = BASIC + "Bronze", STEEL = BASIC + "Steel";
    private static final String MACHINES = "gregtech.common.tileentities.machines.basic.";
    private GregTechEnergyContentBasicEnergyBinding() {}

    static String capacityOwner(String type) {
        switch (type) {
            case BASIC + "WithRecipe":
            case MACHINES + "MTEScanner":
            case MACHINES + "MTEBoxinator":
            case MACHINES + "MTERockBreaker":
            case MACHINES + "MTEReplicator":
            case MACHINES + "MTEPotionBrewer":
            case MACHINES + "MTEDrawerFramer":
            case MACHINES + "MTEAdvSeismicProspector":
            case "bartworks.common.tileentities.tiered.MTEBioLab":
            case "gtPlusPlus.xmod.gregtech.common.tileentities.machines.basic.MTEAutoChisel":
                return BASIC;
            case MACHINES + "MTEMassfabricator":
            case MACHINES + "MTEBetterJukebox":
            case "gtPlusPlus.xmod.gregtech.common.tileentities.machines.basic.MTEAtmosphericReconditioner":
                return type;
            default: return steam(type) ? BRONZE : null;
        }
    }
    static boolean steam(String type) {
        switch (type) {
            case "gregtech.common.tileentities.machines.steam.MTESteamFurnaceBronze":
            case "gregtech.common.tileentities.machines.steam.MTESteamFurnaceSteel":
            case "gregtech.common.tileentities.machines.steam.MTESteamMaceratorBronze":
            case "gregtech.common.tileentities.machines.steam.MTESteamMaceratorSteel":
            case "gregtech.common.tileentities.machines.steam.MTESteamExtractorBronze":
            case "gregtech.common.tileentities.machines.steam.MTESteamExtractorSteel":
            case "gregtech.common.tileentities.machines.steam.MTESteamForgeHammerBronze":
            case "gregtech.common.tileentities.machines.steam.MTESteamForgeHammerSteel":
            case "gregtech.common.tileentities.machines.steam.MTESteamCompressorBronze":
            case "gregtech.common.tileentities.machines.steam.MTESteamCompressorSteel":
            case "gregtech.common.tileentities.machines.steam.MTESteamAlloySmelterBronze":
            case "gregtech.common.tileentities.machines.steam.MTESteamAlloySmelterSteel": return true;
            default: return false;
        }
    }
    static void ancestry(Class<?> type, boolean steam) throws IOException {
        Class<?> parent = type.getSuperclass();
        if (steam) {
            if (type.getName().endsWith("Steel")) { require(parent, STEEL); parent = parent.getSuperclass(); }
            require(parent, BRONZE); parent = parent.getSuperclass();
        }
        for (String expected : new String[] {BASIC, "gregtech.api.metatileentity.implementations.MTEBasicTank",
            "gregtech.api.metatileentity.implementations.MTETieredMachineBlock", "gregtech.api.metatileentity.MetaTileEntity",
            "gregtech.api.metatileentity.CommonMetaTileEntity"}) {
            require(parent, expected); parent = parent.getSuperclass();
        }
    }
    private static void require(Class<?> type, String expected) throws IOException {
        if (type == null || !expected.equals(type.getName())) throw new IOException("basic 能源原父链 ABI 不符：" + expected);
    }
}
