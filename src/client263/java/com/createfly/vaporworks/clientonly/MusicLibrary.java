package com.createfly.vaporworks.clientonly;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.io.IOException;

/** Owned copies of imported audio, independent of the original file's location. */
public final class MusicLibrary {
    public record Track(String id,String title,String file,long bytes){}
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private final Path dir;
    public MusicLibrary(Path dir){this.dir=dir;}
    private static final class Local {static final MusicLibrary INSTANCE=new MusicLibrary(RelayClient.DIR.resolve("music"));}
    public static MusicLibrary local(){return Local.INSTANCE;}
    public synchronized List<Track> tracks()throws IOException{
        Path index=dir.resolve("library.json");if(!Files.exists(index))return List.of();
        try{var list=new ArrayList<Track>();for(var v:JsonParser.parseString(Files.readString(index)).getAsJsonArray()){Track t=JSON.fromJson(v,Track.class);if(t.id()!=null&&t.id().matches("[a-f0-9-]{36}")&&t.file()!=null&&t.file().matches("[a-f0-9-]{36}\\.(mp3|wav)")&&t.title()!=null&&Files.isRegularFile(dir.resolve(t.file())))list.add(t);}return List.copyOf(list);}catch(JsonParseException|IllegalStateException e){throw new IOException("Не удалось прочитать музыкальную библиотеку",e);}
    }
    public Path file(Track track){return dir.resolve(track.file());}
    public synchronized Track add(Path source,String title)throws IOException{
        String filename=source.getFileName().toString(),ext=filename.substring(Math.max(0,filename.lastIndexOf('.'))).toLowerCase(Locale.ROOT);
        if(!Set.of(".mp3",".wav").contains(ext))throw new IOException("Поддерживаются MP3 и WAV");
        long size=Files.size(source);if(!Files.isRegularFile(source)||size<1||size>80_000_000)throw new IOException("Выберите MP3/WAV до 80 МБ");
        title=title.strip();if(title.isEmpty())title=filename.substring(0,filename.lastIndexOf('.'));if(title.length()>80)title=title.substring(0,80);
        var tracks=new ArrayList<>(tracks());String id=UUID.randomUUID().toString();Track t=new Track(id,title,id+ext,size);Files.createDirectories(dir);Path target=file(t);
        try{Files.copy(source,target);tracks.add(t);save(tracks);return t;}catch(IOException e){Files.deleteIfExists(target);throw e;}
    }
    public synchronized void remove(String id)throws IOException{
        var tracks=new ArrayList<>(tracks());var track=tracks.stream().filter(t->t.id().equals(id)).findFirst().orElse(null);if(track==null)return;
        Path trash=dir.resolve("removed");Files.createDirectories(trash);Files.move(file(track),trash.resolve(track.file()),StandardCopyOption.REPLACE_EXISTING);tracks.remove(track);try{save(tracks);}catch(IOException e){Files.move(trash.resolve(track.file()),file(track),StandardCopyOption.REPLACE_EXISTING);throw e;}
    }
    public synchronized void rename(String id,String title)throws IOException{
        title=title.strip();if(title.isEmpty()||title.length()>80)throw new IOException("Название: от 1 до 80 символов");
        var tracks=new ArrayList<>(tracks());for(int i=0;i<tracks.size();i++){var t=tracks.get(i);if(t.id().equals(id)){tracks.set(i,new Track(t.id(),title,t.file(),t.bytes()));break;}}save(tracks);
    }
    public synchronized void move(String id,int delta)throws IOException{
        var tracks=new ArrayList<>(tracks());for(int i=0;i<tracks.size();i++)if(tracks.get(i).id().equals(id)){java.util.Collections.swap(tracks,i,Math.clamp(i+delta,0,tracks.size()-1));break;}save(tracks);
    }
    private void save(List<Track> tracks)throws IOException{
        Path temp=Files.createTempFile(dir,"library-",".tmp");try{Files.writeString(temp,JSON.toJson(tracks));try{Files.move(temp,dir.resolve("library.json"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,dir.resolve("library.json"),StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}
    }
}
