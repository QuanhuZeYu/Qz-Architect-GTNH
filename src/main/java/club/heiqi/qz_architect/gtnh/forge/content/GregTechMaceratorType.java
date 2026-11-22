package club.heiqi.qz_architect.gtnh.forge.content;

import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaceratorProfile;

/** 两个精确注册成品共用等级合同；型号在固定用途绑定时确定。 */
enum GregTechMaceratorType {
    MODERN(GregTechMaceratorBinding.TYPE, GregTechMaceratorProfile.NATIVE_ID, GregTechStandardControllerType.EXTENDED,
        GregTechMaceratorProfile.BLUEPRINT_MACHINE),
    LEGACY("gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIndustrialMaceratorLegacy",
        797, GregTechStandardControllerType.GTPP, GregTechMaceratorProfile.LEGACY_BLUEPRINT_MACHINE);

    final String type, parent, canonical, blueprintMachine;
    final int id;

    GregTechMaceratorType(String type, int id, String parent, String blueprintMachine) {
        this.type = type; this.id = id; this.parent = parent; this.blueprintMachine = blueprintMachine;
        this.canonical = GregTechMaceratorProfile.MACHINE;
    }

    static GregTechMaceratorType find(Object prototype) {
        if (prototype != null) for (GregTechMaceratorType value : values())
            if (value.type.equals(prototype.getClass().getName())) return value;
        return null;
    }
}
