package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** MIT；精确GT265真空冷冻机的只读底纹与正式姿态，不委托原生材质或绘制回调。 */
@SideOnly(Side.CLIENT)
final class GregTechVacuumTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechVacuumTextures::gap);
    private static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEVacuumFreezer";
    private GregTechVacuumTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        return definition.prototype() != null && TYPE.equals(definition.prototype().getClass().getName());
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, SemanticValue state) {
        if (!matches(definition) || definition.id != 1002 || definition.pipe || !"multimachine.vacuumfreezer".equals(SemanticFields.text(state, "machine")))
            throw gap("不是已核1002命名原型");
        verify(definition.prototype().getClass());
        return GregTechAlignedControllerCube.prepare(definition, state, 0, 17,
            Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER, Textures.BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_GLOW);
    }

    /** 非verticalFlip的唯一物理姿态；right/up基底和quarter-turn均用独立整数向量表达。 */
    static int rotation(int forward, int up, boolean mirrored) {
        if (forward < 0 || forward > 5 || up < 0 || up > 5 || forward / 2 == up / 2) throw gap("姿态方向不正交");
        int[] right = {4, 5, 4, 5, 3, 2}, normalUp = {2, 2, 1, 1, 1, 1};
        int a = mirrored ? right[forward] ^ 1 : right[forward], b = normalUp[forward];
        int[] candidates = {b, a, b ^ 1, a ^ 1};
        for (int rotation = 0; rotation < candidates.length; rotation++) if (up == candidates[rotation]) return rotation;
        throw gap("正式姿态不能映射为已核canonicalUV");
    }

    private static void verify(Class<?> type) {
        if (GregTechCubeAbi.hasType(type, "gregtech.common.render.IMTERenderer")) throw gap("原型声明额外TESR几何");
        try {
            ABI.method(type, "getTexture", TYPE, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
            ABI.method(type, "getCasingTexture", TYPE, ITexture.class);
            ABI.geometry(type, true);
        } catch (ReflectiveOperationException | SecurityException error) { throw gap("265标准cube ABI不可用：" + error.getClass().getSimpleName()); }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT真空冷冻机外观：" + reason); }
}
