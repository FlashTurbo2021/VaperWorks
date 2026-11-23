package com.createfly.vaporworks.client;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
/** Local user data only; never transmitted to the relay. */
final class WadFiles {
    static void validate(Path file)throws IOException {
        long size=Files.size(file);
        if(size<12||size>128L*1024*1024)throw new IOException("Нужен IWAD до 128 МБ");
        try(var channel=FileChannel.open(file,StandardOpenOption.READ)) {
            ByteBuffer header=ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
            read(channel,header);header.flip();
            if(header.getInt()!=0x44415749)throw new IOException("Нужен IWAD, а не дополнительный PWAD");
            int count=header.getInt(),offset=header.getInt();
            if(count<1||count>100000||offset<12||(long)offset+16L*count>size)throw new IOException("Повреждён каталог WAD");
            channel.position(offset);boolean level=false;
            for(int i=0;i<count;i++) {
                ByteBuffer row=ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);read(channel,row);row.flip();
                int start=row.getInt(),length=row.getInt();byte[] name=new byte[8];row.get(name);
                if(start<0||length<0||(long)start+length>size)throw new IOException("Повреждён ресурс WAD");
                if(new String(name,StandardCharsets.US_ASCII).replace("\0","").equals("E1M1"))level=true;
            }
            if(!level)throw new IOException("Нужен совместимый Doom 1 IWAD с E1M1");
        }
    }
    private static void read(FileChannel channel,ByteBuffer data)throws IOException {while(data.hasRemaining())if(channel.read(data)<0)throw new EOFException();}
    static void install(Path source,Path directory)throws IOException {
        Files.createDirectories(directory);Path temp=Files.createTempFile(directory,"import-",".tmp");
        try {Files.copy(source,temp,StandardCopyOption.REPLACE_EXISTING);validate(temp);
            try{Files.move(temp,directory.resolve("DOOM.WAD"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,directory.resolve("DOOM.WAD"),StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
}
