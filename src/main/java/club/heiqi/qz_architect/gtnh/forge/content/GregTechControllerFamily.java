package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.ENHANCED;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.EXTENDED;
import static club.heiqi.qz_architect.gtnh.forge.content.GregTechStandardControllerType.MULTI;

/** 表内精确控制器族的不可变owner事实；不据运行时继承扩大型号准入。 */
enum GregTechControllerFamily {
    LEGACY_BOILER("gregtech.common.tileentities.machines.multi.MTELargeBoiler", ENHANCED, true),
    MODERN_BOILER("gregtech.common.tileentities.machines.multi.MTELargeBoilerBase", EXTENDED, false);

    final String parent, nextParent;
    private final boolean legacyRecipeLock;

    GregTechControllerFamily(String parent, String nextParent, boolean legacyRecipeLock) {
        this.parent = parent; this.nextParent = nextParent; this.legacyRecipeLock = legacyRecipeLock;
    }

    String configurationOwner(String name) {
        switch (name) {
            case "supportsBatchMode":
            case "supportsVoidProtection":
            case "supportsMachineModeSwitch":
            case "isBatchModeEnabled":
            case "isInputSeparationEnabled": return MULTI;
            case "supportsSingleRecipeLocking": return legacyRecipeLock ? parent : MULTI;
            case "supportsPowerPanel": return parent;
            case "getAllowedVoidingModes": return "gregtech.api.interfaces.tileentity.IVoidable";
            default: throw new IllegalArgumentException("未声明的控制器族配置方法：" + name);
        }
    }
}
