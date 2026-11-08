package club.heiqi.qz_architect.gtnh.client.appearance;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.ISBRWorldContext;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechBuckBinding;

/** 原Buck无mTextures矩阵；只读原生静态图层，再交自有LayerMatrix/cube。 */
@SideOnly(Side.CLIENT)
final class GregTechBuckTextures {
    private static final Map<ForgeGregTechMachines.Definition,Model> MODELS=new WeakHashMap<>();
    private static long resourceRevision=Long.MIN_VALUE;
    private GregTechBuckTextures(){}
    static boolean matches(ForgeGregTechMachines.Definition definition){return definition!=null&&!definition.pipe&&GregTechBuckBinding.supported(definition.prototype());}
    static synchronized IntFunction<List<GregTechMachineTextures.Layer>> prepare(ForgeGregTechMachines.Definition definition,SemanticValue state,int color,int front){
        if(!matches(definition)||color < -1||color>15||front<0||front>5)throw gap("Buck身份、染色或front不符");
        String invalid=GregTechBuckProfile.INSTANCE.validate(GregTechMetaProfiles.values(state,GregTechBuckProfile.ID),state);if(!invalid.isEmpty())throw gap(invalid);
        final int tier;try{tier=GregTechBuckBinding.requireAppearance(definition);}catch(IOException unavailable){throw gap(unavailable.getMessage());}
        SemanticValue allowed=SemanticFields.get(state,"work_allowed");if(allowed!=null&&allowed.type!=SemanticValue.Type.BOOLEAN)throw gap("Buck工作许可须为BOOLEAN");
        boolean work=allowed==null||allowed.bits()!=0;long revision=GregTechMachineResources.revision();
        if(resourceRevision!=revision){MODELS.clear();resourceRevision=revision;}
        Model model=MODELS.get(definition);if(model==null){model=new Model(definition.prototype(),tier,revision);MODELS.put(definition,model);}Model fixed=model;
        return side->{if(side<0||side>5)throw gap("Buck材质面越界");return fixed.layers(side==front?(work?1:0):side==(front^1)?2:work?3:2,color+1,side);};
    }
    private static final class Model {
        final long revision;final GregTechMachineTextures.LayerMatrix layers;
        Model(Object prototype,int tier,long revision){
            this.revision=revision;Object[][][] textures=new Object[4][17][];
            try{
                Class<?> type=prototype.getClass(),texture=ITexture.class;String owner=GregTechBuckBinding.TYPE;
                if(!owner.equals(type.getName())||!"gregtech.api.metatileentity.implementations.MTETieredMachineBlock".equals(type.getSuperclass().getName()))throw gap("Buck精确父链变化");
                require(type,"getTexture",owner,ITexture[].class,IGregTechTileEntity.class,ForgeDirection.class,ForgeDirection.class,int.class,boolean.class,boolean.class);
                require(type,"getTextureSet",owner,ITexture[][][].class,ITexture[].class);
                require(type,"renderInWorld","gregtech.api.metatileentity.CommonMetaTileEntity",boolean.class,ISBRWorldContext.class);
                require(type,"getCollisionBoundingBoxFromPool","gregtech.api.metatileentity.CommonMetaTileEntity",AxisAlignedBB.class,World.class,int.class,int.class,int.class);
                if(hasType(type,"gregtech.common.render.IMTERenderer")||hasType(type,"com.gtnewhorizon.structurelib.alignment.IAlignmentProvider"))throw gap("Buck存在额外原生几何能力");
                if(type.getField("mTextures").get(prototype)!=null||type.getField("mTier").getByte(prototype)!=tier)throw gap("Buck空矩阵或等级事实变化");
                Class<?> icons=Class.forName("gregtech.api.enums.Textures$BlockIcons",false,type.getClassLoader());
                Object[][] casings=(Object[][])icons.getField("MACHINE_CASINGS").get(null);
                Object[] input=(Object[])icons.getField("OVERLAYS_ENERGY_IN_MULTI_16A").get(null),output=(Object[])icons.getField("OVERLAYS_ENERGY_OUT_MULTI_16A").get(null);
                // tier13精确取索引14；原生数组有该图层才能发布，不能降档或套HiAmp的12行。
                if(casings==null||tier>=casings.length||casings[tier]==null||casings[tier].length!=17||input==null||output==null||tier+1>=input.length||tier+1>=output.length)throw gap("Buck机壳或tier+1图层索引缺席");
                Object[] overlays={own(type,"BUCK",texture),own(type,"BUCK_ACTIVE",texture),input[tier+1],output[tier+1]};
                for(int row=0;row<4;row++)for(int color=0;color<17;color++){
                    if(casings[tier][color]==null||overlays[row]==null)throw gap("Buck原生图层未注册");
                    textures[row][color]=new Object[]{casings[tier][color],overlays[row]};
                }
            }catch(ReflectiveOperationException|SecurityException|LinkageError unavailable){throw gap("Buck只读图层ABI不可用："+unavailable.getClass().getSimpleName());}
            layers=new GregTechMachineTextures.LayerMatrix(textures,result->{if(result.isEmpty()||revision!=GregTechMachineResources.revision())throw gap("Buck可见图层或资源代次失效");});
        }
        synchronized List<GregTechMachineTextures.Layer> layers(int row,int color,int side){if(revision!=GregTechMachineResources.revision())throw gap("资源代次变化，等待Buck重编译");return layers.layers(row,color,side);}
    }
    private static Object own(Class<?> type,String name,Class<?> texture)throws ReflectiveOperationException{
        Field field=type.getDeclaredField(name);if(field.getType()!=texture||!Modifier.isPrivate(field.getModifiers())||!Modifier.isStatic(field.getModifiers()))throw gap("Buck静态图层声明变化");field.setAccessible(true);return field.get(null);
    }
    private static void require(Class<?> type,String name,String owner,Class<?> result,Class<?>...parameters)throws ReflectiveOperationException{java.lang.reflect.Method method=type.getMethod(name,parameters);if(!owner.equals(method.getDeclaringClass().getName())||method.getReturnType()!=result)throw gap("Buck材质声明变化："+name);}
    private static boolean hasType(Class<?> type,String name){if(type==null)return false;if(type.getName().equals(name)||hasType(type.getSuperclass(),name))return true;for(Class<?> contract:type.getInterfaces())if(hasType(contract,name))return true;return false;}
    private static VanillaBlockAppearance.Unavailable gap(String reason){return new VanillaBlockAppearance.Unavailable("GT Buck外观："+reason);}
}
