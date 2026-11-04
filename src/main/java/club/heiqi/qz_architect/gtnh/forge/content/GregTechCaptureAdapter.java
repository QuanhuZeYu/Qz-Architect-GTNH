package club.heiqi.qz_architect.gtnh.forge.content;

import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;

/** basic 与共享 MTE 表使用同一捕获链，身份来自宿主线程确认的命名原型。 */
public final class GregTechCaptureAdapter {
    private GregTechCaptureAdapter() {}
    public static void register(ContentRegistry<VanillaCaptureAdapter.Capability> capture) {
        capture.register(ForgeGregTechMachines.HOST, "qz:gregtech", null, (cell, assembler) -> {
            String contract = GregTechMetaContent.contract(cell.machineName);
            if (contract == null || cell.nbt == null) return null;
            SemanticValue state = GregTechMetaContent.capture(cell.machineName, NbtSnapshot.decode(cell.nbt), cell.inventorySlots);
            if (state == null) return null;
            RecordRef ref = assembler.content(contract, state);
            // 完整来源独立保留；正式配置、资源与六侧状态由内容职责解释。
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return ref;
        });
    }
}
