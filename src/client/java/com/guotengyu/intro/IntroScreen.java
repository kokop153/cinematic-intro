package com.guotengyu.intro;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class IntroScreen extends Screen {
    private final Screen parent;
    private final VideoPlayer video;
    private boolean started;

    public IntroScreen(Screen parent) {
        super(Component.literal("Cinematic Intro"));
        this.parent = parent;
        this.video = new VideoPlayer();
    }

    @Override
    protected void init() {
        super.init();
        if (!started) {
            started = true;
            video.start();
            video.prepareTexture();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xFF000000);
        video.update();

        float scale = Math.min((float) width / video.width(), (float) height / video.height());
        int w = Math.max(1, (int) (video.width() * scale));
        int h = Math.max(1, (int) (video.height() * scale));
        int x = (width - w) / 2;
        int y = (height - h) / 2;

        if (!video.isFailed()) {
            // 第 7、8 个参数是绘制尺寸，第 9、10 个是源区域，别写反
            graphics.blit(RenderPipelines.GUI_TEXTURED, VideoPlayer.VIDEO_TEXTURE,
                    x, y, 0, 0,
                    w, h,
                    video.width(), video.height(),
                    video.width(), video.height(),
                    0xFFFFFFFF);
        }

        if (video.isFinished() || video.isFailed()) {
            graphics.fill(0, height - 92, width, height, 0x90000000);
            graphics.drawCenteredString(font, "按空格键进入游戏", width / 2, height - 58, 0xFFFFFFFF);
        } else {
            graphics.drawString(font, "ESC 跳过", 12, height - 24, 0xFF999999, false);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER) {
            leave();
            return true;
        }
        return super.keyPressed(event);
    }

    private void leave() {
        video.close();
        IntroLock.unlock();
        if (minecraft != null) {
            minecraft.setScreen(parent != null ? parent : new TitleScreen());
        }
    }

    @Override
    public void removed() {
        video.close();
        super.removed();
    }
}
