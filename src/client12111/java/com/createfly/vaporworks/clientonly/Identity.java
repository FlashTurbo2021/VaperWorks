package com.createfly.vaporworks.clientonly;

import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class Identity {
    private final KeyPair keys;
    public Identity(Path directory)throws Exception{
        Files.createDirectories(directory);Path file=directory.resolve("identity.properties");
        Properties p=new Properties();
        if(Files.exists(file)){
            try(var in=Files.newInputStream(file)){p.load(in);}
            KeyFactory factory=KeyFactory.getInstance("Ed25519");
            keys=new KeyPair(factory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(p.getProperty("public")))),factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(p.getProperty("private")))));
            byte[] challenge="Vaporworks identity validation".getBytes(StandardCharsets.UTF_8);
            Signature s=Signature.getInstance("Ed25519");s.initSign(keys.getPrivate());s.update(challenge);byte[] signed=s.sign();s.initVerify(keys.getPublic());s.update(challenge);
            if(!s.verify(signed))throw new IOException("Identity key pair does not match; restore a backup");
        }else{
            keys=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            p.setProperty("public",publicKey());p.setProperty("private",Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded()));
            Path tmp=Files.createTempFile(directory,"identity-",".tmp");
            try{
                try{Files.setPosixFilePermissions(tmp,PosixFilePermissions.fromString("rw-------"));}catch(UnsupportedOperationException ignored){}
                try(var out=Files.newOutputStream(tmp)){p.store(out,"Vaporworks private identity. Back up this file; never share it.");}
                Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE);
            }finally{Files.deleteIfExists(tmp);}
        }
    }
    public String publicKey(){return Base64.getEncoder().encodeToString(keys.getPublic().getEncoded());}
    public String account()throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(keys.getPublic().getEncoded()));}
    public String sign(String message)throws Exception{
        Signature s=Signature.getInstance("Ed25519");s.initSign(keys.getPrivate());s.update(message.getBytes(StandardCharsets.UTF_8));return Base64.getEncoder().encodeToString(s.sign());
    }
}
