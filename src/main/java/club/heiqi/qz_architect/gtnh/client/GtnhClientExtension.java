package club.heiqi.qz_architect.gtnh.client;

import club.heiqi.qz_architect.client.extension.ArchitectClientExtension;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.MalisisDoorsAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.MalisisDoorsResources;
import club.heiqi.qz_architect.gtnh.client.appearance.GregTechBlockAppearance;
import club.heiqi.qz_architect.gtnh.client.appearance.GregTechBlockResources;
import club.heiqi.qz_architect.gtnh.forge.ContentMod;

public final class GtnhClientExtension implements ArchitectClientExtension {
    private boolean available;
    private boolean gregtechBlocks;
    private boolean gregtech;
    public void initialize() {
        available = cpw.mods.fml.common.Loader.isModLoaded("malisisdoors");
        gregtech = ContentMod.GREG_TECH.supportedHost();
        gregtechBlocks = gregtech || ContentMod.GREG_TECH_BLOCKS_ONLY.supportedHost();
        if (available) club.heiqi.qz_architect.client.PreviewStructures.register(GtnhPreviewStructures::new);
        if (gregtechBlocks) {
            GregTechBlockResources.install();
        }
        if (gregtech) {
            // 首轮图集拼接前声明纹理与CPU模型资源，投影工作台随后只消费快照。
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechEntityAppearance.install();
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechEffectResources.install();
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechMachineResources.install();
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechActiveCasingResources.install();
        }
    }
    public void appearance(VanillaBlockAppearance models) {
        if (ContentMod.ENDER_IO.supportedHost()) {
            club.heiqi.qz_architect.gtnh.client.appearance.EnderIOAppearance.install(models);
        }
        for (String identity : club.heiqi.qz_architect.gtnh.forge.content.EtFuturumBlockContent.identities())
            models.registry().register(identity,
                club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumDecorativeBlocks.PROVIDER, null, models::vanilla);
        if (available) MalisisDoorsAppearance.install(models);
        if (gregtechBlocks) {
            GregTechBlockAppearance.install(models);
        }
        if (gregtech) {
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechActiveCasingAppearance.install(models);
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechPadAppearance.install(models);
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechOreAppearance.install(models);
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechMaterialBlockAppearance.install(models);
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechFrameAppearance.install(models);
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechEffectAppearance.install(models);
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechMachineAppearance.install(models);
        }
    }
    public void publishResources() {
        if (available) MalisisDoorsResources.publish();
        if (gregtechBlocks && !gregtech) {
            GregTechBlockResources.publish();
        }
        if (gregtech) {
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechEffectResources.publish();
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechMachineResources.publish();
            club.heiqi.qz_architect.gtnh.client.appearance.GregTechActiveCasingResources.publish();
        }
    }
    public long revision() {
        long revision = available ? MalisisDoorsResources.revision() : 0;
        if (gregtechBlocks) {
            revision = Math.addExact(revision, GregTechBlockResources.revision());
        }
        if (gregtech) {
            revision = Math.addExact(revision, club.heiqi.qz_architect.gtnh.client.appearance.GregTechEffectResources.revision());
            revision = Math.addExact(revision, club.heiqi.qz_architect.gtnh.client.appearance.GregTechMachineResources.optionsRevision());
            revision = Math.addExact(revision, club.heiqi.qz_architect.gtnh.client.appearance.GregTechActiveCasingResources.revision());
        }
        return revision;
    }
}
