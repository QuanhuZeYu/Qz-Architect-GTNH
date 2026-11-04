package club.heiqi.qz_architect.gtnh.client;

import club.heiqi.qz_architect.client.extension.ArchitectClientExtension;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.MalisisDoorsAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.MalisisDoorsResources;
import club.heiqi.qz_architect.gtnh.client.appearance.GregTechBlockAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.GregTechBlockResources;

public final class GtnhClientExtension implements ArchitectClientExtension {
    private boolean available;
    private boolean gregtech;
    public void initialize() {
        available = cpw.mods.fml.common.Loader.isModLoaded("malisisdoors");
        gregtech = cpw.mods.fml.common.Loader.isModLoaded("gregtech");
        if (available) club.heiqi.qz_architect.client.PreviewStructures.register(GtnhPreviewStructures::new);
        if (gregtech) GregTechBlockResources.install();
    }
    public void appearance(VanillaBlockAppearance models) {
        if (available) MalisisDoorsAppearance.install(models);
        if (gregtech) GregTechBlockAppearance.install(models);
    }
    public void publishResources() {
        if (available) MalisisDoorsResources.publish();
        if (gregtech) GregTechBlockResources.publish();
    }
    public long revision() {
        return Math.addExact(available ? MalisisDoorsResources.revision() : 0,
            gregtech ? GregTechBlockResources.revision() : 0);
    }
}
