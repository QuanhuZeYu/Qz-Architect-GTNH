package club.heiqi.qz_architect.building;

import club.heiqi.qz_architect.building.binnie.BinnieBlocks;
import club.heiqi.qz_architect.building.carpenter.CarpenterBlocks;
import club.heiqi.qz_architect.building.catwalks.CatwalkBlocks;
import club.heiqi.qz_architect.building.chisel.ChiselBlocks;
import club.heiqi.qz_architect.building.furniture.FurnitureBlocks;
import club.heiqi.qz_architect.building.lighting.LightingBlocks;
import club.heiqi.qz_architect.building.littletiles.LittleTilesBlocks;
import club.heiqi.qz_architect.building.material.MissingBuildingBlock;
import club.heiqi.qz_architect.building.materials.MaterialsBlocks;
import club.heiqi.qz_architect.building.multipart.MultipartBlocks;
import club.heiqi.qz_architect.building.shape.ShapeBlocks;
import club.heiqi.qz_architect.building.ztones.ZtonesBlocks;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;
import club.heiqi.qz_architect.platform.forge.content.VanillaEntityCapture;
import club.heiqi.qz_architect.platform.forge.extension.ArchitectHostExtension;

public final class BuildingHost implements ArchitectHostExtension {
    @Override
    public void initialize(Object mod) {
        // 建材在预初始化注册；须先于客户端投影后端创建时发布可用列表。
        ZtonesBlocks.install();
        ChiselBlocks.install();
        CatwalkBlocks.install();
        MaterialsBlocks.install();
    }

    @Override
    public void loadComplete() {
        ShapeBlocks.install();
        CarpenterBlocks.install();
        MultipartBlocks.install();
        LittleTilesBlocks.install();
        BinnieBlocks.install();
        FurnitureBlocks.install();
        LightingBlocks.install();
        MissingBuildingBlock.install();
    }

    @Override
    public void capture(VanillaCaptureAdapter blocks, VanillaEntityCapture entities) {
        ShapeBlocks.capture(blocks.registry());
        CarpenterBlocks.capture(blocks.registry());
        CatwalkBlocks.capture(blocks.registry());
        MultipartBlocks.capture(blocks.registry());
        LittleTilesBlocks.capture(blocks.registry());
        BinnieBlocks.capture(blocks.registry());
        FurnitureBlocks.capture(blocks.registry());
        LightingBlocks.capture(blocks.registry());
    }
}
