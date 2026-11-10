package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraftforge.common.util.ForgeDirection;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechMagicalAbsorberBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechNaquadahReactorBinding;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechGasTurbineBinding;

/** 已核BasicGenerator十行材质按265面选择编译为自有层；所有家族共用资源重载与层解释。 */
@SideOnly(Side.CLIENT)
final class GregTechBasicGeneratorTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechBasicGeneratorTextures::gap);
    private static final String GENERATOR = "gregtech.api.metatileentity.implementations.MTEBasicGenerator",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechBasicGeneratorTextures::gap);
    private GregTechBasicGeneratorTextures() {}
    /** 同一个贡献同时声明精确原型、所属外观事实读取和 getter owner，避免三份族名单。 */
    private static final java.util.Map<String, Family> FAMILIES = families(
        new Family(GregTechMagicalAbsorberBinding.TYPE, GregTechMagicalAbsorberBinding::supported, GregTechMagicalAbsorberBinding::requireAppearance),
        new Family(GregTechNaquadahReactorBinding.TYPE, GregTechNaquadahReactorBinding::supported, GregTechNaquadahReactorBinding::requireAppearance),
        new Family(GregTechGasTurbineBinding.TYPE, GregTechGasTurbineBinding::supported, GregTechGasTurbineBinding::requireAppearance));
    static boolean matches(ForgeGregTechMachines.Definition definition) { return family(definition) != null; }
    private static Family family(ForgeGregTechMachines.Definition definition) {
        if (definition == null || definition.pipe || definition.prototype() == null) return null;
        Family family = FAMILIES.get(definition.prototype().getClass().getName());
        return family != null && family.supported.test(definition.prototype()) ? family : null;
    }
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition, int color, int facing) {
        Family family = family(definition);
        if (family == null || color < -1 || color > 15 || facing < 0 || facing > 5) throw gap("缺固定身份、染色或六侧front");
        final int tier;
        try { tier = family.tier.read(definition); }
        catch (IOException unavailable) { club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.expectedFailure(unavailable); throw gap(unavailable.getMessage(), unavailable); }
        Model model = MODELS.get(definition, revision -> new Model(definition.prototype(), family.owner, tier, revision));
        int back = ForgeDirection.getOrientation(facing).getOpposite().ordinal();
        return side -> model.layers.layers(side == facing ? 0 : side == back ? 1 : side == 0 ? 2 : side == 1 ? 3 : 4, color + 1, side);
    }
    private static java.util.Map<String, Family> families(Family... contributions) {
        java.util.Map<String, Family> families = new java.util.HashMap<>();
        for (Family family : contributions)
            if (families.put(family.owner, family) != null) throw new IllegalStateException("发电机外观族重复：" + family.owner);
        return java.util.Collections.unmodifiableMap(families);
    }
    private interface Tier { int read(ForgeGregTechMachines.Definition definition) throws IOException; }
    private static final class Family {
        final String owner;
        final java.util.function.Predicate<Object> supported;
        final Tier tier;
        Family(String owner, java.util.function.Predicate<Object> supported, Tier tier) {
            this.owner = owner; this.supported = supported; this.tier = tier;
        }
    }
    private static final class Model {
        final GregTechMachineTextures.LayerMatrix layers;
        Model(Object prototype, String getterOwner, int tier, long revision) {
            try {
                Class<?> type = prototype.getClass();
                if (type != Class.forName(getterOwner, false, type.getClassLoader())) throw gap("发电机确切classSpace变化");
                ABI.method(type, "getTexture", GENERATOR, ITexture[].class, IGregTechTileEntity.class, ForgeDirection.class, ForgeDirection.class, int.class, boolean.class, boolean.class);
                ABI.method(type, "getTextureSet", GENERATOR, ITexture[][][].class, ITexture[].class);
                ABI.geometry(type, false);
                for (String face : new String[] {"Front", "Back", "Bottom", "Top", "Sides"}) for (String active : new String[] {"", "Active"})
                    ABI.method(type, "get" + face + active, getterOwner, ITexture[].class, byte.class);
                Field field = ABI.immutableField(type, "mTextures", TIERED, ITexture[][][].class),
                    nativeTier = ABI.immutableField(type, "mTier", TIERED, byte.class);
                if (nativeTier.getByte(prototype) != tier) throw gap("固定等级与原型不符");
                Object[][][] textures = ABI.matrix((Object[][][]) field.get(prototype), 10, row -> -1);
                layers = new GregTechMachineTextures.LayerMatrix(textures, revision, GregTechBasicGeneratorTextures::gap);
            } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) { throw gap("原生材质ABI不可用：" + unavailable.getClass().getSimpleName()); }
        }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason, Throwable cause) {
        return new VanillaBlockAppearance.Unavailable("GT燃料发电机外观：" + reason, cause);
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("GT燃料发电机外观：" + reason); }
}
