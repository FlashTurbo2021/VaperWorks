package com.createfly.vaporworks;

import java.io.*;
import java.util.*;

/** Versioned, bounded media container. Timestamps share the recorder's monotonic clock. */
public record PhoneRoundData(int duration,List<Frame> video,List<Frame> audio) {
    public static final int MAX_SIZE=12*1024*1024, LIMIT=30000, DIMENSION=256;
    public record Frame(int millis,byte[] bytes) {}
    public PhoneRoundData { video=List.copyOf(video);audio=List.copyOf(audio); }
    public byte[] encode() throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        out.writeInt(0x56575231);out.writeInt(duration);write(out,video);write(out,audio);
        if(bytes.size()>MAX_SIZE)throw new IOException("Кружок слишком большой");return bytes.toByteArray();
    }
    private static void write(DataOutputStream out,List<Frame> frames)throws IOException{out.writeInt(frames.size());for(var f:frames){out.writeInt(f.millis);out.writeInt(f.bytes.length);out.write(f.bytes);}}
    public static PhoneRoundData decode(byte[] bytes)throws IOException{
        if(bytes.length>MAX_SIZE)throw new IOException("Размер кружка");var in=new DataInputStream(new ByteArrayInputStream(bytes));
        if(in.readInt()!=0x56575231)throw new IOException("Формат кружка");int duration=in.readInt();if(duration<100||duration>LIMIT)throw new IOException("Длительность кружка");
        var video=read(in,300,128*1024,duration);var audio=read(in,1501,4096,duration);
        if(video.isEmpty()||audio.isEmpty()||in.available()!=0)throw new IOException("Неполная запись");return new PhoneRoundData(duration,video,audio);
    }
    private static List<Frame> read(DataInputStream in,int max,int size,int duration)throws IOException{
        int count=in.readInt();if(count<1||count>max)throw new IOException("Количество кадров");var frames=new ArrayList<Frame>();int previous=-1;
        for(int i=0;i<count;i++){int time=in.readInt(),length=in.readInt();if(time<0||time<previous||time>duration||length<1||length>size||length>in.available())throw new IOException("Повреждённый кадр");previous=time;frames.add(new Frame(time,in.readNBytes(length)));}return frames;
    }
    public static void validateImages(PhoneRoundData data)throws IOException{
        for(var frame:data.video){try(var stream=javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(frame.bytes))){var readers=javax.imageio.ImageIO.getImageReaders(stream);if(!readers.hasNext())throw new IOException("Кадр не JPEG");var reader=readers.next();try{reader.setInput(stream);if(!reader.getFormatName().equalsIgnoreCase("JPEG")||reader.getWidth(0)!=DIMENSION||reader.getHeight(0)!=DIMENSION||reader.read(0)==null)throw new IOException("Размер кадра");}finally{reader.dispose();}}}
    }
}
