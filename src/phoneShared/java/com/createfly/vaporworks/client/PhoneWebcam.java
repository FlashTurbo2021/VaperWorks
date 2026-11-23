package com.createfly.vaporworks.client;

import net.fabricmc.loader.api.FabricLoader;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Local frame listener. Webcam's multiplayer session is independent of this capture. */
final class PhoneWebcam implements AutoCloseable {
    private static final String ROOT = "ru.dimaskama.webcam.client.";
    private final ArrayBlockingQueue<BufferedImage> frames = new ArrayBlockingQueue<>(1);
    private final java.util.concurrent.atomic.AtomicReference<BufferedImage> preview = new java.util.concurrent.atomic.AtomicReference<>();
    private final Class<?> captureApi, listenerApi;
    private final Object listener;
    private volatile boolean closed;
    private volatile String error;
    private long nextFrame;

    static boolean available() {
        return FabricLoader.getInstance().isModLoaded("webcam");
    }

    PhoneWebcam(int intervalMs) throws ReflectiveOperationException, IOException {
        if (!available()) throw new IOException("Установите Webcam на клиент");
        captureApi = Class.forName(ROOT + "cap.Capturing");
        listenerApi = Class.forName(ROOT + "cap.DeviceOutputListener");
        Object configFile = Class.forName(ROOT + "WebcamModClient").getField("CONFIG").get(null);
        Object config = configFile.getClass().getMethod("getData").invoke(configFile);
        int device = (int) config.getClass().getMethod("selectedDevice").invoke(config);
        Object devices = captureApi.getMethod("getDevices").invoke(null);
        if (!(devices instanceof java.util.List<?> list) || !list.contains(device)) {
            throw new IOException("Выберите доступную камеру в меню Webcam");
        }
        listener = Proxy.newProxyInstance(listenerApi.getClassLoader(), new Class<?>[]{listenerApi},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getSelectedDevice" -> device;
                    case "getResolution" -> null;
                    case "getFps", "getImageDimension" -> -1;
                    case "getPriority" -> -7041;
                    case "compareTo" -> args[0] == proxy ? 0 : Integer.compare(-7041, (int) listenerApi.getMethod("getPriority").invoke(args[0]));
                    case "isListeningFrames" -> !closed;
                    case "onFrame" -> {
                        if (!closed) receive((int) args[2], (int) args[3], (byte[]) args[4], intervalMs);
                        yield null;
                    }
                    case "onError" -> {
                        error = "Камера Webcam недоступна";
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Vaporworks local camera";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        captureApi.getMethod("addListener", listenerApi).invoke(null, listener);
    }

    private void receive(int width, int height, byte[] rgba, int intervalMs) {
        long now = System.nanoTime();
        if (now < nextFrame || width < 1 || height < 1 || width > 2048 || height > 2048
                || rgba.length != width * height * 4) return;
        nextFrame = now + TimeUnit.MILLISECONDS.toNanos(intervalMs);
        int edge = Math.min(240, Math.min(width, height));
        var frame = new BufferedImage(edge, edge, BufferedImage.TYPE_INT_RGB);
        int crop = Math.min(width, height);
        int left = (width - crop) / 2;
        int top = (height - crop) / 2;
        for (int y = 0; y < edge; y++) {
            for (int x = 0; x < edge; x++) {
                int i = 4 * ((top + y * crop / edge) * width + left + x * crop / edge);
                frame.setRGB(x, y, (rgba[i] & 255) << 16 | (rgba[i + 1] & 255) << 8 | rgba[i + 2] & 255);
            }
        }
        frames.offer(frame);
        preview.set(frame);
    }

    BufferedImage takePreview() {return preview.getAndSet(null);}
    String error() {return error;}
    void clearFrames() {frames.clear();}

    BufferedImage next() throws IOException, InterruptedException {
        for (int i = 0; i < 20 && !closed; i++) {
            if (error != null) throw new IOException(error);
            BufferedImage frame = frames.poll(100, TimeUnit.MILLISECONDS);
            if (frame != null) return frame;
        }
        throw new IOException("Webcam не передаёт кадры");
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        frames.clear();
        preview.set(null);
        try {
            captureApi.getMethod("removeListener", listenerApi).invoke(null, listener);
        } catch (ReflectiveOperationException ignored) {
            // The closed listener cannot accept frames even if the mod is shutting down.
        }
    }
}
