package com.xlxyvergil.taa.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 客户端本地玩家兜底。
 * <p>
 * 只允许在 {@code FMLEnvironment.dist == Dist.CLIENT} 为真时调用。
 * 返回值声明成 {@link LivingEntity}，让调用方的常量池里不出现
 * {@code net.minecraft.client.player.LocalPlayer}，专用服务器的
 * RuntimeDistCleaner 才不会在加载 mixin 类时拒绝整个类。
 */
public final class ClientPlayerFallback {

    private ClientPlayerFallback() {
    }

    @Nullable
    public static LivingEntity getLocalPlayer() {
        return Minecraft.getInstance().player;
    }
}
