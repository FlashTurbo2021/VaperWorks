package com.createfly.vaporworks.client;
import java.nio.*;import java.nio.file.*;import java.util.*;
public final class WadFilesTest {
    static void rejected(Path file,byte[] bytes)throws Exception{Files.write(file,bytes);try{WadFiles.validate(file);throw new AssertionError("Invalid WAD accepted");}catch(java.io.IOException expected){}}
    public static void main(String[] args)throws Exception {
        Path root=Files.createTempDirectory("wad-test");
        try {
            byte[] good=ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN).putInt(0x44415749).putInt(1).putInt(12).putInt(0).putInt(0).put(new byte[]{'E','1','M','1',0,0,0,0}).array();
            Path source=root.resolve("source.wad"),dest=root.resolve("installed");Files.write(source,good);WadFiles.validate(source);WadFiles.install(source,dest);
            if(!Arrays.equals(good,Files.readAllBytes(dest.resolve("DOOM.WAD"))))throw new AssertionError("Import changed bytes");
            rejected(source,new byte[4]);byte[] bad=good.clone();bad[0]='P';rejected(source,bad);
            bad=good.clone();ByteBuffer.wrap(bad).order(ByteOrder.LITTLE_ENDIAN).putInt(8,99999);rejected(source,bad);
            bad=good.clone();ByteBuffer.wrap(bad).order(ByteOrder.LITTLE_ENDIAN).putInt(16,99999);rejected(source,bad);
            bad=good.clone();bad[20]='X';rejected(source,bad);
            try{WadFiles.install(source,dest);throw new AssertionError("Invalid replacement accepted");}catch(java.io.IOException expected){}
            if(!Arrays.equals(good,Files.readAllBytes(dest.resolve("DOOM.WAD"))))throw new AssertionError("Failed import lost prior file");
            System.out.println("PASS: IWAD import, malformed header/directory/lumps, unsupported map and atomic replacement");
        }finally{try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
