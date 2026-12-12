package club.heiqi.qz_architect.building;

import club.heiqi.qz_architect.building.binnie.BinnieSemantics;
import club.heiqi.qz_architect.building.carpenter.CarpenterSemantics;
import club.heiqi.qz_architect.building.catwalks.CatwalkSemantics;
import club.heiqi.qz_architect.building.chisel.ChiselMaterials;
import club.heiqi.qz_architect.building.furniture.FurnitureSemantics;
import club.heiqi.qz_architect.building.lighting.LightingSemantics;
import club.heiqi.qz_architect.building.littletiles.LittleTilesSemantics;
import club.heiqi.qz_architect.building.materials.MaterialsSemantics;
import club.heiqi.qz_architect.building.multipart.MultipartSemantics;
import club.heiqi.qz_architect.building.shape.ShapeSemantics;
import club.heiqi.qz_architect.building.ztones.ZtonesMaterials;
import club.heiqi.qz_architect.core.content.ContentSemanticsProvider;

/** 形状、贴面与命名花色始终可以在无游戏环境中解释。 */
public final class BuildingSemantics implements ContentSemanticsProvider {
    @Override
    public void install() {
        ZtonesMaterials.install();
        ChiselMaterials.install();
        ShapeSemantics.install();
        CarpenterSemantics.install();
        CatwalkSemantics.install();
        MultipartSemantics.install();
        LittleTilesSemantics.install();
        BinnieSemantics.install();
        FurnitureSemantics.install();
        LightingSemantics.install();
        MaterialsSemantics.install();
    }
}
