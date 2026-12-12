package com.createfly.vaporworks.client;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
/** Complete, filtered icon tiles shared by launcher, drag preview and marketplace. */
final class PhoneAppIcons {
    static final Set<String> APPS=Set.of("solitaire","durak","doom","music","neftgames","youtube","tiktok","browser","phone","max","contacts","gallery","settings","shop","market","discs","casino","telegram","vpn","navigator","blockblast","tetris","snake","mines","2048","sudoku","dino");
    static String pack(String device){return switch(device){case "handset_007"->"hyper";case "handset_006"->"oxygen";case "handset_003"->"pixel";case "handset_001","handset_005","handset_004","handset_008","handset_013"->"ios";default->"oneui";};}
    static void draw(GuiGraphicsExtractor g,String device,String icon,int color,int x,int y,int size,boolean hover){
        if(icon.equals(FoxMobileApp.ID)){
            Identifier tile=FoxMobileApp.tile();
            if(tile!=null)
                g.blit(RenderPipelines.GUI_TEXTURED,tile,x,y,0,0,size,size,1,1,1,1,-1);
            else{
                PhoneButton.rounded(g,x,y,size,size,size/3,color);
                PhoneIcons.draw(g,"phone",x+size/2,y+size/2,size*2/3,0xffffffff);
            }
            return;
        }
        if (device.equals("windows_phone") || device.equals("mi_color")) {
            int radius = device.equals("windows_phone") ? 1 : size / 4;
            int tile = PhoneButton.monochromeIcons ? PhoneButton.iconContainerColor : color;
            int ink = PhoneButton.monochromeIcons ? PhoneButton.iconInkColor : 0xffffffff;
            PhoneButton.rounded(g, x, y, size, size, radius, tile);
            PhoneIcons.draw(g, icon, x + size / 2, y + size / 2, size * 2 / 3, ink);
            if (hover) PhoneButton.rounded(g, x, y, size, size, radius, 0x22ffffff);
            return;
        }
        String pack=pack(device);if(pack.equals("pixel")&&!PhoneButton.monochromeIcons)pack="pixel_color";
        if (icon.equals("max") && !PhoneButton.monochromeIcons) {
            int tile = pack.equals("ios") ? 0xff161d33 : pack.startsWith("pixel") ? 0xff23365e : 0xff1a253e;
            if (pack.startsWith("pixel")) PhoneButton.circle(g, x, y, size, tile);
            else PhoneButton.rounded(g, x, y, size, size, size * 18 / 64, tile);
            PhoneIcons.draw(g, "max", x + size / 2, y + size / 2, size * 3 / 4, -1);
            if (hover) PhoneButton.rounded(g, x, y, size, size, size * 18 / 64, 0x22ffffff);
            return;
        }
        if(PhoneButton.monochromeIcons&&APPS.contains(icon)){PhoneButton.rounded(g,x,y,size,size,size*18/64,PhoneButton.iconContainerColor);PhoneIcons.draw(g,icon.equals("doom")?"doom_pixel":icon.equals("neftgames")?"neftgames_pixel":icon.equals("shop")?"shop_pixel":icon.equals("settings")?"settings_pixel":icon.equals("max")?"max_pixel":icon,x+size/2,y+size/2,size*3/4,PhoneButton.iconInkColor);}
        else if(APPS.contains(icon))g.blit(RenderPipelines.GUI_TEXTURED,Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/packs/"+pack+"/"+icon+".png"),x,y,0,0,size,size,256,256,256,256,-1);
        else{if(pack.equals("pixel"))PhoneButton.circle(g,x,y,size,color);else PhoneButton.rounded(g,x,y,size,size,size/3,color);PhoneIcons.draw(g,icon,x+size/2,y+size/2,size*2/3,0xffffffff);}
        if(hover){if(PhoneButton.monochromeIcons)PhoneButton.rounded(g,x,y,size,size,size*18/64,0x22ffffff);else if(APPS.contains(icon))g.blit(RenderPipelines.GUI_TEXTURED,Identifier.fromNamespaceAndPath("vaporworks","textures/gui/phone/packs/"+pack+"/hover_"+icon+".png"),x,y,0,0,size,size,256,256,256,256,0x22ffffff);}
    }
    private PhoneAppIcons(){}
}
