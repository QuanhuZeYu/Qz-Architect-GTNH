package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines.cause;

import java.io.IOException;

import net.minecraft.tileentity.TileEntity;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生载体保护依赖本用途Definition固定的发布事实，独立于可替换的Binding。 */
final class GregTechResourceCarrierChecks {
    private GregTechResourceCarrierChecks() {}

    static void require(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        requireLongDistance(definition, tile);
        requireMuffler(definition, tile);
        requireCompressedInput(definition, tile);
        requireMultiInput(definition, tile);
        requireHumongous(definition, tile);
        requireEnergyHatch(definition, tile);
        requireEnergyMode(definition, tile);
        requireBufferFamily(definition, tile);
    }

    private static void requireLongDistance(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechLongDistanceBinding.supported(definition.prototype())) try {
            if (definition.longDistanceFacts == null)
                throw new ForgeBlockContent.HostEncodingGap("长距端点移除前缺固定本地事实");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            definition.longDistanceFacts.shape(meta, false);
            // 活动配对属于原生载体，不能由公开替换的配置Binding移除保护。
            definition.longDistanceFacts.requireNoActivePair(meta);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("长距本地端点移除资格读取失败", cause(failure));
        }
    }

    private static void requireMuffler(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechHatchBindings.mufflerPrototype(definition.prototype())) try {
            GregTechHatchBindings.mufflerNativeAvailable(definition, tile.getClass().getMethod("getMetaTileEntity").invoke(tile));
        } catch (ReflectiveOperationException failure) {
            throw new IOException("Muffler移除前原生零资源核对失败", cause(failure));
        }
    }

    private static void requireCompressedInput(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechCompressedInputBinding.supported(definition.prototype())) try {
            if (definition.compressedInput == null)
                throw new ForgeBlockContent.HostEncodingGap("压缩总线移除缺固定资源事实");
            definition.compressedInput.read(tile.getClass().getMethod("getMetaTileEntity").invoke(tile));
        } catch (ReflectiveOperationException failure) {
            throw new IOException("压缩总线移除布局读取失败", cause(failure));
        }
    }

    private static void requireMultiInput(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechMultiInputBinding.supported(definition.prototype())) try {
            if (definition.multiInput == null)
                throw new ForgeBlockContent.HostEncodingGap("MultiInput移除前缺固定布局事实");
            definition.multiInput.read(tile.getClass().getMethod("getMetaTileEntity").invoke(tile));
        } catch (ReflectiveOperationException failure) {
            throw new IOException("MultiInput移除前原生布局读取失败", cause(failure));
        }
    }

    private static void requireHumongous(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechHatchBindings.humongous(definition.prototype())) try {
            if (definition.inputFacts == null || definition.fluidTank == null)
                throw new ForgeBlockContent.HostEncodingGap("Humongous移除前缺少固定布局/Tank");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            definition.inputFacts.shape(meta);
            definition.fluidTank.stored(meta);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("Humongous移除前布局核对失败", cause(failure));
        }
    }

    private static void requireEnergyHatch(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechHatchBindings.energyHatch(definition)) try {
            GregTechHatchBindings.energyNativeAvailable(definition, tile.getClass().getMethod("getMetaTileEntity").invoke(tile));
            definition.energyStore.raw(tile);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("能源仓移除前原生布局检查失败", cause(failure));
        }
    }

    private static void requireEnergyMode(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechEnergyModeBindings.supported(definition.prototype())) try {
            if (definition.modeFacts == null || definition.energyStore == null)
                throw new ForgeBlockContent.HostEncodingGap("能源模式移除前固定布局/EU事实不可用，保留来源");
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            definition.modeFacts.shape(meta);
            definition.energyStore.raw(tile);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("能源模式移除前底层库存核对失败", cause(failure));
        }
    }

    private static void requireBufferFamily(ForgeGregTechMachines.Definition definition, TileEntity tile) throws IOException {
        if (GregTechBufferBinding.supported(definition.prototype()) && definition.bufferFacts == null)
            throw new ForgeBlockContent.HostEncodingGap("Buffer移除前固定ABI不可用，保留原资料");
        if (GregTechDistributorBinding.supported(definition.prototype()) && definition.distributorFacts == null)
            throw new ForgeBlockContent.HostEncodingGap("Distributor移除前小配置ABI不可用，保留原资料");
        if (GregTechRegulatorBinding.supported(definition.prototype()) && definition.regulatorFacts == null)
            throw new ForgeBlockContent.HostEncodingGap("Regulator移除前固定模板/目标ABI不可用，保留原资料");
        if (definition.filterFacts != null || definition.bufferFacts != null) try {
            // 已知保留位不是可退还实物；完整替换也不能默默清掉异常保留资料。
            Object meta = tile.getClass().getMethod("getMetaTileEntity").invoke(tile);
            if (definition.filterFacts != null)
                definition.filterFacts.nativeAvailable(meta);
            if (definition.bufferFacts != null)
                definition.bufferFacts.nativeAvailable(meta);
            if (definition.distributorFacts != null)
                definition.distributorFacts.read(meta);
            if (definition.regulatorFacts != null)
                definition.regulatorFacts.nativeAvailable(meta);
        } catch (ReflectiveOperationException failure) {
            throw new IOException("Buffer族移除前保留位检查失败", cause(failure));
        }
    }
}
