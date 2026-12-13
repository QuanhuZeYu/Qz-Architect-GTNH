package club.heiqi.qz_architect.gtnh.content;

import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts;
import club.heiqi.qz_architect.gtnh.content.malisisdoors.MalisisDoorsContracts.Definition;
import club.heiqi.qz_architect.core.content.ContentSemantics;

/** 内容规则随 Qz 核心加载，原模组的存在性只约束宿主输出能力。 */
public final class GtnhContentSemantics implements club.heiqi.qz_architect.core.content.ContentSemanticsProvider {

    public GtnhContentSemantics() {}

    public void install() {
        club.heiqi.qz_architect.gtnh.content.enderio.conduit.ConduitSemantics.install();
        club.heiqi.qz_architect.gtnh.content.enderio.machine.MachineSemantics.install();
        club.heiqi.qz_architect.gtnh.content.enderio.channel.TransceiverSemantics.install();
        club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumBoats.install();
        club.heiqi.qz_architect.gtnh.content.etfuturum.EtFuturumDecorativeBlocks.install();
        ContentSemantics.Capability capability = new GtnhStructuredContentSemantics();
        for (Definition definition : MalisisDoorsContracts.definitions())
            if (!definition.contract.startsWith("minecraft:"))
                ContentSemantics.register(definition.contract, "qz:malisisdoors", null, capability);
        ContentSemantics.register(GregTechContracts.BASIC_MACHINE, "qz:gregtech", null, capability);
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaSemantics.install();
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEntitySemantics.install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechEffectSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechPadSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechOreSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMaterialBlockSemantics().install();
        new club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics().install();
        installFrames();
    }

    /** 各盖板依赖先准备并核对所有者，全部通过后才发布下一份纯能力。 */
    private static void installFrames() {
        String identity = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.CONTRACT;
        String provider = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.PROVIDER;
        ContentSemantics.register(identity, provider, null,
            club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.prepare(
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.snapshot()));
        club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles.registerDependent(
            identity, provider, null, next -> {
                if (!provider.equals(ContentSemantics.provider(identity)))
                    throw new IllegalStateException("GT框架盖板更新不能覆盖已接管的纯能力：" + identity);
                club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics prepared =
                    club.heiqi.qz_architect.gtnh.content.gregtech.GregTechFrameSemantics.prepare(next);
                return () -> ContentSemantics.register(identity, provider, provider, prepared);
            });
    }
}
