package mchorse.bbs_mod.shadergraph;

import mchorse.bbs_mod.triggers.FlowGraph;
import mchorse.bbs_mod.triggers.FlowNode;

import java.util.function.UnaryOperator;

public class ShaderGraphPresets
{
    public static final String[] IDS = {"empty", "sunburst", "underwater", "dream", "comic", "kaleidoscope", "fog"};

    private final FlowGraph graph = new FlowGraph();
    private final UnaryOperator<String> names;

    public static FlowGraph create(String id, int firstId, UnaryOperator<String> names)
    {
        ShaderGraphPresets builder = new ShaderGraphPresets(firstId, names);

        switch (id)
        {
            case "sunburst" -> builder.sunburst();
            case "underwater" -> builder.underwater();
            case "dream" -> builder.dream();
            case "comic" -> builder.comic();
            case "kaleidoscope" -> builder.kaleidoscope();
            case "fog" -> builder.fog();
            default -> builder.empty();
        }

        return builder.graph;
    }

    private ShaderGraphPresets(int firstId, UnaryOperator<String> names)
    {
        this.graph.nextId = Math.max(1, firstId);
        this.names = names;
    }

    private FlowNode node(String type, float x, float y, String... params)
    {
        FlowNode node = this.graph.add(type, x, y);

        for (int i = 0; i + 1 < params.length; i += 2)
        {
            node.params.put(params[i], params[i + 1]);
        }

        return node;
    }

    private FlowNode parameter(String name, String value, float x, float y)
    {
        return this.node(ShaderNodes.PARAM, x, y, "name", this.names.apply(name), "default", value);
    }

    private FlowNode color(String name, String value, float x, float y)
    {
        return this.node(ShaderNodes.COLOR_PARAM, x, y, "name", this.names.apply(name), "default", value);
    }

    private void wire(FlowNode from, String pin, FlowNode to, String input)
    {
        this.graph.linkData(from.id, pin, to.id, input);
    }

    private void empty()
    {
        this.wire(this.node("sg_scene", 0, 0), "color", this.node(ShaderNodes.OUTPUT, 240, 0), "color");
    }

    private void sunburst()
    {
        FlowNode sun = this.node("sg_sun", 0, 0);
        FlowNode size = this.parameter("size", "0.12", 0, 90);
        FlowNode power = this.parameter("power", "1", 0, 170);
        FlowNode tint = this.color("color", "#ffd9a0", 0, 250);
        FlowNode glow = this.node("sg_glow", 220, 0);
        FlowNode rays = this.node("sg_rays", 220, 90, "count", "9");
        FlowNode shaped = this.node("sg_multiply", 440, 60);
        FlowNode light = this.node("sg_add", 640, 0);
        FlowNode strength = this.node("sg_multiply", 440, 160);
        FlowNode lit = this.node("sg_multiply", 840, 60);
        FlowNode tinted = this.node("sg_multiply", 1040, 60);
        FlowNode scene = this.node("sg_scene", 1040, -30);
        FlowNode sum = this.node("sg_add", 1240, 0);
        FlowNode output = this.node(ShaderNodes.OUTPUT, 1440, 0);

        this.wire(sun, "uv", glow, "center");
        this.wire(size, "value", glow, "radius");
        this.wire(sun, "uv", rays, "center");
        this.wire(glow, "value", shaped, "a");
        this.wire(rays, "value", shaped, "b");
        this.wire(glow, "value", light, "a");
        this.wire(shaped, "result", light, "b");
        this.wire(sun, "visible", strength, "a");
        this.wire(power, "value", strength, "b");
        this.wire(light, "result", lit, "a");
        this.wire(strength, "result", lit, "b");
        this.wire(lit, "result", tinted, "a");
        this.wire(tint, "color", tinted, "b");
        this.wire(scene, "color", sum, "a");
        this.wire(tinted, "result", sum, "b");
        this.wire(sum, "result", output, "color");
    }

    private void underwater()
    {
        FlowNode amount = this.parameter("ripple", "0.006", 0, 0);
        FlowNode wave = this.node("sg_wave", 220, 0, "frequency", "24", "speed", "1.6");
        FlowNode scene = this.node("sg_scene", 440, 0);
        FlowNode tint = this.color("color", "#5fb8d8", 440, 80);
        FlowNode tinted = this.node("sg_multiply", 660, 0);
        FlowNode output = this.node(ShaderNodes.OUTPUT, 880, 0);

        this.wire(amount, "value", wave, "amount");
        this.wire(wave, "uv", scene, "uv");
        this.wire(scene, "color", tinted, "a");
        this.wire(tint, "color", tinted, "b");
        this.wire(tinted, "result", output, "color");
    }

    private void dream()
    {
        FlowNode radius = this.parameter("blur", "14", 0, 0);
        FlowNode power = this.parameter("power", "0.45", 0, 80);
        FlowNode blur = this.node("sg_blur", 220, 0);
        FlowNode dimmed = this.node("sg_multiply", 440, 0);
        FlowNode screen = this.node("sg_screen", 660, 0);
        FlowNode output = this.node(ShaderNodes.OUTPUT, 880, 0);

        this.wire(radius, "value", blur, "radius");
        this.wire(blur, "color", dimmed, "a");
        this.wire(power, "value", dimmed, "b");
        this.wire(dimmed, "result", screen, "b");
        this.wire(screen, "color", output, "color");
    }

    private void comic()
    {
        FlowNode levels = this.parameter("levels", "5", 0, 0);
        FlowNode thickness = this.parameter("thickness", "1.5", 0, 80);
        FlowNode posterize = this.node("sg_posterize", 220, 0);
        FlowNode edges = this.node("sg_edges", 220, 80);
        FlowNode ink = this.node("sg_one_minus", 440, 80);
        FlowNode drawn = this.node("sg_multiply", 660, 0);
        FlowNode output = this.node(ShaderNodes.OUTPUT, 880, 0);

        this.wire(levels, "value", posterize, "levels");
        this.wire(thickness, "value", edges, "thickness");
        this.wire(edges, "value", ink, "value");
        this.wire(posterize, "color", drawn, "a");
        this.wire(ink, "result", drawn, "b");
        this.wire(drawn, "result", output, "color");
    }

    private void kaleidoscope()
    {
        FlowNode angle = this.parameter("angle", "0", 0, 0);
        FlowNode count = this.parameter("count", "6", 0, 80);
        FlowNode mirror = this.node("sg_kaleidoscope", 220, 0);
        FlowNode rotate = this.node("sg_rotate", 440, 0);
        FlowNode scene = this.node("sg_scene", 660, 0);
        FlowNode output = this.node(ShaderNodes.OUTPUT, 880, 0);

        this.wire(count, "value", mirror, "count");
        this.wire(mirror, "uv", rotate, "uv");
        this.wire(angle, "value", rotate, "angle");
        this.wire(rotate, "uv", scene, "uv");
        this.wire(scene, "color", output, "color");
    }

    private void fog()
    {
        FlowNode depth = this.node("sg_depth", 0, 0);
        FlowNode start = this.parameter("start", "8", 0, 60);
        FlowNode end = this.parameter("end", "64", 0, 140);
        FlowNode tint = this.color("color", "#b8c4d0", 220, 100);
        FlowNode amount = this.node("sg_smoothstep", 220, 0);
        FlowNode output = this.node(ShaderNodes.OUTPUT, 440, 0);

        this.wire(depth, "distance", amount, "value");
        this.wire(start, "value", amount, "low");
        this.wire(end, "value", amount, "high");
        this.wire(tint, "color", output, "color");
        this.wire(amount, "result", output, "alpha");
    }
}
