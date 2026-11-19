package com.lendloop.utils;

import com.github.sarxos.webcam.Webcam;
import com.github.sarxos.webcam.WebcamResolution;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Reads frames from the computer's webcam on a background thread and decodes QR codes
 * from them with ZXing. The camera is always released when scanning stops.
 */
public class WebcamQrScanner {

    /** Callbacks (invoked on the scanner thread). */
    public interface Listener {
        void frame(BufferedImage image);

        void decoded(String text);

        void failed(String message);
    }

    private volatile boolean running;
    private Thread thread;

    public void start(Listener listener) {
        running = true;
        thread = new Thread(() -> run(listener), "lendloop-camera");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
    }

    private void run(Listener listener) {
        Webcam webcam = null;
        try {
            webcam = Webcam.getDefault(4, TimeUnit.SECONDS);
            if (webcam == null) {
                listener.failed("No camera was found on this computer. Upload a photo or screenshot of the code instead.");
                return;
            }
            Dimension vga = WebcamResolution.VGA.getSize();
            for (Dimension d : webcam.getViewSizes()) {
                if (d.equals(vga)) {
                    webcam.setViewSize(vga);
                }
            }
            webcam.open();
            long lastDecode = 0;
            while (running) {
                BufferedImage image = webcam.getImage();
                if (image == null) {
                    Thread.sleep(40);
                    continue;
                }
                listener.frame(image);
                long now = System.currentTimeMillis();
                if (now - lastDecode > 150) {
                    lastDecode = now;
                    Optional<String> text = QrUtil.decode(image);
                    if (text.isPresent()) {
                        running = false;
                        listener.decoded(text.get());
                    }
                }
                Thread.sleep(25);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Throwable t) {
            listener.failed("The camera could not be started (" + t.getClass().getSimpleName()
                    + "). Upload a photo or screenshot of the code instead.");
        } finally {
            if (webcam != null && webcam.isOpen()) {
                webcam.close();
            }
        }
    }
}
