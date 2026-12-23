package com.xlxyvergil.taa.compat.gunsmithlib;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * GunsmithLib 可选兼容配置的启用闸门。
 * <p>
 * 只读取 NeoForge 在 Mixin 配置阶段已经建立的 LoadingModList，不加载 GunsmithLib 或任何客户端类。
 * 模组缺席时整个可选配置不应用，避免对不存在目标的硬注入。
 */
public final class GunsmithLibMixinPlugin implements IMixinConfigPlugin {

    private static final String GUNSMITHLIB_MODID = "gunsmithlib";
    private final boolean gunsmithLibLoaded = LoadingModList.get().getModFileById(GUNSMITHLIB_MODID) != null;

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return gunsmithLibLoaded;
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
