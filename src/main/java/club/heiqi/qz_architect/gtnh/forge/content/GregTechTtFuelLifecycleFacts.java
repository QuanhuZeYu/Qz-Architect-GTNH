package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;

/** 三台TT同用途移除资格；不借用15300身份，不改写原生爆炸状态。 */
final class GregTechTtFuelLifecycleFacts {
    private final GregTechTtFuelControllerFacts source;
    private final GregTechControllerOwners owners;
    private final Method energy;
    private final Field voltages;
    GregTechTtFuelLifecycleFacts(GregTechTtFuelControllerFacts source) throws ReflectiveOperationException,IOException {
        this.source=source; owners=new GregTechControllerOwners(source.carrier,"TT燃料控制器");
        method(source.type,"onRemoval",GregTechTtFuelControllerFacts.TT,void.class);
        Method first=method(source.type,"onFirstTick",GregTechTtFuelControllerFacts.TT,void.class,nativeClass("gregtech.api.interfaces.tileentity.IGregTechTileEntity"));
        if(!java.lang.reflect.Modifier.isFinal(first.getModifiers())) throw GregTechTtFuelControllerFacts.gap("TT首次tick不再final");
        method(source.type,"onBlockDestroyed",GregTechMetaFacts.META,void.class);
        energy=method(source.type,"getEUVar",GregTechMetaFacts.META,long.class);
        String values="gregtech.api.enums.GTValues"; voltages=staticField(nativeClass(values),"V",values,long[].class);
    }
    Object controller(TileEntity tile) throws IOException {
        if(tile==null||tile.getClass()!=source.carrier.carrierType) throw GregTechTtFuelControllerFacts.gap("生命周期载体类型变化");
        Object meta=call(source.carrier.meta,tile);
        if(meta==null||meta==source.registry.prototype||meta.getClass()!=source.type||!GregTechNativeMachineIdentity.matches(source.kind.id, source.registry.prototype, meta, source.kind.machine, (String) call(source.registry.name,meta))) throw GregTechTtFuelControllerFacts.gap("生命周期精确身份变化");
        source.registry.published("TT燃料控制器"); return meta;
    }
    private void safe(Object meta) throws IOException {
        long[] v=(long[])read(voltages,null); if(v==null||v.length<=3||v[3]<=0) throw GregTechTtFuelControllerFacts.gap("拆机电压阈值变化");
        if((Boolean)read(source.pass,meta)&&(Long)call(energy,meta)>v[3] || (Boolean)read(source.boom,meta)&&(Integer)read(source.duration,meta)>0) throw GregTechTtFuelControllerFacts.gap("现场状态可能触发TT拆除爆炸");
        // 先核真实爆炸门槛，再核更窄的已付资源冷态；不以chunk暂未加载放宽移除。
        source.requireColdLive(meta); GregTechTtFuelControllerFacts.requireDefault(source.configuration(meta));
    }
    void preflightRemoval(ForgeGregTechMachines.Definition d,TileEntity tile) throws IOException {
        Object meta=controller(tile); source.require(d,meta); owners.preflightRemoval(tile,meta,source.kind.id,d.baseType); safe(meta);
    }
    void prepareNew(ForgeGregTechMachines.Definition d,TileEntity tile,EntityPlayer actor) throws IOException {
        Object meta=controller(tile); source.require(d,meta); safe(meta); owners.prepareNew(tile,meta,source.kind.id,d.baseType,actor);
    }
}
