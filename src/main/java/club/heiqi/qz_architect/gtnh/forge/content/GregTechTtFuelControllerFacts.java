package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTtFuelControllerProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTtFuelResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 三型同用途精确事实；保存仅作观测，配置和资源均不通过整机load重放。 */
final class GregTechTtFuelControllerFacts {
    static final String TT = "tectech.thing.metaTileEntity.multi.base.TTMultiblockBase";
    static final String MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    enum Kind {
        ENGINE(15535, "MTEUniversalChemicalFuelEngine", "universalchemicalfuelengine"),
        REFINERY(15536, "MTENaquadahFuelRefinery", "frf"),
        REACTOR(15537, "MTELargeNaquadahReactor", "nag");
        final int id; final String type, machine;
        Kind(int id, String simple, String machine) { this.id=id; this.type="gregtech.common.tileentities.machines.multi."+simple; this.machine=machine; }
        static Kind find(Object meta) { if(meta!=null) for(Kind k:values()) if(k.type.equals(meta.getClass().getName())) return k; return null; }
    }
    final Kind kind; final Class<?> type; final GregTechMetaFacts.Registry registry;
    final GregTechMetaFacts.Carrier carrier; final Method save, active, parallel;
    final Field pass, cover, safeVoid, parameters, duration, progress, boom, tier;
    final Field parameterObject, inputs, outputs, inputStatus, outputStatus, groups;
    final Field times, basicOutput, lockedFluid;
    GregTechTtFuelControllerFacts(Object prototype) throws ReflectiveOperationException, IOException {
        kind=Kind.find(prototype); if(kind==null) throw gap("未声明的精确型号"); type=prototype.getClass();
        if(!TT.equals(type.getSuperclass().getName())) throw gap("直接父类变化");
        registry=GregTechMetaFacts.registry(prototype,kind.type,kind.id,kind.machine,"TT燃料控制器"); carrier=GregTechMetaFacts.carrier(type);
        String persistedOwner=kind==Kind.ENGINE?TT:kind.type;
        save=method(type,"saveNBTData",persistedOwner,void.class,NBTTagCompound.class);
        method(type,"loadNBTData",persistedOwner,void.class,NBTTagCompound.class);
        parallel=method(type,"getMaxParallelRecipes",kind==Kind.REFINERY?kind.type:MULTI,int.class);
        pass=declared(TT,"ePowerPass",boolean.class,Modifier.PUBLIC); cover=declared(TT,"ePowerPassCover",boolean.class,Modifier.PUBLIC);
        safeVoid=declared(TT,"eSafeVoid",boolean.class,Modifier.PUBLIC); parameters=declared(TT,"eParameters",boolean.class,Modifier.PROTECTED);
        boom=declared(TT,"eDismantleBoom",boolean.class,Modifier.PROTECTED);
        duration=field(type,"mMaxProgresstime",MULTI,int.class); progress=field(type,"mProgresstime",MULTI,int.class);
        active=method(carrier.carrierType,"isActive",GregTechMetaFacts.BASE,boolean.class);
        Class<?> p=nativeClass("tectech.thing.metaTileEntity.multi.base.Parameters");
        parameterObject=field(type,"parametrization",TT,p);
        inputs=declared(p.getName(),"iParamsIn",double[].class,0); outputs=declared(p.getName(),"iParamsOut",double[].class,0);
        groups=declared(p.getName(),"groups",nativeClass("[Ltectech.thing.metaTileEntity.multi.base.Parameters$Group;"),0);
        Class<?> status=nativeClass("[Ltectech.thing.metaTileEntity.multi.base.LedStatus;");
        inputStatus=declared(p.getName(),"eParamsInStatus",status,0); outputStatus=declared(p.getName(),"eParamsOutStatus",status,0);
        tier=kind==Kind.REFINERY?declared(kind.type,"tier",int.class,Modifier.PRIVATE):null;
        times=kind==Kind.REACTOR?declared(kind.type,"times",int.class,Modifier.PROTECTED):null;
        basicOutput=kind==Kind.REACTOR?declared(kind.type,"basicOutput",int.class,Modifier.PROTECTED):null;
        lockedFluid=kind==Kind.REACTOR?declared(kind.type,"lockedFluid",nativeClass("net.minecraftforge.fluids.FluidStack"),Modifier.PROTECTED):null;
    }
    static Field declared(String owner,String name,Class<?> value,int visibility) throws ReflectiveOperationException,IOException {
        Field f=nativeClass(owner).getDeclaredField(name); int flags=f.getModifiers();
        if(f.getType()!=value || Modifier.isStatic(flags) || Modifier.isFinal(flags)!=name.equals("groups") || (flags & (Modifier.PUBLIC|Modifier.PROTECTED|Modifier.PRIVATE))!=visibility) throw gap("只读字段ABI变化："+name);
        f.setAccessible(true); return f;
    }
    void require(ForgeGregTechMachines.Definition d,Object meta) throws IOException {
        registry.published("TT燃料控制器"); if(d==null || d.prototype()!=registry.prototype || d.id!=kind.id) throw gap("固定用途变化");
        Object actual=meta==null?registry.prototype:meta;
        if(actual.getClass()!=type || !GregTechNativeMachineIdentity.matches(kind.id, registry.prototype, actual, kind.machine, (String) call(registry.name,actual))) throw gap("精确运行身份变化");
        carrier.present(actual,kind.id,d.baseType,true,"TT燃料控制器");
        expectedCapacity(actual);
    }
    SemanticValue configuration(Object meta) throws IOException { return GregTechTtFuelControllerProfile.values((Boolean)read(pass,meta),(Boolean)read(cover,meta),(Boolean)read(safeVoid,meta),(Boolean)read(parameters,meta)); }
    static SemanticValue configuration(NBTTagCompound raw) throws IOException {
        for(String key:GregTechTtFuelControllerProfile.ROOTS) if(raw.hasKey(key)&&!raw.hasKey(key,1)) throw gap("配置根需要BYTE："+key);
        return GregTechTtFuelControllerProfile.values(raw.getBoolean("ePass"),raw.getBoolean("ePowerPassCover"),raw.getBoolean("eVoid"),!raw.hasKey("eParam")||raw.getBoolean("eParam"));
    }
    static void requireDefault(SemanticValue value) throws IOException {
        String problem=GregTechTtFuelControllerProfile.INSTANCE.validate(value); if(!problem.isEmpty()) throw gap(problem);
        if(!GregTechTtFuelControllerProfile.defaults().equals(value)) throw gap("开关已完整保留；原生没有独立正常setter，本版仅恢复默认配置");
    }
    int expectedCapacity(Object meta) throws IOException {
        if(meta==null || meta.getClass()!=type) throw gap("容量精确类型变化");
        int expected=1;
        if(tier!=null) { int value=(Integer)read(tier,meta); if(value < -1 || value > 4) throw gap("精炼结构tier不在-1/0..4"); expected=4*Math.max(1,value); }
        if((Integer)call(parallel,meta)!=expected) throw gap("原生容量偏离固定tier公式");
        return expected;
    }
    static boolean resourceRoot(String key) { return GregTechTtFuelResourceProfile.ROOTS.contains(key)||key.startsWith("mOutputItem")||key.startsWith("mOutputFluid"); }
    static NBTTagCompound evidence(NBTTagCompound raw) {
        NBTTagCompound result=new NBTTagCompound(); for(Object key:raw.func_150296_c()) { String root=(String)key; if(resourceRoot(root)) result.setTag(root,raw.getTag(root).copy()); } return result;
    }
    NBTTagCompound snapshot(Object meta) throws IOException {
        if(meta==null || meta.getClass()!=type) throw gap("资源精确类变化");
        NBTTagCompound raw=new NBTTagCompound(); call(save,meta,raw);
        Object tile=call(carrier.base,meta);
        raw.setBoolean("mActive",tile!=null && (Boolean)call(active,tile));
        return evidence(raw);
    }
    void requireColdLive(Object meta) throws IOException {
        requireCold(snapshot(meta));
        Object p=read(parameterObject,meta); if(p==null) throw gap("参数对象缺席");
        double[] in=(double[])read(inputs,p),out=(double[])read(outputs,p); Object[] gs=(Object[])read(groups,p);
        if(in==null||out==null||in.length!=20||out.length!=20||gs==null||gs.length!=10) throw gap("参数数组布局变化");
        for(int i=0;i<20;i++) if(in[i]!=0D||out[i]!=0D) throw gap("非零或NaN参数已有typed证据，当前仅空参数恢复");
        for(Object g:gs) if(g!=null) throw gap("三型出现未声明参数组");
        for(Field f:new Field[]{inputStatus,outputStatus}) { Object[] statuses=(Object[])read(f,p); if(statuses==null||statuses.length!=20) throw gap("参数LED布局变化"); for(Object s:statuses) if(!(s instanceof Enum)||!"STATUS_UNUSED".equals(((Enum<?>)s).name())) throw gap("参数LED运行状态需要保留"); }
    }
    void requireCold(NBTTagCompound raw) throws IOException {
        requireSourceStructure(raw);
        zeroInt(raw,"mMaxProgresstime"); zeroInt(raw,"mProgresstime"); falseByte(raw,"mActive"); falseByte(raw,"eBoom");
        if(kind==Kind.REACTOR) {
            int t=integer(raw,"mTimes"); if(t!=0&&t!=1) throw gap("反应堆times不是冷态0/1，资源已保留");
            zeroInt(raw,"mbasicOutput"); zeroInt(raw,"mLockedFluidAmount");
            if(raw.hasKey("mLockedFluidName")&&(!raw.hasKey("mLockedFluidName",8)||!raw.getString("mLockedFluidName").isEmpty())) throw gap("锁定流体资源非空或类型异常");
        }
        for(Object key:raw.func_150296_c()) { String k=(String)key;
            if(k.equals("mOutputItemsLength")||k.equals("mOutputFluidsLength")) zeroInt(raw,k);
            else if(k.startsWith("mOutputItem")||k.startsWith("mOutputFluid")) throw gap("完整待产物原根已保留");
        }
        parameters(raw);
    }
    // mTier属于结构sourceproperty，不归配置或资源writer；缺根按原生load为0。
    void requireSourceStructure(NBTTagCompound raw) throws IOException {
        if(kind==Kind.REFINERY) { int value=integer(raw,"mTier"); if(value < -1 || value > 4) throw gap("来源精炼结构mTier不在-1/0..4"); }
    }
    private static int integer(NBTTagCompound raw,String key) throws IOException { if(raw.hasKey(key)&&!raw.hasKey(key,3)) throw gap("需要INT："+key); return raw.getInteger(key); }
    private static void zeroInt(NBTTagCompound raw,String key) throws IOException { if(integer(raw,key)!=0) throw gap("非零或负运行/资产根已保留："+key); }
    private static void falseByte(NBTTagCompound raw,String key) throws IOException { if(raw.hasKey(key)&&!raw.hasKey(key,1)) throw gap("需要BYTE："+key); if(raw.getBoolean(key)) throw gap("活动运行状态已保留："+key); }
    private static void parameters(NBTTagCompound raw) throws IOException {
        // 旧三compound同时存在时原生优先读旧值；新旧原证据都保留，不抹掉被遮蔽资料。
        for(String root:new String[]{"eParamsIn","eParamsOut","eParamsB","eParamsInD","eParamsOutD","eParamsInS","eParamsOutS","parameters"}) {
            if(!raw.hasKey(root)) continue; if(!raw.hasKey(root,10)) throw gap("参数根需要COMPOUND："+root);
            NBTTagCompound values=raw.getCompoundTag(root);
            if(root.equals("parameters")) { if(!values.hasNoTags()) throw gap("未定义参数的完整原段已保留"); continue; }
            for(Object key:values.func_150296_c()) {
                String index=(String)key; int i; try { i=Integer.parseInt(index); } catch(NumberFormatException bad) { throw gap("未知参数键已保留"); }
                if(i<0||i>=20||!Integer.toString(i).equals(index)) throw gap("未知参数索引已保留");
                if(root.endsWith("D")) { if(!values.hasKey(index,6)||values.getDouble(index)!=0D) throw gap("非零/NaN或坏类型参数已保留"); }
                else if(root.endsWith("S")||root.equals("eParamsB")) { if(!values.hasKey(index,1)||values.getByte(index)!=0) throw gap("非空参数LED/旧浮点标识已保留"); }
                else if(!values.hasKey(index,3)||values.getInteger(index)!=0) throw gap("非空旧参数已保留");
            }
        }
    }
    void requireTarget(SemanticValue state) throws IOException {
        SemanticValue v=SemanticFields.get(SemanticFields.get(state,"resources"),GregTechTtFuelResourceProfile.KEY);
        if(v==null) throw gap("目标缺少完整TT资源证据"); NBTTagCompound raw=ForgeSemanticNbt.compound(v);
        if(!v.equals(ForgeSemanticNbt.project(raw))) throw gap("TT资源typed往返变化");
        for(Object key:raw.func_150296_c()) if(!resourceRoot((String)key)) throw gap("资源段存在未知根");
        requireCold(raw);
        // 旧properties中同根资产也独立检查，避免目标资源段被空值遮蔽。
        SemanticValue properties=SemanticFields.get(state,"properties");
        if(properties!=null) { NBTTagCompound source=ForgeSemanticNbt.compound(properties); requireSourceStructure(source); requireCold(evidence(source)); }
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap("TT燃料控制器："+problem); }
}
