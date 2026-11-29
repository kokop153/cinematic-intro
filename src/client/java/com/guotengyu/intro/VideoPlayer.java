package com.guotengyu.intro;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

// MCIV: "MCIV"+v/h/w/fps/tpc，之后帧是 l + JPEG
public final class VideoPlayer implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("CinematicIntro");

    private static final String CONFIG_DIR = "config/cinematic-intro";
    private static final String EMBEDDED_VIDEO = "assets/" + CinematicIntroClient.MOD_ID + "/intro.mcv";
    private static final String EMBEDDED_AUDIO = "assets/" + CinematicIntroClient.MOD_ID + "/intro_audio.wav";

    public static final Identifier VIDEO_TEXTURE =
            Identifier.fromNamespaceAndPath(CinematicIntroClient.MOD_ID, "intro_video");

    private final List<byte[]> frames = new ArrayList<>();
    private final int width;
    private final int height;
    private final int fps;
    private final String audioPath;

    private DynamicTexture texture;
    private int frameIndex = -1;
    private boolean failed;
    private boolean finished;
    private boolean closed;
    private long startNanos;
    private Clip clip;

    public VideoPlayer() {
        int w = 0, h = 0, f = 0;
        String audio = EMBEDDED_AUDIO;

        try (InputStream in = open(CONFIG_DIR + "/video.mcv", EMBEDDED_VIDEO)) {
            if (in == null) throw new IOException("video.mcv not found");

            byte[] magic = new byte[4];
            readFully(in, magic);
            if (!"MCIV".equals(new String(magic, StandardCharsets.US_ASCII))) {
                throw new IOException("bad MCIV file");
            }

            ByteBuffer head = ByteBuffer.wrap(readBytes(in, 20)).order(ByteOrder.LITTLE_ENDIAN);
            int version = head.getInt();
            w = head.getInt();
            h = head.getInt();
            f = head.getInt();
            int count = head.getInt();
            if (version != 1 || w <= 0 || h <= 0 || f <= 0 || count <= 0) {
                throw new IOException("bad MCIV header");
            }

            for (int i = 0; i < count; i++) {
                frames.add(readBytes(in, readInt(in)));
            }

            File externalAudio = externalFile(CONFIG_DIR + "/audio.wav");
            if (externalAudio != null && externalAudio.isFile()) {
                audio = CONFIG_DIR + "/audio.wav";
                LOGGER.info("Using external intro files from {}", CONFIG_DIR);
            }
        } catch (Exception e) {
            LOGGER.error("Cannot load cinematic intro", e);
        }

        this.width = w;
        this.height = h;
        this.fps = f;
        this.audioPath = audio;
        this.failed = frames.isEmpty();
        this.finished = failed;
    }

    private static File externalFile(String relative) {
        try {
            File gameDir = Minecraft.getInstance().gameDirectory;
            return gameDir == null ? null : new File(gameDir, relative);
        } catch (Exception e) {
            return null;
        }
    }

    private static InputStream open(String external, String embedded) {
        File file = externalFile(external);
        if (file != null && file.isFile()) {
            try {
                return new FileInputStream(file);
            } catch (IOException ignored) {
                // 读不到外部文件就用 jar 里的
            }
        }
        return VideoPlayer.class.getClassLoader().getResourceAsStream(embedded);
    }

    private static void readFully(InputStream in, byte[] target) throws IOException {
        int off = 0;
        while (off < target.length) {
            int n = in.read(target, off, target.length - off);
            if (n < 0) throw new EOFException();
            off += n;
        }
    }

    private static byte[] readBytes(InputStream in, int length) throws IOException {
        if (length < 0 || length > 64 * 1024 * 1024) throw new IOException("bad length " + length);
        byte[] data = new byte[length];
        readFully(in, data);
        return data;
    }

    private static int readInt(InputStream in) throws IOException {
        byte[] b = new byte[4];
        readFully(in, b);
        return (b[0] & 0xFF) | ((b[1] & 0xFF) << 8) | ((b[2] & 0xFF) << 16) | ((b[3] & 0xFF) << 24);
    }
            //判断t
    public void start() {           //判断启动
        if (failed || closed) return;
        startNanos = System.nanoTime();

        try (InputStream raw = open(audioPath, EMBEDDED_AUDIO)) {
            if (raw == null) return;
            AudioInputStream stream = AudioSystem.getAudioInputStream(new BufferedInputStream(raw));
            Clip newClip = AudioSystem.getClip();
            newClip.open(stream);
            newClip.start();
            clip = newClip;
        } catch (Exception e) {
            LOGGER.warn("Intro audio unavailable, playing silently", e);
            clip = null;
        }
    }

    public void prepareTexture() {
        if (failed || closed) return;
        try {
            ensureTexture();
            renderFrame(0);
        } catch (Exception e) {
            LOGGER.error("Cannot paint first frame", e);
        }
    }

    private void ensureTexture() {
        TextureManager manager = Minecraft.getInstance().getTextureManager();
        if (texture == null || texture.getPixels() == null) {
            texture = new DynamicTexture("cinematic_intro_video", width, height, false);
            frameIndex = -1;
        }
        if (manager.getTexture(VIDEO_TEXTURE) != texture) {
            manager.register(VIDEO_TEXTURE, texture);
        }
    }

    public void update() {
        if (failed || finished || closed) return;
        ensureTexture();

        int target = (int) ((System.nanoTime() - startNanos) / 1_000_000.0 * fps / 1000.0);
        if (target >= frames.size()) {
            finished = true;
            return;
        }
        if (target == frameIndex) return;

        try {
            renderFrame(target);
        } catch (Exception e) {
            LOGGER.error("Cannot decode frame " + target, e);
            failed = true;
            finished = true;
        }
    }

    private void renderFrame(int index) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(frames.get(index)));
        if (img == null) throw new IOException("cannot decode frame " + index);

        if (img.getWidth() != width || img.getHeight() != height) {
            BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            g.drawImage(img, 0, 0, width, height, null);
            g.dispose();
            img = scaled;
        }

        NativeImage canvas = texture.getPixels();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                canvas.setPixel(x, y, img.getRGB(x, y));
            }
        }
        texture.upload();
        frameIndex = index;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isFailed() {
        return failed;
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;

        if (clip != null) {
            try {
                clip.stop();
                clip.close();
            } catch (Exception ignored) {
            }
            clip = null;
        }
        if (texture != null) {
            try {
                Minecraft.getInstance().getTextureManager().release(VIDEO_TEXTURE);
            } catch (Exception ignored) {
            }
        }
        frames.clear();
    }
}
