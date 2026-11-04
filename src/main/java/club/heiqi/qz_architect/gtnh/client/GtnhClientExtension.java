package club.heiqi.qz_architect.gtnh.client;

import club.heiqi.qz_architect.client.extension.ArchitectClientExtension;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.MalisisDoorsAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.MalisisDoorsResources;

public final class GtnhClientExtension implements ArchitectClientExtension {
    private boolean available;
    public void initialize() { available = cpw.mods.fml.common.Loader.isModLoaded("malisisdoors"); if (available) club.heiqi.qz_architect.client.PreviewStructures.register(GtnhPreviewStructures::new); }
    public void appearance(VanillaBlockAppearance models) { if (available) MalisisDoorsAppearance.install(models); }
    public void publishResources() { if (available) MalisisDoorsResources.publish(); }
    public long revision() { return available ? MalisisDoorsResources.revision() : 0; }
}
