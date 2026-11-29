package com.guotengyu.intro.mixin;

import com.guotengyu.intro.IntroLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void keepIntro(Screen screen, CallbackInfo ci) {
        if (IntroLock.isLocked()) ci.cancel();
    }

    @Inject(method = "setOverlay", at = @At("HEAD"), cancellable = true)
    private void noLoadingOverlay(Overlay overlay, CallbackInfo ci) {
        if (IntroLock.isLocked() && overlay instanceof LoadingOverlay) ci.cancel();
    }
}
