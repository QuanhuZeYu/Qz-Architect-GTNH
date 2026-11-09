package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechNameRemoverBinding;

/** BasicMachine fallback 只消费十四行原型矩阵；姿态和静止选行保持独立族合同。 */
@SideOnly(Side.CLIENT)
final class GregTechBasicMachineTextures {
    private static final String BASIC = "gregtech.api.metatileentity.implementations.MTEBasicMachine";
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechBasicMachineTextures::gap);
    private static final GregTechResourceModels<GregTechMachineTextures.LayerMatrix> MODELS =
        new GregTechResourceModels<>(GregTechBasicMachineTextures::gap);
    private GregTechBasicMachineTextures() {}

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(GregTechMachineStrategies.Input input) {
        if (GregTechNameRemoverBinding.supported(input.definition.prototype())) {
            String problem = GregTechNameRemoverBinding.requiredAppearance(input.definition);
            if (!problem.isEmpty()) throw gap(problem);
        }
        int main = input.direction("main_facing"), output = input.direction("facing");
        if (main < 2) throw gap("首批BasicMachine需要正式水平main_facing");
        if (main == output) throw gap("主面与输出面不能相同");
        GregTechMachineTextures.LayerMatrix matrix = MODELS.get(input.definition,
            revision -> model(input.definition.prototype(), revision));
        return side -> {
            // 新放置机器的静止行；showPipeFacing 的已核声明固定输出面规则。
            int row = side == main ? 2 : side == output ? (side == 0 ? 8 : side == 1 ? 10 : 12)
                : side == 0 ? 6 : side == 1 ? 4 : 0;
            return matrix.layers(row + 1, input.color + 1, side);
        };
    }

    private static GregTechMachineTextures.LayerMatrix model(Object prototype, long revision) {
        if (!(prototype instanceof MTEBasicMachine)) throw gap("Definition原型不是MTEBasicMachine");
        Class<?> type = prototype.getClass();
        try {
            ABI.geometry(type, false);
            ABI.method(type, "getTexture", BASIC, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class,
                ForgeDirection.class, int.class, boolean.class, boolean.class);
            ABI.method(type, "showPipeFacing", BASIC, boolean.class);
        } catch (ReflectiveOperationException | SecurityException error) {
            throw gap(type.getName() + "缺少265标准cube材质ABI：" + error.getClass().getSimpleName());
        }
        Object[][][] textures = ABI.matrix(((MTEBasicMachine) prototype).mTextures, 14, row -> 0);
        return new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechBasicMachineTextures::gap);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) {
        return new VanillaBlockAppearance.Unavailable("GT基础机器外观：" + reason);
    }
}
