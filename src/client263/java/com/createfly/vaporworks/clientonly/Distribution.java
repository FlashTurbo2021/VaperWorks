package com.createfly.vaporworks.clientonly;

/** Build-owned marker; it is never read from user configuration or a server. */
public final class Distribution {
    private Distribution(){}
    public static final boolean CURSEFORGE = Distribution.class.getResource("/vaporworks-curseforge") != null;
    public static final String RELAY_ENDPOINT = "https://nefthelp.ru/api";
    static String relayEndpoint(java.util.Properties settings){
        return Boolean.parseBoolean(settings.getProperty("enabled","false")) ? RELAY_ENDPOINT : "";
    }
    static void validateRelayEndpoint(String endpoint){
        if(!endpoint.isEmpty()&&!RELAY_ENDPOINT.equals(endpoint))
            throw new IllegalArgumentException("В сборке CurseForge адрес MAX фиксирован");
    }
    public static final String DOWNLOAD_PAGE = "https://www.curseforge.com/minecraft/mc-mods/vaperworks/files";
    public static final String RELAY_CONSENT = "MAX передаёт на nefthelp.ru (резерв: max.169.40.37.218.sslip.io) ник, UUID, адрес сервера и данные звонка. Сообщения, фото, голос и вид игрового мира отправляются при использовании этих функций. Микрофон и видео включаются отдельно в звонке. Можно отключить сервис здесь.";
}
