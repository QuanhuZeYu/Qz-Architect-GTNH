package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 原数字罐包内入口保留，纹理/ABI/缓存由精确storage共同策略负责。 */
@SideOnly(Side.CLIENT)
final class GregTechDigitalTankTextures {
    private GregTechDigitalTankTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return GregTechStorageTextures.tank(definition); }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        if (!matches(definition)) throw new club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable("GT数字储液柜原型不符");
        return GregTechStorageTextures.prepare(definition, color, facing);
    }
}
