package club.heiqi.qz_architect.building.material;

import java.util.List;

import net.minecraft.nbt.NBTTagCompound;

import club.heiqi.qz_architect.building.binnie.BinnieSemantics;
import club.heiqi.qz_architect.building.carpenter.CarpenterSemantics;
import club.heiqi.qz_architect.building.catwalks.CatwalkSemantics;
import club.heiqi.qz_architect.building.chisel.ChiselMaterials;
import club.heiqi.qz_architect.building.furniture.FurnitureSemantics;
import club.heiqi.qz_architect.building.littletiles.LittleTilesSemantics;
import club.heiqi.qz_architect.building.materials.MaterialsSemantics;
import club.heiqi.qz_architect.building.multipart.MultipartSemantics;
import club.heiqi.qz_architect.building.shape.ShapeSemantics;
import club.heiqi.qz_architect.building.ztones.ZtonesMaterials;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 纯语义中的花色、形状和饰面名称不等于物品注册名，缺少编码器时不能回退为原版报价。 */
public final class MissingBuildingBlock implements ForgeBlockContent.Adapter {
    private final String reason;

    private MissingBuildingBlock(String identity) {
        reason = "未启用建材或缺少兼容的原生实现：" + identity;
    }

    public static void install() {
        for (DecorativeFamily family : ChiselMaterials.FAMILIES) missing(family.identity, family.provider);
        for (DecorativeFamily family : ZtonesMaterials.FAMILIES) missing(family.identity, family.provider);
        for (DecorativeFamily family : MaterialsSemantics.FAMILIES) missing(family.identity, family.provider);
        for (String identity : BinnieSemantics.identities()) missing(identity, BinnieSemantics.PROVIDER);
        for (String identity : FurnitureSemantics.types().keySet()) missing(identity, FurnitureSemantics.PROVIDER);
        for (String identity : CatwalkSemantics.identities()) missing(identity, CatwalkSemantics.PROVIDER);
        missing(ShapeSemantics.CONTRACT, ShapeSemantics.PROVIDER);
        missing(ShapeSemantics.CONTRACT_SE, ShapeSemantics.PROVIDER);
        missing(CarpenterSemantics.BLOCK, CarpenterSemantics.PROVIDER);
        missing(CarpenterSemantics.SLOPE, CarpenterSemantics.PROVIDER);
        missing(CarpenterSemantics.STAIRS, CarpenterSemantics.PROVIDER);
        missing(MultipartSemantics.CONTRACT, MultipartSemantics.PROVIDER);
        missing(LittleTilesSemantics.BLOCK, LittleTilesSemantics.PROVIDER);
    }

    public static void missing(String identity, String provider) {
        if (ForgeBlockContent.provider(identity) == null) {
            ForgeBlockContent.register(identity, provider, null, new MissingBuildingBlock(identity));
        }
    }

    @Override
    public int encode(SemanticValue state) {
        return -1;
    }

    @Override
    public SemanticValue observe(int metadata, NBTTagCompound data) {
        return null;
    }

    @Override
    public String problem(SemanticValue state) {
        return reason;
    }

    @Override
    public List<Material> materials(Interpretation value) throws HostEncodingGap {
        throw new HostEncodingGap(reason);
    }
}
