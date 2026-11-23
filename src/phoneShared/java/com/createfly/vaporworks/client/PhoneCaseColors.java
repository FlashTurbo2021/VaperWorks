package com.createfly.vaporworks.client;

import java.util.List;

final class PhoneCaseColors {
    record Preset(String name, int rgb) {}

    private static final List<Preset> IPHONE_PRO=List.of(
            new Preset("Burgundy",0x703744),new Preset("Glacier",0xC1CDD7),
            new Preset("Silver",0xD6D4D1),new Preset("Black",0x292B2E));

    static List<Preset> forDevice(String device) {
        return switch (device) {
            case "handset_001","handset_004","handset_005" -> IPHONE_PRO;
            case "handset_002" -> List.of(new Preset("Titanium Black",0x3B3B3B),new Preset("Titanium Gray",0x8D8984),
                    new Preset("Titanium Silverblue",0xA0B0C2),new Preset("Titanium Whitesilver",0xDADDDF));
            case "handset_003" -> List.of(new Preset("Indigo",0x535DA3),new Preset("Frost",0xC3DAE0),
                    new Preset("Lemongrass",0xD3DC8F),new Preset("Obsidian",0x283034));
            case "handset_006" -> List.of(new Preset("Infinite Black",0x272729),new Preset("Ultra Violet",0x9C96BA),
                    new Preset("Sand Storm",0xD7C5A7));
            case "handset_007" -> List.of(new Preset("Black",0x25282B),new Preset("White",0xE8E7E5),
                    new Preset("Starlit Green",0x83A59B));
            case "handset_008" -> IPHONE_PRO;
            case "handset_009" -> List.of(new Preset("Blue Shadow",0x263B61), new Preset("Jetblack",0x28282D),
                    new Preset("Coralred",0xD96866),new Preset("Mint",0xAFD4CB));
            case "handset_010" -> List.of(new Preset("Blue Shadow",0x263B61),new Preset("Jetblack",0x28282D),
                    new Preset("Silver Shadow",0xA7A8AB),new Preset("Mint",0xAFD4CB));
            case "handset_011" -> List.of(new Preset("Bordeaux Red",0x743650),new Preset("Glacier Blue",0x345882));
            case "handset_012" -> List.of(new Preset("Sunrise Gold",0xD4BB91),new Preset("Sky Cyan",0xA8CCCA),
                    new Preset("Black",0x303236));
            case "handset_013" -> List.of(new Preset("Midnight",0x262B35),new Preset("Starlight",0xEAE5DE),
                    new Preset("Blue",0x416B85),new Preset("Pink",0xEDDBD7),new Preset("(PRODUCT)RED",0xB42A39),
                    new Preset("Green",0x56604B));
            default -> List.of();
        };
    }

    private PhoneCaseColors() {}
}
