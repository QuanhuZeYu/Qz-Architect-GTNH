package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import club.heiqi.qz_architect.core.content.ContentRegistry;
import club.heiqi.qz_architect.core.content.RecordRef;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.NbtSnapshot;
import club.heiqi.qz_architect.platform.forge.content.VanillaCaptureAdapter;
import net.minecraft.nbt.NBTTagCompound;

/** basic 与共享 MTE 表使用同一捕获链，身份来自宿主线程确认的命名原型。 */
public final class GregTechCaptureAdapter {
    private GregTechCaptureAdapter() {}
    public static void register(ContentRegistry<VanillaCaptureAdapter.Capability> capture) {
        club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent content = club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.snapshot();
        ForgeGregTechMachines machines = ForgeGregTechMachines.from(content);
        capture.register(ForgeGregTechMachines.HOST, "qz:gregtech", null, (cell, assembler) -> {
            if (cell.nbt == null) return null;
            NBTTagCompound data = NbtSnapshot.decode(cell.nbt);
            // machineName 保持宿主采集的 canonical；消歧只消费已固定的映射和已准入来源。
            String name = machines.sourceNameBound(cell.machineName, data);
            String contract = machines.contractBound(name);
            if (contract == null) contract = club.heiqi.qz_architect.gtnh.content.gregtech.GregTechContracts.META_TILE;
            club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.Adapter selected = content.adapter(contract);
            if (!(selected instanceof ForgeGregTechMachines)) return null;
            // 沿所属MTE语义交付单项拒绝，完整来源仍经下方remaining保存。
            SemanticValue state = name == null ? ((ForgeGregTechMachines) selected).sourceGapBound(cell.machineName, data)
                : ((ForgeGregTechMachines) selected).captureBound(name, data, cell.inventorySlots, true, cell.observations);
            if (state == null) return null;
            state = GregTechCoverContent.validateCaptureInstanceFacts(state, cell.observations, ((ForgeGregTechMachines) selected).coverTable());
            state = GregTechTargetEndpointBinding.captureState(state, data, cell.observations);
            state = GregTechChannelSurvey.attach(state, cell.observations);
            RecordRef ref = assembler.content(contract, state);
            // 完整来源独立保留；正式配置、资源与六侧状态由内容职责解释。
            VanillaCaptureAdapter.remaining(cell, assembler, cell.nbt);
            return ref;
        });
    }
}
