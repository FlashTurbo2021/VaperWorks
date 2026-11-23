package com.createfly.vaporworks.clientonly;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;

/** Bounded MAX video and voice payloads carried by the existing media attachment transport. */
public final class RoundMessages {
    public static final String PREFIX = "[vw-round:1]";
    public static final String REF = "relay-round:";
    public static final int GRID = 4, COUNT = GRID * GRID, INTERVAL_MS = 125, SECONDS = 2;
    public static final int MAX_EDGE = 96, AUDIO_RATE = 8_000, VOICE_SECONDS = 5;
    public static final String VOICE_REF = "relay-voice:";
    private static final int MAGIC = 0x56574d31; // VWM1
    private static final int HEADER = 8;

    public record Clip(byte[] atlas, byte[] audio) {
        public int seconds() {return atlas.length==0?Math.ceilDiv(audio.length,AUDIO_RATE):SECONDS;}
    }

    public static byte[] pack(byte[] atlas,byte[] audio) {
        if(atlas.length+audio.length+HEADER>PhotoMessages.MAX_BYTES)
            throw new IllegalArgumentException("Медиа превышает размер вложения");
        return ByteBuffer.allocate(HEADER+atlas.length+audio.length).putInt(MAGIC).putInt(atlas.length)
            .put(atlas).put(audio).array();
    }

    public static Clip unpack(byte[] bytes) throws IOException {
        if(bytes.length>PhotoMessages.MAX_BYTES||bytes.length<4)throw new IOException("Недопустимое вложение");
        ByteBuffer header=ByteBuffer.wrap(bytes);
        if(header.getInt()!=MAGIC){
            if(!validAtlas(bytes))throw new IOException("Недопустимый кружок");
            return new Clip(bytes,new byte[0]);
        }
        if(bytes.length<HEADER)throw new IOException("Недопустимое вложение");
        int atlasLength=header.getInt();
        if(atlasLength<0||atlasLength>bytes.length-HEADER)throw new IOException("Недопустимый кружок");
        int split=HEADER+atlasLength, samples=bytes.length-split;
        if(atlasLength==0?(samples<800||samples>VOICE_SECONDS*AUDIO_RATE):samples!=SECONDS*AUDIO_RATE)
            throw new IOException("Недопустимая аудиодорожка");
        byte[] atlas=Arrays.copyOfRange(bytes,HEADER,split);
        if(atlasLength!=0&&!validAtlas(atlas))throw new IOException("Недопустимый кружок");
        return new Clip(atlas,Arrays.copyOfRange(bytes,split,bytes.length));
    }

    private static boolean validAtlas(byte[] atlas)throws IOException {
        try(var input=new MemoryCacheImageInputStream(new ByteArrayInputStream(atlas))){
            var readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext())return false;
            var reader=readers.next();
            try{
                reader.setInput(input);
                return reader.getFormatName().equalsIgnoreCase("jpeg")&&validSize(reader.getWidth(0),reader.getHeight(0));
            }finally{reader.dispose();}
        }
    }

    public static byte[] encode(List<BufferedImage> frames) throws IOException {
        return encodeAtlas(frames,PhotoMessages.MAX_BYTES);
    }

    public static byte[] encode(List<BufferedImage> frames,byte[] audio) throws IOException {
        return pack(encodeAtlas(frames,PhotoMessages.MAX_BYTES-audio.length-HEADER),audio);
    }

    private static byte[] encodeAtlas(List<BufferedImage> frames,int limit)throws IOException {
        if (frames.size() != COUNT) throw new IOException("Кружок записан не полностью");
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try {
            for (int edge : new int[]{MAX_EDGE, 72, 48}) {
                var atlas = new BufferedImage(GRID * edge, GRID * edge, BufferedImage.TYPE_INT_RGB);
                var graphics = atlas.createGraphics();
                try {
                    graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                            java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    for (int i = 0; i < COUNT; i++) {
                        graphics.drawImage(frames.get(i), i % GRID * edge, i / GRID * edge, edge, edge, null);
                    }
                } finally {
                    graphics.dispose();
                }
                var bytes = new ByteArrayOutputStream();
                try (var output = ImageIO.createImageOutputStream(bytes)) {
                    var settings = writer.getDefaultWriteParam();
                    settings.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    settings.setCompressionQuality(.58f);
                    writer.setOutput(output);
                    writer.write(null, new IIOImage(atlas, null, null), settings);
                }
                if (bytes.size()<=limit) return bytes.toByteArray();
            }
        } finally {
            writer.dispose();
        }
        throw new IOException("Кружок превышает размер вложения");
    }

    public static boolean validSize(int width, int height) {
        return width == height && (width == GRID * MAX_EDGE || width == GRID * 72 || width == GRID * 48);
    }

    private RoundMessages() {}
}
