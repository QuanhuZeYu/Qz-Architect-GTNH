package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.render.TextureFactory;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;

/** 已核饰面目标的静态外观；由共同盖板外观计入实际侧面层数。 */
@SideOnly(Side.CLIENT)
final class GregTechFacadeCoverAppearance {
    private GregTechFacadeCoverAppearance() {}

    static List<GregTechMachineTextures.Layer> layers(Block block, int metadata, int worldSide) {
        if (block == null || metadata < 0 || metadata > 15 || worldSide < 0 || worldSide >= ForgeDirection.VALID_DIRECTIONS.length)
            throw gap("缺少合法目标方块、metadata 或世界侧面");
        // 原生饰面强制使用世界图标和色调。仅当二者沿 vanilla 基类实现时，静态图标与白色等价。
        if (!baseMethod(block, "getIcon", "func_149673_e", IBlockAccess.class, int.class, int.class, int.class, int.class)
            || !baseMethod(block, "colorMultiplier", "func_149720_d", IBlockAccess.class, int.class, int.class, int.class))
            throw gap("目标块需要世界图标或色调上下文");
        Object texture = TextureFactory.blockBuilder().setFromBlock(block, metadata)
            .noWorldCoord().setFromSide(ForgeDirection.VALID_DIRECTIONS[worldSide]).build();
        return GregTechMachineTextures.layers(new Object[] { texture }, worldSide);
    }

    private static boolean baseMethod(Block block, String development, String runtime, Class<?>... arguments) {
        try {
            Method base;
            try { base = Block.class.getMethod(development, arguments); }
            catch (NoSuchMethodException absent) { base = Block.class.getMethod(runtime, arguments); }
            return block.getClass().getMethod(base.getName(), arguments).getDeclaringClass() == Block.class;
        } catch (ReflectiveOperationException | SecurityException absent) {
            throw gap("方块世界图标或色调 ABI 不可读");
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String message) {
        return new VanillaBlockAppearance.Unavailable("AE2 饰面外观：" + message);
    }
}
