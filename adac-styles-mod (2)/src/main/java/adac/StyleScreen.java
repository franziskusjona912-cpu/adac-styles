package adac;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class StyleScreen extends Screen {
    record Choice(String name, String pack, Integer color) {}

    static final String T = "assets/minecraft/textures/";
    static final Map<String, String> CATS = new LinkedHashMap<>();
    static final Map<String, Integer> COLORS = new LinkedHashMap<>();
    static final Map<String, Choice> SELECTED = new HashMap<>();

    static void cat(String name, String regex) { CATS.put(name, regex); }
    static {
        cat("Sword", "item/(netherite|diamond)_sword\\..*");
        cat("Axe", "item/(netherite|diamond)_axe\\..*");
        cat("Pickaxe", "item/(netherite|diamond)_pickaxe\\..*");
        cat("Shovel", "item/(netherite|diamond)_shovel\\..*");
        cat("Anchor", "(block|item)/respawn_anchor.*");
        cat("Glowstone", "block/glowstone\\..*");
        cat("Ender Pearl", "item/ender_pearl\\..*");
        cat("Totem", "item/totem_of_undying\\..*");
        cat("Golden Apple", "item/(enchanted_)?golden_apple\\..*");
        cat("Shield", "entity/shield.*");
        cat("Obsidian", "block/(crying_)?obsidian\\..*");
        cat("End Crystal", "entity/end_crystal/.*");
        cat("Crystal Item", "item/end_crystal\\..*");
        cat("Crystal Shape", null);
        cat("XP Bottle", "item/experience_bottle\\..*");
        cat("Cobweb", "block/cobweb\\..*");
        cat("Armor", "entity/equipment/humanoid(_leggings)?/(netherite|diamond)\\..*");
        cat("Armor Items", "item/(netherite|diamond)_(helmet|chestplate|leggings|boots)\\..*");
        cat("Glint", "misc/enchanted_glint.*");
        cat("Glint Pattern", null);
        cat("Inventory", "gui/container/inventory\\..*");
        cat("Particles", null);
        String[] n = {"Red","Crimson","Orange","Gold","Yellow","Lime","Green","Emerald","Turquoise","Cyan","Ice Blue",
                "Sky Blue","Blue","Navy","Indigo","Purple","Magenta","Pink","White","Gray","Black",
                "Scarlet","Coral","Amber","Mint","Teal","Aqua","Royal Blue","Lavender","Brown"};
        int[] c = {0xff3030,0xb0102a,0xff8a20,0xffc830,0xfff040,0xa0ff30,0x30d060,0x10a070,0x30e0c0,0x30e8ff,0xb0e0ff,
                0x60b8ff,0x3070ff,0x3040b0,0x6a50e0,0xa050ff,0xf040e0,0xff80c0,0xffffff,0x999999,0x44444c,
                0xff2400,0xff7f60,0xffb000,0x98ffcc,0x008080,0x00ffff,0x4169e1,0xc8a8ff,0x8b5a2b};
        for (int i = 0; i < n.length; i++) COLORS.put(n[i], c[i]);
    }

    private final Map<String, Map<String, byte[]>> packs = new TreeMap<>();
    private String cat = "Sword";
    private String message = "Put pack ZIPs into your resourcepacks folder.";

    public StyleScreen() {
        super(Component.literal("ADAC Styles"));
        try (DirectoryStream<Path> dir = Files.newDirectoryStream(packDir(), "*.zip")) {
            for (Path p : dir) read(p);
        } catch (IOException e) {
            message = "Could not read resourcepacks.";
        }
    }

    static Path packDir() { return FabricLoader.getInstance().getGameDir().resolve("resourcepacks"); }

    private void read(Path file) throws IOException {
        Map<String, byte[]> m = new HashMap<>();
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (ZipEntry e : Collections.list(zip.entries())) {
                int i = e.getName().indexOf(T);
                if (i < 0 || e.isDirectory() || !e.getName().matches(".*\\.png(\\.mcmeta)?")) continue;
                String k = e.getName().substring(i + T.length())
                        .replaceAll("^models/armor/(netherite|diamond)_layer_1", "entity/equipment/humanoid/$1")
                        .replaceAll("^models/armor/(netherite|diamond)_layer_2", "entity/equipment/humanoid_leggings/$1");
                try (InputStream in = zip.getInputStream(e)) { m.put(k, in.readAllBytes()); }
            }
        }
        if (!m.isEmpty()) packs.put(file.getFileName().toString().replace(".zip", ""), m);
    }

    private List<Choice> choices() {
        List<Choice> list = new ArrayList<>();
        list.add(new Choice("Default", null, null));
        if (cat.equals("Particles")) { list.add(new Choice("No Explosions", null, 0)); return list; }
        if (cat.equals("Crystal Shape")) { for (String n : new String[]{"3D Cube", "3D Diamond", "3D Tower"}) list.add(new Choice(n, null, 0)); return list; }
        if (cat.equals("Glint Pattern")) { for (String n : new String[]{"Dots", "Waves", "Grid"}) list.add(new Choice(n, null, 0)); return list; }
        Pattern p = Pattern.compile(CATS.get(cat));
        String first = null;
        for (var e : packs.entrySet()) {
            if (e.getValue().keySet().stream().noneMatch(k -> p.matcher(k).matches())) continue;
            list.add(new Choice(e.getKey(), e.getKey(), null));
            if (first == null) first = e.getKey();
        }
        if (first != null && !cat.equals("Glint")) {
            String[] styles = {"Fire Fade", "Ocean Fade", "Rainbow", "Outline", "Inverted"};
            for (int i = 0; i < styles.length; i++) list.add(new Choice(styles[i], first, -1 - i));
        }
        for (var c : COLORS.entrySet()) {
            if (cat.equals("Glint")) list.add(new Choice(c.getKey(), null, c.getValue()));
            else if (first != null) list.add(new Choice(c.getKey(), first, c.getValue()));
        }
        return list;
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 16).build());
    }

    @Override
    protected void init() {
        int i = 0;
        for (String c : CATS.keySet()) {
            button((c.equals(cat) ? "> " : "") + c, 6 + (i / 12) * 82, 24 + (i % 12) * 18, 80, () -> { cat = c; rebuildWidgets(); });
            i++;
        }
        int x = 178, w = Math.max(50, (width - x - 8) / 4);
        int j = 0;
        for (Choice c : choices()) {
            Choice now = SELECTED.get(cat);
            boolean on = now == null ? c.name().equals("Default") : now.equals(c);
            button((on ? "> " : "") + c.name(), x + (j % 4) * w, 24 + (j / 4) * 18, w - 2, () -> {
                if (c.name().equals("Default")) SELECTED.remove(cat); else SELECTED.put(cat, c);
                rebuildWidgets();
            });
            j++;
        }
        button("Load", width - 108, height - 22, 100, this::load);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        g.fillGradient(0, 0, width, height, 0xF07A0F0F, 0xF0F08C00);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        g.drawString(font, "ADAC Styles", 8, 8, 0xFFFFB347);
        g.drawString(font, message, 8, height - 18, 0xFFFFFFFF);
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static int mix(int a, int b, float f) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) out |= (int) (((a >> s) & 255) * (1 - f) + ((b >> s) & 255) * f) << s;
        return out;
    }

    private static byte[] tint(byte[] data, int color) throws IOException {
        BufferedImage in = ImageIO.read(new ByteArrayInputStream(data));
        BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < in.getHeight(); y++) for (int x = 0; x < in.getWidth(); x++) {
            int p = in.getRGB(x, y);
            double l = Math.min(1, (((p >> 16) & 255) * .3 + ((p >> 8) & 255) * .59 + (p & 255) * .11) / 255 * 1.3);
            float f = (float) y / in.getHeight();
            int c = switch (color) {
                case -1 -> mix(0xffe040, 0xe01020, f);
                case -2 -> mix(0x60ffff, 0x2030c0, f);
                case -3 -> java.awt.Color.HSBtoRGB((float) (x + y) / (in.getWidth() + in.getHeight()), .7f, 1);
                default -> color;
            };
            int rgb = ((int) (l * ((c >> 16) & 255)) << 16) | ((int) (l * ((c >> 8) & 255)) << 8) | (int) (l * (c & 255));
            if (color == -4) {
                boolean edge = x == 0 || y == 0 || x == in.getWidth() - 1 || y == in.getHeight() - 1
                        || (in.getRGB(x - 1, y) >>> 24) == 0 || (in.getRGB(x + 1, y) >>> 24) == 0
                        || (in.getRGB(x, y - 1) >>> 24) == 0 || (in.getRGB(x, y + 1) >>> 24) == 0;
                rgb = edge ? 0xffffff : p & 0xffffff;
            }
            if (color == -5) rgb = ~p & 0xffffff;
            out.setRGB(x, y, (p & 0xff000000) | rgb);
        }
        return png(out);
    }

    private static byte[] glint(int color, String pattern) throws IOException {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) {
            double v = switch (pattern) {
                case "Dots" -> (x % 8 < 3 && y % 8 < 3) ? .8 : 0;
                case "Waves" -> Math.max(0, Math.sin((y + 5 * Math.sin(x * Math.PI / 16)) * Math.PI / 8)) * .7;
                case "Grid" -> (x % 16 < 2 || y % 16 < 2) ? .7 : 0;
                default -> Math.max(0, Math.sin((x + y) * Math.PI / 16)) * .7;
            };
            img.setRGB(x, y, ((int) (v * ((color >> 16) & 255)) << 16)
                    | ((int) (v * ((color >> 8) & 255)) << 8) | (int) (v * (color & 255)));
        }
        return png(img);
    }

    private static void write(Path root, String path, byte[] data) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.write(file, data);
    }

    private void load() {
        Path root = packDir().resolve("ADAC_Styles");
        try {
            if (Files.exists(root)) try (var walk = Files.walk(root)) {
                for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
            write(root, "pack.mcmeta", "{\"pack\":{\"description\":\"ADAC Styles\",\"min_format\":75,\"max_format\":75}}".getBytes());
            for (var s : SELECTED.entrySet()) {
                String name = s.getKey();
                Choice c = s.getValue();
                if (name.equals("Particles")) {
                    byte[] empty = png(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
                    for (int i = 0; i < 16; i++) write(root, T + "particle/explosion_" + i + ".png", empty);
                } else if (name.equals("Crystal Shape")) {
                    write(root, "assets/minecraft/models/item/end_crystal.json", model(c.name()).getBytes());
                } else if (name.equals("Glint Pattern")) {
                    Choice color = SELECTED.get("Glint");
                    int rgb = color != null && color.color() != null ? color.color() : 0xa050ff;
                    for (String part : new String[]{"item", "armor"})
                        write(root, T + "misc/enchanted_glint_" + part + ".png", glint(rgb, c.name()));
                } else if (name.equals("Glint") && c.pack() == null) {
                    if (SELECTED.containsKey("Glint Pattern")) continue;
                    for (String part : new String[]{"item", "armor"})
                        write(root, T + "misc/enchanted_glint_" + part + ".png", glint(c.color(), "Stripes"));
                } else {
                    for (var f : packs.getOrDefault(c.pack(), Map.of()).entrySet()) {
                        if (!f.getKey().matches(CATS.get(name))) continue;
                        byte[] d = c.color() != null && f.getKey().endsWith(".png") ? tint(f.getValue(), c.color()) : f.getValue();
                        write(root, T + f.getKey(), d);
                        if (f.getKey().equals("entity/shield.png")) {
                            write(root, T + "entity/shield_base.png", d);
                            write(root, T + "entity/shield_base_nopattern.png", d);
                        }
                    }
                }
            }
            var repo = minecraft.getResourcePackRepository();
            repo.reload();
            if (repo.getSelectedIds().contains("file/ADAC_Styles")) {
                minecraft.reloadResourcePacks();
            } else {
                repo.addPack("file/ADAC_Styles");
                minecraft.options.updateResourcePacks(repo);
            }
            message = "Loaded!";
        } catch (IOException e) {
            message = "Error: " + e.getMessage();
        }
    }

    private static String cube(int a, int b, String tex) {
        StringBuilder faces = new StringBuilder();
        for (String d : new String[]{"up", "down", "north", "south", "east", "west"})
            faces.append(faces.isEmpty() ? "" : ",").append("\"" + d + "\":{\"texture\":\"" + tex + "\",\"uv\":[0,0,16,16]}");
        return "{\"from\":[" + a + "," + a + "," + a + "],\"to\":[" + b + "," + b + "," + b + "],\"faces\":{" + faces + "}}";
    }

    private static String model(String shape) {
        String parts = switch (shape) {
            case "3D Diamond" -> cube(3, 13, "#g").replace("\"faces\"", "\"rotation\":{\"origin\":[8,8,8],\"axis\":\"y\",\"angle\":45},\"faces\"") + "," + cube(6, 10, "#c");
            case "3D Tower" -> cube(0, 6, "#c") + "," + cube(5, 11, "#g") + "," + cube(10, 16, "#c");
            default -> cube(2, 14, "#g") + "," + cube(5, 11, "#c");
        };
        return "{\"parent\":\"minecraft:block/block\",\"textures\":{\"g\":\"minecraft:block/glass\",\"c\":\"minecraft:block/amethyst_block\",\"particle\":\"minecraft:block/glass\"},\"elements\":["
                + parts + "]}";
    }
}
