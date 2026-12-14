package mchorse.bbs_mod.cinebar;

import java.util.List;

public class CineBlockAndDamageTest
{
    public static void main(String[] args)
    {
        check(CineBlockEngine.BLOCK_ANIMS.size() == 30, "30 block animations");
        check(CineBlockEngine.BLOCK_ANIMS.stream().distinct().count() == 30, "block animations are unique");
        for (String anim : CineBlockEngine.BLOCK_ANIMS)
        {
            check(CineBlockEngine.isValidAnim(anim.toUpperCase(java.util.Locale.ROOT)), "anim valid: " + anim);
            check(parse("blockAnim(\"minecraft:tnt\", \"" + anim + "\", duration=20)").kind().equals("block:blockanim"), "blockAnim parses: " + anim);
        }
        check(!CineBlockEngine.isValidAnim("dance"), "unknown anim rejected");

        check(CineDamageEngine.DAMAGE_TYPES.size() == 8, "8 damage types");
        for (String type : CineDamageEngine.DAMAGE_TYPES)
        {
            check(CineDamageEngine.isValidType(type), "type valid: " + type);
            check(parse("damage(\"" + type + "\", strength=1.5)").value().equals(type), "damage parses: " + type);
        }
        check(!CineDamageEngine.isValidType("laser"), "unknown type rejected");

        List<String> guide = List.of(
            "wearBlock(\"minecraft:carved_pumpkin\")",
            "wearBlock(\"minecraft:carved_pumpkin\", 10, slot=\"head\", scale=1.2)",
            "removeBlock()",
            "removeBlock(slot=\"head\")",
            "orbitBlocks(\"diamond_block\", 4, 1.8, 60, speed=1.5, height=1.2)",
            "throwBlock(\"minecraft:tnt\", 0, 1, 5, 20, 720, 1, damage=true)",
            "throwBlock(\"minecraft:tnt\", 0, 1, 5, 20, hitDamage=true)",
            "dropBlock(\"minecraft:anvil\", 6, 20, damage=true)",
            "blockAnim(\"tnt\", \"tnt_prime\", duration=30, x=0, y=1, z=2, scale=1.0, easing=\"cubic_inout\")",
            "damage(amount=4, type=\"hit\", knockback=1.0, dir=\"front\", shake=0.35, sound=true)",
            "hurtFlash(duration=10, color=\"#ff3333\")",
            "knockback(0, 0.5, -2, duration=16, easing=\"cubic_out\")"
        );

        List<String> prompt = List.of(
            "wearBlock(\"minecraft:carved_pumpkin\", slot=\"head\", duration=0)",
            "removeBlock(slot=\"head\")",
            "orbitBlocks(\"minecraft:diamond_block\", count=6, radius=2.5, speed=1.0, duration=80, offsetY=1.5, phase=0)",
            "orbitBlocks(\"minecraft:diamond_block\", count=8, radius=3, speed=1.5, duration=120)",
            "throwBlock(\"minecraft:tnt\", power=1.2, pitch=30, count=3)",
            "throwBlock(\"minecraft:diamond_block\", power=1.1, pitch=35)",
            "dropBlock(\"minecraft:anvil\", height=12)",
            "dropBlock(\"minecraft:tnt\", height=10, offsetX=0, offsetZ=0, delay=0)",
            "blockAnim(\"tnt_prime\", duration=40)",
            "blockAnim(\"explode\", duration=15)",
            "blockAnim(\"float\", duration=120)",
            "blockAnim(\"pop_in\", duration=8)",
            "damage(\"heavy\", strength=1.5)",
            "damage(\"explosion\", strength=1.5)",
            "hurtFlash(color=\"#FF4020\", duration=8)",
            "knockback(power=1.4, yaw=0, lift=0.5)"
        );
        for (String statement : guide) check(parse(statement) != null, "guide example parses: " + statement);
        for (String statement : prompt) check(parse(statement) != null, "prompt example parses: " + statement);

        CineItemCatalog.Action orbit = parse("orbitBlocks(\"minecraft:diamond_block\", count=8, radius=3, speed=1.5, duration=120)");
        check(orbit.values()[0] == 8D && orbit.values()[1] == 3D && orbit.values()[2] == 120D, "orbit named args map to values");
        CineItemCatalog.Action thrown = parse("throwBlock(\"minecraft:tnt\", 0, 1, 5, 20, hitDamage=true)");
        check("true".equals(thrown.options().get("damage")), "hitDamage aliases damage");
        CineItemCatalog.Action anim = parse("blockAnim(\"tnt_prime\", duration=40)");
        check(anim.value().isEmpty() && anim.target().equals("tnt_prime"), "single-arg blockAnim uses last block");
        check(parse("damage(4)").values()[0] == 4D && parse("damage(4)").value().equals("hit"), "numeric damage defaults to hit");
        check(parse("walkForward(5, 40, \"cubic_inout(shift=20%)\")") != null, "movement easing spec still parses");

        rejects("blockAnim(\"tnt\", \"dance\")");
        rejects("damage(\"laser\")");
        rejects("orbitBlocks(\"stone\", count=40)");
        rejects("throwBlock(\"stone\", 1, 2)");
        rejects("dropBlock(height=4)");
        rejects("hurtFlash(color=\"red\")");
        rejects("knockback(1, 2)");
        rejects("throwBlock(\"stone\", power=1, easing=\"wobbly\")");

        System.out.println("AIBlockAndDamage checks passed");
    }

    private static CineItemCatalog.Action parse(String statement)
    {
        CineItemCatalog.Action action = CineItemCatalog.parse(statement, 1);
        check(action != null, "not recognized: " + statement);
        return action;
    }

    private static void rejects(String statement)
    {
        try
        {
            CineItemCatalog.parse(statement, 1);
        }
        catch (IllegalArgumentException expected)
        {
            return;
        }

        throw new AssertionError("should be rejected: " + statement);
    }

    private static void check(boolean condition, String message)
    {
        if (!condition) throw new AssertionError(message);
    }
}
