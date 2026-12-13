package club.heiqi.qz_architect.gtnh.forge.content;

import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.world.WorldServer;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechChannel;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 旧版 GT 只有两段各 16 位的全服地址，私有段也不按玩家隔离。 */
final class GregTechLegacyChannels implements ForgeBlockContent.ConnectionCheck {
    // 宿主线程串行登记。只向同时在途的调查广播占用，先完成的作业释放后也不能复用旧调查。
    private static final BitSet RESERVED = new BitSet();
    private static final Set<BitSet> ACTIVE = Collections.newSetFromMap(new IdentityHashMap<>());
    private final BitSet conflicts = (BitSet) RESERVED.clone();
    private final BitSet held = new BitSet();
    private final GregTechChannelSurvey survey;

    GregTechLegacyChannels(GregTechCoverContent.Snapshot covers, WorldServer world) {
        survey = new GregTechChannelSurvey(covers, world, null);
        ACTIVE.add(conflicts);
    }

    static boolean required(SemanticValue state) {
        SemanticValue covers = SemanticFields.get(state, "covers");
        if (covers == null || covers.type != SemanticValue.Type.PROPERTIES) return false;
        for (SemanticValue cover : covers.propertyValues().values()) {
            if (legacy(cover)) return true;
        }
        return false;
    }

    private static boolean legacy(SemanticValue cover) {
        return GregTechChannel.network(SemanticFields.text(cover, "profile")) == GregTechChannel.LEGACY;
    }

    static int frequency(SemanticValue config) {
        return SemanticFields.integer(config, "frequency", 0) + (SemanticFields.flag(config, "private_channel") ? 65536 : 0);
    }

    @Override public boolean ready(SemanticValue state, long deadline) throws ForgeBlockContent.HostEncodingGap {
        if (!survey.advance(deadline, 0)) return false;
        for (SemanticValue cover : SemanticFields.get(state, "covers").propertyValues().values()) {
            if (!legacy(cover)) continue;
            int address = frequency(SemanticFields.get(cover, "configuration"));
            if (held.get(address)) continue;
            if (!survey.available(address) || conflicts.get(address)) {
                throw new ForgeBlockContent.HostEncodingGap("传统无线频道已被占用或无法确认空闲，请换用新实例");
            }
            held.set(address);
            RESERVED.set(address);
            for (BitSet concurrent : ACTIVE) concurrent.set(address);
        }
        return true;
    }

    @Override public void close() {
        ACTIVE.remove(conflicts);
        RESERVED.andNot(held);
        held.clear();
        survey.close();
    }
}
