package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.camera.clips.fx.PostEffect;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;

import java.util.List;
import java.util.Map;

public final class CineGuide
{
    private CineGuide()
    {}

    public static String build(Replay replay)
    {
        StringBuilder out = new StringBuilder(12000);

        out.append("""
            # BBS CineBar - full command reference
            You write scripts that are pasted into the BBS (Minecraft 1.20.4) CineBar. Output ONLY the script.

            ## Structure
            #units=deg            (or rad)  angles for animate()
            #mode=absolute        (or relative) pose values replace / add to the current pose
            #speed=1              time multiplier, #offset=0 tick offset
            @tick <N> [easing]    keyframe block; every command below it happens at tick N (20 ticks = 1 second)
            name = expression     variables usable in numbers (t = time in seconds, sin/cos/abs/min/max/clamp/lerp/smoothstep/deg/rad/pi)
            Several commands can share a line with ';'. Comments start with //.
            Easings: 41 interpolation types (inside @tick blocks, or as the easing argument of movement/camera calls)
              linear, constant, step
              sine_*, circle_*, quad_*, cubic_*, quart_*, quint_*, exp_*, back_*, elastic_*, bounce_*   (each family has _in, _out, _inout)
              smooth/neighbour-aware: cubic, hermite, bezier, auto, auto_clamped, bspline
              custom: step_tick, cubic_bezier
            Passing easing arguments (v1..v4; omitted args default to 0):
              ease_name                          e.g. @tick 20 back_out
              ease_name(v1[, v2[, v3[, v4]]])    positional, e.g. back_out(1.7)
              easing("ease_name", v1=1.7, shift="-20%")    explicit form; also valid in movement/camera easing strings
              walkForward(5, 40, "cubic_inout(shift=20%)")
            What v1..v4 mean:
              step(steps, blend, rounding)      steps>=1; blend -1..1 mixes exp easing; rounding >0 ceil, <0 round, 0 floor
              step_tick(steps, blend, rounding, phase)   same, plus phase offset in ticks
              back_*(v1)                        extra overshoot added to 1.70158 (v1=0 is the standard back)
              elastic_*(v1)                     amplitude offset added to 10; higher = tighter shake (v2..v4 unused)
              bounce_*(v1, v2)                  v1 adds to frequency 4.5, v2 adds to damping 5
              cubic(v1, v2)                     tangent offsets for the incoming/outgoing segment
              cubic_bezier(v1, v2, v3, v4)      control points x1, y1, x2, y2 (CSS timing-function style)
              hermite, bezier, auto, auto_clamped, bspline   take no arguments
            Motion shift (speed slide between two keyframes): shift=-49%..+49% (or -0.49..0.49)
              negative: motion is bunched at the start (fast start, slow finish)
              positive: motion is bunched at the end (slow start, fast finish)
              constant and stepped keyframes ignore shift.
              e.g. @tick 20 cubic_inout shift=25%   |   easing("back_out", v1=1.7, shift="-20%")   |   shift(25%)

            ## Body pose
            animate("bone", rx, ry, rz)       rotation
            animatePos("bone", x, y, z)       translation (model pixels)
            animateScale("bone", sx, sy, sz)  scale
            Bone names are fuzzy: right_arm, "sag kol", RightShoulder, hand.R all resolve to the closest bone.
            With #mode=absolute a block only needs the bones that change: unmentioned bones KEEP their previous block's value.
            Positive x rotation lifts arms/legs forward. Pose positions are model pixels (16 = 1 block).
            Standard BBS player rig: "anchor" is the whole-body root (pivot at hip height ~10px):
              sit on ground  = animatePos("anchor", 0, -10, 0) + legs (90, +-25, 0)
              lie on back    = animate("anchor", -90, 0, 0) + animatePos("anchor", 0, -10, 0)
              jump           = animatePos("anchor", 0, 8..12, 0)
            Never use animatePos("anchor", ...) to walk or travel: use walkForward / walkTo (real world movement).
            Semantic one-liners (outside @tick): walk, run, sit, stand, idle, crouch, wave, jump

            ## Movement in the world (terrain aware)
            walkForward(blocks, ticks [, easing])   walkTo(x, z, ticks [, easing])   pos(x, z) / pos(x, y, z)
            turnTo(yaw, ticks [, easing])           goToBlock("bed"|"chest"|"door"|"stairs"|"slab"|"seat"|"table"|any block id, ticks [, easing])

            ## Items
            item("diamond_sword" | "minecraft:any_item_id", "main"|"off"|"0".."8")   hideItem("main")

            ## Character / skin swap (player model forms)
            Name-<nick>   Name-<nick>:pop|spin|flash|none   (same as name("nick", transition="pop"); also skin()/karakter())
            Keys texture + model at the block tick; earlier ticks keep the old character. Unknown skins download in the background.
            If the replay has no label yet, Name-<nick> also sets the replay label to <nick> so @actor <nick> / camTrack("<nick>") can target it.
            e.g. @tick 0 Name-Dream   then   @tick 40 Name-Technoblade:flash
            Saved custom characters (Characters section -> Save Selected; full form: model, skin, body parts, particles):
            Char-<name>  or  char("<name>")   replaces the replay's whole form with the saved character (not keyframed)
            spawnActor("Nick", "char:<name>" [, x, y, z [, yaw]] [, true])   new actor that uses the saved character
            Names: 1-32 chars, letters/digits/_/- only; unknown names fail Validate.
            Minecraft mobs / entities (Turkish, English, or full ID like "minecraft:zombie"):
            Mob-<name>  or  mob("<name>")  (aliases: morph(), canli(), donus())   morphs the replay into that mob
            e.g. mob("zombi"), mob("iskelet"), mob("enderman"), Mob-creeper, mob("player") to switch back to player.
            spawnActor("Zombi1", "mob:zombie", 3, 0, 0)  or  spawnActor("Iskelet", "iskelet", -2, 0, 0)
            Humanoid mobs (zombie, skeleton, enderman, piglin, villager, ...) accept standard player bone names (head, body_end, low_body, right_arm, right_arm_end, left_arm, right_leg, left_leg).

            ## Camera (all positions are RELATIVE to the actor, never world coordinates)
            Actor space: x = to the actor's right, y = up from the feet, z = in front of the actor (blocks).
            The camera is kept out of blocks and above the ground automatically; points farther than 30 blocks are pulled in.
            Every new camera command ends the previous one, so give each shot the length until the next shot.
            camLook(ticks, x, y, z [, x2, y2, z2] [, "head"|"chest"|"feet"] [, "easing"])
              camera moves from point 1 to point 2 and ALWAYS aims at the actor, even while it walks. No yaw/pitch math needed.
              Good values: closeup 0,1.6,1.8 | medium 0,1.5,3.5 | wide 0,2.5,7 | over-shoulder -0.6,1.8,-1.5 |
              side 3,1.4,0 | low hero angle 0,0.4,2.5 "head" | top-down 0,6,1 | behind (follow) 0,1.8,-4
            camShot("closeup"|"medium"|"wide"|"follow"|"orbit"|"dollyin", ticks [, "head"|"chest"|"feet"] [, yaw] [, "easing"])
              yaw: 0 = in front of the actor, 90 = its right side, -90 = left side, 180 = behind
            camOrbitMove(ticks, dist1, yaw1, elevation1, dist2, yaw2, elevation2 [, lookHeight])
              elevation in degrees: positive = camera ABOVE looking down (use 5..35), negative = below (rarely useful)
            camPath(ticks, x1,y1,z1,yaw1,pitch1, x2,y2,z2,yaw2,pitch2, ... [, "easing"])   (actor space points; yaw relative to the actor)
            camMove(ticks, x1,y1,z1,yaw1,pitch1, x2,y2,z2,yaw2,pitch2 [, fov1, fov2])
            camFov(ticks, fov)  camDolly(ticks, distance, yaw, elevation)  camera("idle", ticks, x, y, z, yaw, pitch)
            Rules: keep distances 1.5..10, heights 0.3..6. VARY THE SHOTS: do not use only camLook or camShot. Mix camPath, camMove, camera("dolly"/"idle"), camDollyZoom, camFovPunch, camTrack, camEye and the clip() command below.
            Old scripts with world coordinates: put #camera=absolute at the top.

            ## World: real blocks, sounds, time, weather (played by the film on the server; BBS restores blocks after playback)
            Block positions are relative to the actor: x = right, y = up (0 = block at feet level, -1 = the ground block), z = in front.
            breakBlock(x, y, z [, ticks])          crack animation (10 stages) + hit sounds, then the block breaks with its vanilla sound/particles
                                                   options: drop=true (drop the item), swing=true (arm swing while mining)
            placeBlock("block", x, y, z)          puts a block with its place sound + dust
            fill("block", x1,y1,z1, x2,y2,z2 [, ticks])   builds the area block by block over 'ticks' (animated wall/stairs/tower)
            breakBlocks(x1,y1,z1, x2,y2,z2 [, ticks])     breaks every block of the area one after another
            sound("entity.player.levelup" [, volume] [, pitch])   any Minecraft sound id (block.*, entity.*, item.*, ambient.*, music_disc.*, ui.*)
            time("day"|"noon"|"sunset"|"night"|"midnight"|"sunrise"|ticks)   weather("clear"|"rain"|"thunder")
            atmosphere("day"|"sunset"|"night"|"cave"|"storm"|"rain"|"dawn")   time + weather preset
            command("any minecraft command")      e.g. command("effect give @a minecraft:darkness 6"), command("summon minecraft:lightning_bolt ~ ~ ~5")
            Automatic: equipping a torch/lantern makes it night until it is put away (disable with #atmosphere=off);
            equipping any item plays the equip sound (item(..., sound=false) to mute).
            Good sounds: block.stone.break, block.wood.break, entity.generic.eat, entity.player.burp, entity.player.levelup,
              entity.experience_orb.pickup, entity.firework_rocket.blast, entity.generic.explode, entity.player.hurt, block.chest.open,
              item.trident.thunder, entity.lightning_bolt.thunder, block.note_block.bell, ui.toast.challenge_complete, entity.fishing_bobber.splash

            ## Particles
            particle("effect", "bone", x, y, z, key=value, ...)     start an emitter (x/y/z = offset in blocks, optional)
            particleBurst("effect", "bone", count=30, ...)          one-shot burst at this tick (can be repeated later)
            particleStop("bone" | "effect" | "id" | "all" [, "effect"])   soft stop: no new particles, old ones finish
            particleHide(...) / particleShow(...)                   instant hide / show again
            particleDef("name", "base_effect", key=value, ...)      save a reusable custom effect, then use particle("name", ...)
            particleJson("name", '{"particle_effect": {...}}')      write a full Snowstorm/Bedrock particle JSON (one line, single quotes)
            "effect" can be:
              * a preset below (fire, sparks, magic, ...), optionally tuned with options
              * particle("custom", "bone", texture=..., color=..., ...) to build one from scratch
              * any vanilla particle id: "minecraft:flame" (or "vanilla:flame", or just "flame" when no preset has that name)
              * a file from the user's particle editor (listed below)
            Several different effects can run on the same bone at once; give them id=... to stop them separately.
            Timeline options (all effects): duration=<ticks> (auto stop), burst=true, id=<name>, x= y= z=
            """);

        out.append("\nOptions for BBS effects (presets, files, custom):\n");
        appendOptions(out, CineParticleLibrary.BBS_OPTIONS);
        out.append("Numbers accept ranges \"0.5..1.5\" (random per particle) or raw Molang (variable.particle_age, math.sin(...)).\n");

        out.append("\nOptions for vanilla particles:\n");
        appendOptions(out, CineParticleLibrary.VANILLA_OPTIONS);

        out.append("\nPresets:\n");
        for (CineParticleLibrary.Preset preset : CineParticleLibrary.presets())
        {
            out.append("  ").append(preset.id()).append(" - ").append(preset.description()).append('\n');
        }

        List<String> user = CineParticleLibrary.userEffects();
        out.append("\nUser particle files: ").append(user.isEmpty() ? "(none)" : String.join(", ", user)).append('\n');
        out.append("Bundled: ").append(String.join(", ", CineParticleLibrary.BUNDLED)).append('\n');

        List<String> vanilla = CineParticleLibrary.vanillaIds();
        out.append("\nVanilla particle types (").append(vanilla.size()).append("): ").append(String.join(", ", vanilla)).append('\n');
        out.append("Vanilla types that need options:\n");
        for (Map.Entry<String, String> entry : CineParticleLibrary.VANILLA_ARGUMENTS.entrySet())
        {
            out.append("  ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }

        out.append("""

            ## Block interactions (blocks attached to the actor or thrown from it)
            wearBlock("block" [, duration] [, slot="head"|"body"|"hand"] [, scale])   put a block on a body slot (e.g. pumpkin helmet)
            removeBlock([slot="head"])            remove a worn block; no slot = remove all
            orbitBlocks("block", count, radius, ticks [, speed] [, height])   blocks circle around the actor
                                                  e.g. orbitBlocks("diamond_block", 4, 1.8, 60, speed=1.5, height=1.2)
            throwBlock("block", x, y, z, ticks [, spin] [, arc] [, damage=true])   launch a block relative to the actor
                                                  x = right, y = up, z = in front (blocks); spin/arc tune the flight
                                                  or throwBlock("block", power=1.0, yaw=0, pitch=45, count=1) (power 1 = ~8 blocks)
                                                  damage=true hits the nearest actor where it lands (type=, amount=, target="name")
            dropBlock("block", height [, duration] [, damage=true])   drop a block onto the actor's head from 'height' blocks
                                                  options: offsetX=, offsetZ=, delay=; damage=true = "crush" on impact

            ## Block animations (30 built-in effects)
            blockAnim("block", "effect", duration=T, x=0, y=1, z=2, scale=1.0, easing="cubic_inout")
              position is relative to the actor (x right, y up, z front); options may be omitted.
              blockAnim("effect", duration=T) without a block reuses the block of the previous block command.
              effects: tnt_prime, explode, blink, pulse, glitch, overheat, orbit, throw, bounce, anvil_drop,
                       meteor, recoil, topple, vortex, magnet, pop_in, shrink_out, squash, melt, wobble,
                       float, flip, spiral_up, shockwave, shake, spin, shield_ring, collapse, teleport, shatter
              e.g. blockAnim("tnt", "tnt_prime", duration=30, x=0, y=1, z=2, scale=1.0, easing="cubic_inout")

            ## Damage system (cinematic hit reactions)
            damage(amount=4 [, type="hit"] [, knockback=1.0] [, dir="front"] [, shake=0.35] [, sound=true])
              short form: damage("heavy", strength=1.5)
              types: hit, heavy, crush, explosion, fire, freeze, poison, knockout
              dir: front, back, left, right, up (direction the hit comes from)
            hurtFlash(duration=10 [, color="#ff3333"])     red hurt overlay flash
            knockback(dx, dy, dz, duration=16 [, easing="cubic_out"])   push the actor in a direction
              or knockback(power=1.0, yaw=0, lift=0.3): yaw relative to the actor, 0 = backwards
            """);

        out.append("""

            ## Any other animatable property
            prop("property", value [, "target"] [, "easing"])   keyframes a form property at the current @tick
              value: number, true/false, "#RRGGBB", text, or {map}/[list] data
              target: "" = the actor, a particle id/effect/bone, a body-part bone, or a form path
            """);

        Form form = replay == null ? null : replay.form.get();

        if (form != null)
        {
            out.append("\n## Selected actor: ").append(replay.getName()).append('\n');

            try
            {
                out.append("Bones: ").append(String.join(", ", FormUtilsClient.getBones(form))).append('\n');
            }
            catch (RuntimeException e)
            {}

            List<String> properties = FormUtils.collectPropertyPaths(form);
            out.append("Animatable properties (for prop): ").append(String.join(", ", properties.stream().limit(160).toList())).append('\n');
        }

        out.append("""

            ## Example
            #units=deg
            #mode=absolute
            @tick 0 sine_inout
            camLook(40, 2.5, 1.4, 3, -1, 1.8, 2.5, "chest", "sine_inout")
            animate("right_arm", 0, 0, 0)
            particle("magic", "right_arm_end", id=charge)
            @tick 20 back_out(1.7) shift=-15%
            animate("right_arm", 150, 0, 10)
            particleBurst("star_burst", "right_arm_end", count=40, color="#7FD4FF")
            particle("minecraft:end_rod", "right_arm_end", count=3, speed=0.08, duration=30)
            @tick 40 sine_inout
            particleStop("charge")
            camShot("closeup", 30, "head", 30)
            animate("right_arm", 0, 0, 0)
            prop("color_overlay", "#80FF8080", "", "sine_inout")
            """);

        out.append("""

            ## Multi-Actor & Interaction
            @actor <name>                 route following @tick blocks to that replay; use @actor self/default to return to the selected replay
            spawnActor("name" [, "skinOrModel"] [, x, y, z [, yaw]] [, abs|rel|true|false])
                                          create or reposition a replay actor; coordinates are RELATIVE to the main actor by default (pass abs or true for world coords)
                                          optional skinOrModel is a local skin link/name or alex/steve; sets label if empty
            actorLabel("name")            label the active actor (also recognized by @actor <name> later in the same script)
            actorVisible(true|false)      keyframe the active form's visibility
            actorScale(scale)             keyframe a positive uniform form scale
            actorAlign("target", "front"|"back"|"left"|"right" [, distance])
            faceActor("target" [, duration])
            walkToActor("target" [, stopDistance [, speed]])
            followActor("target" [, distance [, duration [, speed]]])
            actorInteract("target", "handshake"|"hug"|"push"|"punch"|"highfive"|"tap"|"clash" [, duration])
                                          brings both actors into contact range and keys their poses; push/punch add recoil
            actorSwap("target")           exchange actor positions and body yaw
            actorAction("swing"|"swingOff"|"sneak"|"unsneak"|"sprint"|"unsprint"|"hurt"|"jump" [, duration])
            Actor targets match label or replay ID (full/partial, case-insensitive); #0, #1, ... selects by replay-list index.

            ## Cinema FX, Camera Modifiers, Subtitles, Audio & Markers
            Durations are ticks (20 ticks = 1 second); options may be supplied as key=value.
            fxLetterbox(ticks [, ratio])                    options: fadein, fadeout, color
            fxVignette(ticks [, intensity [, softness [, color]]])
                                                          options: radius, fadein, fadeout, color
            fxShake(ticks [, intensity [, frequency]])      options: roll, fade
            fxColorGrade(ticks [, preset | saturation [, contrast [, brightness [, hue]]]])
                                                          presets: warm, cold, noir, cinema, vibrant, fade_black, fade_white
                                                          options: tint, tint_alpha, fadein, fadeout
            fxMotionBlur(ticks [, strength])
            fxGrain(ticks [, intensity])                    options: size
            fxLens(ticks [, distortion])                    options: chroma
            fxWobble(ticks [, intensity])                    options: speed
            fxBlink(ticks [, open])
            fxCinematic(ticks [, preset])                   presets: vhs, vintage, dream, dirty, heat, fisheye, chroma; options: amount and effect channels
            fx("type", ticks, channel=value, ...)           generic numeric FX channels; types include letterbox, vignette, shake, colorgrade, motionblur, grain, lens, wobble, cinematic
            camFovPunch(ticks [, amount])                    options: punch, decay=elastic
            camDollyZoom(ticks [, distance])
            camSlowMo(ticks [, speed])                      speed is clamped to 0.01..1
            camEye("actor", ticks)                          options: fov, view=first|front|back
            camTrack("actor", ticks)                        options: fov, look=true|false
            subtitle("text", ticks [, color])               options: size, x, y, background, fadein, fadeout
            audio("path", ticks [, volume [, offset]])      path may be an asset path or a full link; options: volume, offset
            marker("label" [, color])                       add a film marker at the current tick

            ## Post-Process Shader Effects (real PostEffect library, 66 effects)
            postfx("effect_id", ticks [, intensity=1.0] [, fadein=N] [, fadeout=N] [, color="#RRGGBB"] [, param=value ...])
                                                            adds a real PostEffect shader layer (stackable; e.g. postfx("speed_lines", 40, density=120, length=0.6, fadein=5, fadeout=8))
            fxSpeedLines(ticks [, density=80 [, length=0.5]])
                                                            shortcut for postfx("speed_lines", ...); options: intensity, fadein, fadeout
            """);

        out.append("Available postfx IDs (").append(PostEffect.all().size()).append("):\n");
        for (String category : PostEffect.CATEGORIES)
        {
            List<PostEffect> effects = PostEffect.inCategory(category);
            out.append("  ").append(category).append(" (").append(effects.size()).append("): ");

            for (int i = 0; i < effects.size(); i++)
            {
                if (i > 0)
                {
                    out.append(", ");
                }

                PostEffect effect = effects.get(i);
                out.append(effect.id);

                if (effect.params.length > 0 || effect.hasColor())
                {
                    out.append('(');

                    for (int p = 0; p < effect.params.length; p++)
                    {
                        if (p > 0)
                        {
                            out.append(',');
                        }
                        out.append(effect.params[p].name());
                    }

                    if (effect.hasColor())
                    {
                        if (effect.params.length > 0)
                        {
                            out.append(',');
                        }
                        out.append("color");
                    }

                    out.append(')');
                }
            }

            out.append('\n');
        }

        out.append("\n## Any camera or action clip\n");
        out.append("clip(\"name\", ticks, setting=value, ...)     adds a camera clip at this tick (modifiers affect the camera clips under them)\n");
        out.append("action(\"name\", ticks, setting=value, ...)   adds an action clip to the selected character\n");
        out.append("A number setting can ramp over the clip: setting=0>1. idle and dolly also take x, y, z, yaw, pitch in actor space.\n");
        out.append("Camera clips and their settings:\n").append(CineClipFields.describe(false));
        out.append("Action clips and their settings:\n").append(CineClipFields.describe(true));

        return out.toString();
    }

    private static void appendOptions(StringBuilder out, Map<String, String> options)
    {
        for (Map.Entry<String, String> entry : options.entrySet())
        {
            out.append("  ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }
    }
}
