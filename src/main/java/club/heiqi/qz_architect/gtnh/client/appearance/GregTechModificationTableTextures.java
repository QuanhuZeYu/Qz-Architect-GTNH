package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import gregtech.api.render.TextureFactory;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechModificationTableBinding;

/** 265改装台按世界上下与侧面选原图标；六面自有网格不消费原渲染器。 */
@SideOnly(Side.CLIENT)
final class GregTechModificationTableTextures {
    private static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity";
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechModificationTableTextures::gap);
    private GregTechModificationTableTextures() {}
    static boolean matches(ForgeGregTechMachines.Definition definition) { return definition != null && !definition.pipe && GregTechModificationTableBinding.supported(definition.prototype()); }
    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color) {
        if (!matches(definition) || color < -1 || color > 15) throw gap("缺少固定身份或合法染色");
        try { GregTechModificationTableBinding.requireAppearance(definition); }
        catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        Model model = MODELS.get(definition, revision -> new Model(definition.prototype(), revision));
        return side -> {
            if (side < 0 || side > 5) throw gap("材质面超出六侧");
            // 原getTexture忽略染色、active与front，仅按世界UP/DOWN区分。
            return model.layers.layers(side == 0 ? 0 : side == 1 ? 1 : 2, color + 1, side);
        };
    }
    private static final class Model {
        final GregTechMachineTextures.LayerMatrix layers;
        Model(Object prototype, long revision) {
            try {
                Class<?> type = prototype.getClass();
                require(type, "getTexture", GregTechModificationTableBinding.TYPE, ITexture[].class, IGregTechTileEntity.class,
                    ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                require(type, "renderInWorld", COMMON, boolean.class, ISBRWorldContext.class);
                require(type, "getCollisionBoundingBoxFromPool", COMMON, AxisAlignedBB.class, World.class, int.class, int.class, int.class);
                IIconContainer[] icons = {Textures.BlockIcons.MODIFICATIONTABLE_BOTTOM, Textures.BlockIcons.MODIFICATIONTABLE_TOP, Textures.BlockIcons.MODIFICATIONTABLE_SIDE};
                Object[][][] textures = new Object[icons.length][17][];
                for (int row = 0; row < icons.length; row++) {
                    if (icons[row] == null) throw gap("固定图标容器缺失");
                    Object texture = TextureFactory.of(icons[row]);
                    for (int color = 0; color < 17; color++) textures[row][color] = new Object[] {texture};
                }
                layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechModificationTableTextures::gap,
                    result -> { if (result.isEmpty()) throw gap("改装台可见图层失效"); });
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) { throw gap("原生材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        }
    }
    private static void require(Class<?> type, String name, String owner, Class<?> result, Class<?>... arguments) throws ReflectiveOperationException {
        Method method = type.getMethod(name, arguments);
        if (!owner.equals(method.getDeclaringClass().getName()) || method.getReturnType() != result || !Modifier.isPublic(method.getModifiers())
            || Modifier.isStatic(method.getModifiers())) throw gap("材质或几何原声明变化：" + name);
    }
    private static VanillaBlockAppearance.Unavailable gap(String detail) { return new VanillaBlockAppearance.Unavailable("GT改装台外观：" + detail); }
}
