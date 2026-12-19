package com.createfly.vaporworks.clientonly;

import java.util.Properties;

/** Release-profile checks: explicit consent, fixed endpoints and no automatic update requests. */
public final class CurseForgeDistributionTest {
    public static void main(String[] args){
        if(!Distribution.CURSEFORGE)throw new AssertionError("Distribution marker missing");
        var settings=new Properties();
        disabled(settings);
        settings.setProperty("endpoint","https://outside.invalid/api");
        settings.setProperty("backupEndpoint","https://backup.invalid/api");
        settings.setProperty("disabled","false");
        disabled(settings); // Legacy configuration must never grant consent.
        settings.setProperty("enabled","true");
        if(!Distribution.RELAY_ENDPOINT.equals(Distribution.relayEndpoint(settings)))
            throw new AssertionError("Endpoint must be built into the mod");
        settings.setProperty("enabled","false");disabled(settings);
        settings.setProperty("enabled","unexpected");disabled(settings);
        Distribution.validateRelayEndpoint("");
        Distribution.validateRelayEndpoint(Distribution.RELAY_ENDPOINT);
        try{Distribution.validateRelayEndpoint("https://outside.invalid/api");throw new AssertionError("Custom endpoint accepted");}
        catch(IllegalArgumentException expected){}
        UpdateFeed.check("26.3",false,false);
        if(UpdateFeed.state.checking()||!UpdateFeed.state.releases().isEmpty())throw new AssertionError("Automatic update feed enabled");
        System.out.println("PASS: CurseForge marker, opt-in defaults, legacy config isolation, fixed endpoint and update feed disabled");
    }
    private static void disabled(Properties settings){
        if(!Distribution.relayEndpoint(settings).isEmpty())throw new AssertionError("No consent means no relay endpoint");
    }
}
