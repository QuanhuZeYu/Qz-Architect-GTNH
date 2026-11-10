package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.util.List;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchBindings;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechHatchContext;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 能源口只按原型 final 等级与安培规格固定材质，运行 Amperes 不参与。 */
@SideOnly(Side.CLIENT)
final class GregTechEnergyHatchTextures {
    private static final GregTechCubeAbi ABI = new GregTechCubeAbi(GregTechEnergyHatchTextures::gap);
    private static final GregTechResourceModels<Model> MODELS = new GregTechResourceModels<>(GregTechEnergyHatchTextures::gap);
    private static final String ROOT = "gregtech.api.metatileentity.", HATCH = ROOT + "implementations.MTEHatch",
        TIERED = ROOT + "implementations.MTETieredMachineBlock";
    private GregTechEnergyHatchTextures() {}

    static boolean matches(ForgeGregTechMachines.Definition definition) {
        if (definition == null || definition.pipe) return false;
        String type = definition.prototype().getClass().getName();
        return GregTechHatchBindings.ENERGY.equals(type) || GregTechHatchBindings.DYNAMO.equals(type)
            || GregTechHatchBindings.ENERGY_MULTI.equals(type) || GregTechHatchBindings.DYNAMO_MULTI.equals(type)
            || GregTechHatchBindings.DYNAMO_BUFFER.equals(type);
    }

    static IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,
        SemanticValue state, int color, int facing, ForgeBlockContent source) {
        Model model = MODELS.get(definition, revision -> model(definition, revision));
        SemanticValue appearance = GregTechHatchTextures.appearance(definition, state, model.tier, color, facing, "能源仓");
        GregTechHatchContext contexts = definition.profiles.hatchContext();
        final int texture; try { texture = contexts.textureId(appearance); } catch (IOException unavailable) { throw gap(unavailable.getMessage()); }
        return GregTechResourceModels.faces(model.revision, GregTechEnergyHatchTextures::gap, side -> {
            Object background = GregTechHatchTextures.background(contexts, appearance, texture, model.tier, color, source);
            List<GregTechMachineTextures.Layer> layers = GregTechMachineTextures.layers(side == facing
                ? new Object[] {background, model.front} : new Object[] {background}, side);
            if (layers.isEmpty()) throw gap("机壳与口层不可见");
            return layers;
        });
    }

    private static Model model(ForgeGregTechMachines.Definition definition, long revision) {
        if (!matches(definition)) throw gap("原型不属于所属族");
        Object prototype = definition.prototype(); Class<?> type = prototype.getClass(); String name = type.getName();
        boolean multiInput = GregTechHatchBindings.ENERGY_MULTI.equals(name), multiOutput = GregTechHatchBindings.DYNAMO_MULTI.equals(name),
            buffer = GregTechHatchBindings.DYNAMO_BUFFER.equals(name), input = GregTechHatchBindings.ENERGY.equals(name) || multiInput;
        final int tier, amperes;
        try {
            if (multiOutput || buffer) ABI.parents(type, GregTechHatchBindings.DYNAMO, HATCH, ROOT + "implementations.MTEBasicTank", TIERED);
            else ABI.parents(type, HATCH, ROOT + "implementations.MTEBasicTank", TIERED);
            tier = ABI.immutableField(type, "mTier", TIERED, byte.class).getByte(prototype);
            amperes = multiInput || multiOutput ? ABI.immutableField(type, "maxAmperes", name, int.class).getInt(prototype) : buffer ? 4 : 2;
            GregTechHatchTextures.requireEmptyTextures(prototype);
            GregTechHatchTextures.requirePortAbi(type, name, false);
        } catch (ReflectiveOperationException | SecurityException unavailable) { throw gap(unavailable.getMessage()); }
        int minimumTier = multiInput ? 4 : multiOutput ? 3 : 0;
        if (tier < minimumTier || tier > 13 || amperes <= 0) throw gap("原型等级或 final 安培规格超出已核域");
        return new Model(tier, overlay(input, buffer, tier, amperes), revision);
    }

    private static Object overlay(boolean input, boolean buffer, int tier, int amperes) {
        Object[] table;
        if (buffer) table = Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_BUFFER;
        else {
            Object[][] tables = input ? new Object[][] {Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_2A,
                Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_4A, Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_16A,
                Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_64A, Textures.BlockIcons.OVERLAYS_ENERGY_IN_MULTI_LASER}
                : new Object[][] {Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_2A, Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_4A,
                    Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_16A, Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_64A,
                    Textures.BlockIcons.OVERLAYS_ENERGY_OUT_MULTI_256A};
            int band = amperes > 64 ? 4 : amperes > 16 ? 3 : amperes > 4 ? 2 : amperes > 2 ? 1 : 0;
            table = tables[band];
        }
        int index = tier + 1;
        if (table == null || index < 0 || index >= table.length || table[index] == null) throw gap("等级/安培口层原资料缺失");
        return table[index];
    }

    private static final class Model {
        final int tier; final Object front; final long revision;
        Model(int tier, Object front, long revision) { this.tier = tier; this.front = front; this.revision = revision; }
    }
    private static VanillaBlockAppearance.Unavailable gap(String reason) { return new VanillaBlockAppearance.Unavailable("能源仓外观：" + reason); }
}
