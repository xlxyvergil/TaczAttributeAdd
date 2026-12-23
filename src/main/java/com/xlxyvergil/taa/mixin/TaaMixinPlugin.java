package com.xlxyvergil.taa.mixin;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * 配置级兼容门控：Arcana (modid {@code taczexpands}) 1.1.7 在
 * {@code AttachmentDataUtils.getAmmoCountWithAttachment} 里对两处 {@code GunData.getAmmoAmount()}
 * 和 {@code getExtendedMagAmmoAmount()} 使用 {@code @Redirect}。标准 Redirect 不能与
 * {@code @WrapOperation} 在同一调用点叠加，因此检测到 Arcana 时在应用前停用本模组的原生取值点混入，
 * 并只在该环境启用返回值降级拦截器，在外层补一次 TAA 属性并输出告警；两条容量路径互斥，
 * 不使用跨调用的应用计数。未检测到 Arcana 时原生注入为必需，未知注入漂移会明确报错而不是静默漏算。该路径是降级保障，
 * 不宣称 Arcana 完全兼容，也不修改 Arcana 源码。
 */
public class TaaMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LogManager.getLogger("taa-capacity");
    private static final String NATIVE_CAPACITY_MIXIN = "com.xlxyvergil.taa.mixin.AttachmentDataUtilsMixin";
    private static final String FALLBACK_CAPACITY_MIXIN = "com.xlxyvergil.taa.mixin.AttachmentDataFallbackMixin";
    private boolean arcanaLoaded;

    @Override
    public void onLoad(String mixinPackage) {
        try {
            LoadingModList mods = FMLLoader.getLoadingModList();
            this.arcanaLoaded = mods != null && mods.getModFileById("taczexpands") != null;
        } catch (Throwable ignored) {
            this.arcanaLoaded = false;
        }
        if (this.arcanaLoaded) {
            LOGGER.warn("[taa] TACZExpands/Arcana detected: native capacity WrapOperations are disabled to avoid "
                    + "@Redirect conflicts; using outer getter fallback. TAA attribute remains applied once, "
                    + "external modifier order is not guaranteed. Full Arcana compatibility is not claimed.");
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (NATIVE_CAPACITY_MIXIN.equals(mixinClassName)) {
            return !this.arcanaLoaded;
        }
        if (FALLBACK_CAPACITY_MIXIN.equals(mixinClassName)) {
            return this.arcanaLoaded;
        }
        return true;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
