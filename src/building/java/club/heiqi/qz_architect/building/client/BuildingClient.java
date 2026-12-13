package club.heiqi.qz_architect.building.client;

import club.heiqi.qz_architect.building.client.binnie.BinnieAppearance;
import club.heiqi.qz_architect.building.client.carpenter.CarpenterAppearance;
import club.heiqi.qz_architect.building.client.catwalks.CatwalkAppearance;
import club.heiqi.qz_architect.building.client.chisel.ChiselAppearance;
import club.heiqi.qz_architect.building.client.furniture.FurnitureAppearance;
import club.heiqi.qz_architect.building.client.lighting.LightingAppearance;
import club.heiqi.qz_architect.building.client.littletiles.LittleTilesAppearance;
import club.heiqi.qz_architect.building.client.materials.MaterialsAppearance;
import club.heiqi.qz_architect.building.client.multipart.MultipartAppearance;
import club.heiqi.qz_architect.building.client.shape.ShapeAppearance;
import club.heiqi.qz_architect.building.material.DecorativeFamily;
import club.heiqi.qz_architect.building.ztones.ZtonesBlocks;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.extension.ArchitectClientExtension;

public final class BuildingClient implements ArchitectClientExtension {
    private final ShapeAppearance shapes = new ShapeAppearance();
    private ChiselAppearance chisel;
    private long revision;

    @Override
    public void initialize() {
        DecorativeAssist.install();
        shapes.initialize();
    }

    @Override
    public void appearance(VanillaBlockAppearance models) {
        for (DecorativeFamily family : ZtonesBlocks.active()) {
            models.registry().register(family.identity, family.provider, null, models::vanilla);
        }
        if (chisel == null) chisel = ChiselAppearance.bind();
        if (chisel != null) chisel.install(models);
        shapes.install(models);
        CarpenterAppearance.install(models);
        CatwalkAppearance.install(models);
        MultipartAppearance.install(models);
        LittleTilesAppearance.install(models);
        BinnieAppearance.install(models);
        FurnitureAppearance.install(models);
        LightingAppearance.install(models);
        MaterialsAppearance.install(models);
    }

    @Override
    public void publishResources() {
        if (chisel != null && chisel.publishResources()) revision++;
    }

    @Override
    public long revision() {
        return revision;
    }
}
