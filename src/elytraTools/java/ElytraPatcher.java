import org.objectweb.asm.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Rebuild the supplied 1.0.1, changing only player-specific restriction calls. */
public final class ElytraPatcher {
    public static void main(String[] args) throws Exception {
        Path input=Path.of(args[0]),output=Path.of(args[1]),bridge=Path.of(args[2]);
        Files.createDirectories(output.getParent()); int[] calls={0};
        try(var in=new ZipFile(input.toFile());var out=new ZipOutputStream(Files.newOutputStream(output))) {
            var entries=in.entries();
            while(entries.hasMoreElements()) {
                var entry=entries.nextElement();if(entry.isDirectory())continue;
                String name=entry.getName();byte[] bytes=in.getInputStream(entry).readAllBytes();
                if(name.equals("fabric.mod.json")) bytes=new String(bytes,java.nio.charset.StandardCharsets.UTF_8)
                    .replace("\"1.0.1\"","\"1.0.3\"").replace("\"environment\": \"server\"", "\"environment\": \"*\"").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(Set.of("ru/elytracontrol/GliderSuppression.class","ru/elytracontrol/mixin/PlayerMixin.class","ru/elytracontrol/mixin/ServerPlayerMixin.class").contains(name)) {
                    var reader=new ClassReader(bytes);var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    reader.accept(new ClassVisitor(Opcodes.ASM9,writer) {
                        @Override public MethodVisitor visitMethod(int access,String method,String desc,String sig,String[] exceptions) {
                            return new MethodVisitor(Opcodes.ASM9,super.visitMethod(access,method,desc,sig,exceptions)) {
                                @Override public void visitMethodInsn(int opcode,String owner,String called,String descriptor,boolean itf) {
                                    if(owner.equals("ru/elytracontrol/ElytraControl") && called.equals("isBlocked") && descriptor.equals("()Z")) {
                                        if(name.contains("GliderSuppression") && !method.equals("updatePlayer")) throw new IllegalStateException("Unexpected restriction site");
                                        super.visitVarInsn(Opcodes.ALOAD,0);
                                        if(name.contains("/mixin/")) super.visitTypeInsn(Opcodes.CHECKCAST,"net/minecraft/world/entity/player/Player");
                                        super.visitMethodInsn(Opcodes.INVOKESTATIC,"ru/elytracontrol/SubscriptionBridge","blocked","(Lnet/minecraft/world/entity/player/Player;)Z",false);
                                        calls[0]++;return;
                                    }
                                    super.visitMethodInsn(opcode,owner,called,descriptor,itf);
                                }
                            };
                        }
                    },0);bytes=writer.toByteArray();
                }
                var target=new ZipEntry(name);target.setTime(0);out.putNextEntry(target);out.write(bytes);out.closeEntry();
            }
            out.putNextEntry(new ZipEntry("ru/elytracontrol/SubscriptionBridge.class"));out.write(Files.readAllBytes(bridge));out.closeEntry();
        }
        if(calls[0]!=8) {Files.delete(output);throw new IllegalStateException("Expected 8 restriction sites, got "+calls[0]);}
        System.out.println("Elytra Control 1.0.3: patched "+calls[0]+" player restriction sites");
    }
}
