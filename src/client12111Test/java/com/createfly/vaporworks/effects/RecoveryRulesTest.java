package com.createfly.vaporworks.effects;
import com.google.gson.JsonArray;
import net.minecraft.nbt.TagParser;
public final class RecoveryRulesTest {
    private static void check(boolean value) { if (!value) throw new AssertionError("Cloud NBT policy"); }
    public static void run() throws Exception {
        var actual=TagParser.parseCompoundFully("{medical:1b,issued:{clinic:2},extra:5}");
        var rules=new JsonArray();
        check(!RecoveryRules.matches(actual,rules));
        rules.add("{}");rules.add("invalid");check(!RecoveryRules.matches(actual,rules));
        rules.add("{medical:1}");check(!RecoveryRules.matches(actual,rules));
        rules.add("{medical:2b}");check(!RecoveryRules.matches(actual,rules));
        rules.add("{medical:1b,issued:{clinic:2}}");check(RecoveryRules.matches(actual,rules));
        check(!RecoveryRules.matches(TagParser.parseCompoundFully("{}"),rules));
        check(!RecoveryRules.matches(TagParser.parseCompoundFully("{medical:1b,issued:{clinic:3}}"),rules));
        var personal=new JsonArray();personal.add("{issued:{text:'Выдано {player}'}}");
        var named=TagParser.parseCompoundFully("{issued:{text:'Выдано FlashTurbo2021'}}");
        var empty=new net.minecraft.nbt.CompoundTag();
        check(RecoveryRules.matches(named,empty,personal,"FlashTurbo2021"));
        check(!RecoveryRules.matches(named,empty,personal,"OtherPlayer"));
        check(!RecoveryRules.matches(named,empty,personal,"Bad'Nick"));
        check(!RecoveryRules.matches(named,empty,personal,""));
        var loreRules=new JsonArray();loreRules.add("{components:{'minecraft:lore':[{text:'Выдано {player}',color:'#FF5733'}]}}");
        var full=TagParser.parseCompoundFully("{id:'minecraft:potion',components:{'minecraft:lore':[{text:'Выдано FlashTurbo2021',color:'#FF5733'}]}}");
        check(RecoveryRules.matches(empty,full,loreRules,"FlashTurbo2021"));
        check(!RecoveryRules.matches(empty,full,loreRules,"OtherPlayer"));
        check(!RecoveryRules.matches(empty,TagParser.parseCompoundFully("{components:{'minecraft:lore':[{text:'Выдано FlashTurbo2021',color:'red'}]}}"),loreRules,"FlashTurbo2021"));
        String signature="{components:{\"minecraft:lore\":[{extra:[{italic:0b,underlined:0b,bold:0b,color:\"#FF5733\",obfuscated:0b,strikethrough:0b,text:\"© FlashTurbo2021\"}],text:\"\"}]}}";
        var issuers=new JsonArray();issuers.add(signature);
        var signed=TagParser.parseCompoundFully(signature);
        check(RecoveryRules.matches(empty,signed,issuers,"RecipientName"));
        check(!RecoveryRules.matches(empty,TagParser.parseCompoundFully(signature.replace("FlashTurbo2021","OtherIssuer")),issuers,"RecipientName"));
        check(!RecoveryRules.matches(empty,TagParser.parseCompoundFully(signature.replace("#FF5733","red")),issuers,"RecipientName"));
        issuers.add(signature.replace("FlashTurbo2021","OtherIssuer"));
        check(RecoveryRules.matches(empty,TagParser.parseCompoundFully(signature.replace("FlashTurbo2021","OtherIssuer")),issuers,"RecipientName"));
        System.out.println("PASS: cloud NBT typed/subset matching, alternatives, malformed/empty rules and fake tags");
    }
}
