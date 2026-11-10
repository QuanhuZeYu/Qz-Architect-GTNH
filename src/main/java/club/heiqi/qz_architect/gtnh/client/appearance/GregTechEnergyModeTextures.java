package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 精确普通/Wet变压器共用工作许可行选择，分别读取各自原型矩阵；GT++固定初始空闲行。 */
@SideOnly(Side.CLIENT)
final class GregTechEnergyModeTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechEnergyModeTextures::gap);
    private static final String IMPLEMENTATIONS = "gregtech.api.metatileentity.implementations.", WET = IMPLEMENTATIONS + "MTEWetTransformer",
        TRANSFORMER = IMPLEMENTATIONS + "MTETransformer", TIERED = IMPLEMENTATIONS + "MTETieredMachineBlock",
        BUFFER = "gtPlusPlus.xmod.gregtech.common.tileentities.storage.MTEEnergyBuffer";
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechEnergyModeTextures::gap);
    private GregTechEnergyModeTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        Object prototype = definition.prototype();
        return prototype != null && supported(prototype.getClass().getName());
    }
    private static boolean supported(String type) { return TRANSFORMER.equals(type) || WET.equals(type) || BUFFER.equals(type) || club.heiqi.qz_architect.gtnh.forge.content.GregTechHiAmpBinding.TYPE.equals(type); }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing) {
        if (!matches(definition) || definition.pipe) throw gap("不是精确已核能源模式原型");
        if (club.heiqi.qz_architect.gtnh.forge.content.GregTechHiAmpBinding.supported(definition.prototype())) {
            try { club.heiqi.qz_architect.gtnh.forge.content.GregTechHiAmpBinding.requireAppearance(definition); }
            catch (java.io.IOException unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap(unavailable.getMessage(), unavailable); }
            String invalid = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.INSTANCE.validate(club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles.values(state, club.heiqi.qz_architect.gtnh.content.gregtech.GregTechHiAmpProfile.ID), state);
            if (!invalid.isEmpty()) throw gap(invalid);
        }
        if (color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("能源模式机器缺少合法正式染色或六侧front");
        Model fixed = MODELS.get(definition, revision -> new Model(definition.prototype(), revision));
        boolean mode;
        if (fixed.transformer) {
            SemanticValue work = SemanticFields.get(state, "work_allowed");
            if (work != null && work.type != SemanticValue.Type.BOOLEAN) throw gap("变压器工作许可不是正式BOOLEAN");
            // Base读缺席mWorks为false再取反，工作许可缺省true；普通/Wet/HiAmp共用此行，半倍率与mActive不参与。
            mode = work == null || SemanticFields.flag(state, "work_allowed");
        } else {
            mode = false; // 新放置的空闲外观；原机随后决定活动状态。
        }
        return side -> fixed.layers(row(fixed.transformer, mode, facing, side), color + 1, side);
    }
    private static int row(boolean transformer, boolean mode, int facing, int side) {
        if (facing < 0 || facing > 5 || side < 0 || side > 5) throw gap("能源模式材质面超出六侧");
        if (transformer) return Math.min(2, side) + (side == facing ? 3 : 0) + (mode ? 0 : 6);
        return (mode ? 5 : 0) + (side == facing ? 0 : side == (facing ^ 1) ? 1 : side == 0 ? 2 : side == 1 ? 3 : 4);
    }
    private static final class Model {
        final boolean transformer;
        final Object[][][] textures;
        final GregTechMachineTextures.LayerMatrix layers;
        Model(Object prototype, long revision) {
            Class<?> type = prototype.getClass(); transformer = !BUFFER.equals(type.getName());
            try {
                Field field = verify(type);
                int tier = type.getField("mTier").getByte(prototype);
                if (tier < 0 || tier > (transformer ? 13 : 9)) throw gap("能源模式等级超出原已发布域");
                Object[][][] source = (Object[][][]) field.get(prototype);
                int rows = transformer ? 12 : 10;
                textures = ABI.matrix(source, rows, row -> 2);
            } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap("265能源模式材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
            layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechEnergyModeTextures::gap, this::requireLayers);
        }
        synchronized List<GregTechMachineTextures.Layer> layers(int row, int color, int side) {
            if (row < 0 || row >= textures.length || color < 0 || color >= 17 || side < 0 || side > 5) throw gap("能源模式材质行/色/面越界");
            return layers.layers(row, color, side);
        }
        private void requireLayers(List<GregTechMachineTextures.Layer> result) {
            if (result.isEmpty()) throw gap("能源模式原材质行没有可见层");
        }
    }
    private static Field verify(Class<?> type) throws ReflectiveOperationException {
        if (!supported(type.getName())) throw gap("能源模式未知子类不在精确域");
        boolean wet = WET.equals(type.getName()) || club.heiqi.qz_architect.gtnh.forge.content.GregTechHiAmpBinding.TYPE.equals(type.getName());
        String[] ancestors = wet ? new String[] {TRANSFORMER, TIERED} : new String[] {TIERED};
        ABI.parents(type, ancestors);
        ABI.geometry(type, false);
        Field tier = type.getField("mTier"), textures = type.getField("mTextures");
        if (!TIERED.equals(tier.getDeclaringClass().getName()) || tier.getType() != byte.class || !GregTechCubeAbi.immutableInstance(tier)
            || !TIERED.equals(textures.getDeclaringClass().getName()) || !GregTechCubeAbi.immutableInstance(textures)) throw gap("能源模式等级/材质不属原Tiered final实例字段");
        Class<?> texture = Class.forName("gregtech.api.interfaces.ITexture", false, type.getClassLoader()), array = Array.newInstance(texture, 0).getClass();
        if (textures.getType() != Array.newInstance(texture, 0, 0, 0).getClass()) throw gap("能源模式原材质字段数组类型变化");
        boolean transformer = !BUFFER.equals(type.getName());
        String textureOwner = transformer ? TRANSFORMER : BUFFER;
        ABI.method(type, "getTexture", textureOwner, array, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
        // 265普通/Wet共用Transformer选行；Wet自行声明矩阵，getTextureSet须分别核对精确原型owner。
        ABI.method(type, "getTextureSet", type.getName(), Array.newInstance(texture, 0, 0, 0).getClass(), array);
        if (!transformer) for (String face : new String[] {"Front", "Back", "Bottom", "Top", "Sides"}) {
            ABI.method(type, "get" + face, BUFFER, array, byte.class);
            ABI.method(type, "get" + face + "Active", BUFFER, array, byte.class);
        }
        return textures;
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable("GT能源模式外观：" + reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT能源模式外观：" + reason); }
}
