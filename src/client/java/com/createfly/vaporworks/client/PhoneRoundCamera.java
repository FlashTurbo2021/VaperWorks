package com.createfly.vaporworks.client;

import ru.dimaskama.webcam.client.WebcamModClient;
import ru.dimaskama.webcam.client.cap.*;
import ru.dimaskama.webcam.client.config.Resolution;

/** Loaded only when Webcam is installed. */
final class PhoneRoundCamera implements DeviceOutputListener {
    private volatile boolean open=true;
    interface Frame {void accept(int width,int height,byte[] rgba);}
    private final Frame output;private final Runnable error;
    PhoneRoundCamera(){this(PhoneRoundClient::camera,()->PhoneRoundClient.failure="Не удалось открыть выбранную веб-камеру");}
    PhoneRoundCamera(Frame output,Runnable error){this.output=output;this.error=error;Capturing.addListener(this);}
    void close(){open=false;Capturing.removeListener(this);}
    public int getSelectedDevice(){return WebcamModClient.CONFIG.getData().selectedDevice();}
    public Resolution getResolution(){return null;}
    public int getFps(){return -1;}
    public int getImageDimension(){return -1;}
    public boolean isListeningFrames(){return open;}
    public void onFrame(int device,int fps,int width,int height,byte[] rgba){if(open)output.accept(width,height,rgba);}
    public void onError(DeviceException e){if(open)error.run();}
}
