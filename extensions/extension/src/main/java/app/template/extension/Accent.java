package app.template.extension;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.res.loader.ResourcesLoader;
import android.content.res.loader.ResourcesProvider;
import android.graphics.Color;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Collections;
import java.util.TreeMap;

/** Overrides the app's color resources with a generated resource table (Android 11+). */
final class Accent {
    private static final ResourcesLoader LOADER = new ResourcesLoader();
    private static ResourcesProvider provider;

    private static String current = "";

    static void apply(Activity a) {
        TreeMap<Integer, Integer> colors = wanted(a);
        String key = colors.toString();
        try {
            a.getResources().addLoaders(LOADER);
            if (key.equals(current) || (colors.isEmpty() && current.isEmpty())) return;
            ResourcesProvider old = provider;
            provider = colors.isEmpty() ? null : build(a, colors);
            LOADER.setProviders(provider == null
                    ? Collections.emptyList() : Collections.singletonList(provider));
            if (old != null) old.close();
            current = key;
        } catch (Exception e) {
            android.util.Log.e("KH Patches", "Color override failed", e);
            android.widget.Toast.makeText(a, "KH Patches colors failed: " + e, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private static TreeMap<Integer, Integer> wanted(Activity a) {
        TreeMap<Integer, Integer> colors = new TreeMap<>();
        if (Morphe.amoled(a) || AmazeSkin.on(a)) {
            for (String entry : Morphe.names(a, "morphe_amoled_colors")) {
                // "name" means black, "name=ff0d0d0d" gives another shade.
                String[] parts = entry.split("=");
                put(a, colors, parts[0], parts.length > 1 ? (int) Long.parseLong(parts[1], 16) : Color.BLACK);
            }
        }
        String[] accents = Morphe.names(a, "morphe_accent");
        if (accents.length == 0 || !Morphe.prefs(a).contains("accent")) return colors;
        int color = Morphe.prefs(a).getInt("accent", 0);
        if (accents[0].equals("uc")) {
            universalCopy(a, colors, color);
            return colors;
        }
        if (accents[0].equals("md3")) {
            material3(a, colors, color);
            return colors;
        }
        for (String name : accents) {
            // Selection backgrounds stay translucent.
            put(a, colors, name, name.endsWith("_background") ? (color & 0xffffff) | 0x33000000 : color);
        }
        put(a, colors, "onPrimary", Color.luminance(color) > 0.35f ? Color.BLACK : Color.WHITE);
        return colors;
    }

    /** Material 3 apps such as Aegis name a light and a dark set of color roles. */
    private static void material3(Activity a, TreeMap<Integer, Integer> colors, int color) {
        for (String mode : new String[]{"light", "dark"}) {
            boolean dark = mode.equals("dark");
            int container = mix(color, dark ? Color.BLACK : Color.WHITE, dark ? 0.55f : 0.75f);
            int onContainer = mix(color, dark ? Color.WHITE : Color.BLACK, 0.75f);
            for (String role : new String[]{"primary", "secondary", "tertiary"}) {
                String name = "md_theme_" + mode + "_";
                String upper = Character.toUpperCase(role.charAt(0)) + role.substring(1);
                put(a, colors, name + role, color);
                put(a, colors, name + "on" + upper, textOn(color));
                put(a, colors, name + role + "Container", container);
                put(a, colors, name + "on" + upper + "Container", onContainer);
            }
        }
    }

    /** Universal Copy uses the same color names in light and dark mode. */
    private static void universalCopy(Activity a, TreeMap<Integer, Integer> colors, int color) {
        boolean night = (a.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        // Darken bright colors in light mode, so they stay readable on white.
        int primary = !night && Color.luminance(color) > 0.35f ? mix(color, Color.BLACK, 0.35f) : color;
        int container = night ? mix(color, Color.BLACK, 0.55f) : primary;
        int onContainer = night ? mix(color, Color.WHITE, 0.75f) : textOn(primary);

        for (String name : new String[]{"uc_primary", "uc_secondary", "uc_halo_tail", "colorPrimary",
                "colorPrimaryDark"}) {
            put(a, colors, name, primary);
        }
        put(a, colors, "uc_on_primary", textOn(primary));
        put(a, colors, "uc_primary_container", container);
        put(a, colors, "uc_on_primary_container", onContainer);
        // The secondary color is the purple behind icons, tabs and buttons.
        put(a, colors, "uc_secondary_container", mix(color, night ? Color.BLACK : Color.WHITE, night ? 0.6f : 0.75f));
        put(a, colors, "uc_on_secondary_container", mix(color, night ? Color.WHITE : Color.BLACK, 0.6f));
        put(a, colors, "uc_on_secondary", textOn(primary));
        put(a, colors, "uc_inverse_primary", mix(color, night ? Color.BLACK : Color.WHITE, 0.4f));
        put(a, colors, "uc_zone_selected_fill", (primary & 0xffffff) | 0x3d000000);
        put(a, colors, "uc_zone_preview_stroke", (primary & 0xffffff) | 0x66000000);
    }

    private static int textOn(int color) {
        return Color.luminance(color) > 0.35f ? Color.BLACK : Color.WHITE;
    }

    private static int mix(int from, int to, float amount) {
        return Color.rgb(
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * amount),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * amount),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount));
    }

    private static ResourcesProvider build(Activity a, TreeMap<Integer, Integer> colors) throws Exception {
        File file = new File(a.getCacheDir(), "morphe_accent.arsc");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(ArscTable.colors(a.getPackageName(), colors));
        }
        try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) {
            return ResourcesProvider.loadFromTable(fd, null);
        }
    }

    private static void put(Activity a, TreeMap<Integer, Integer> colors, String name, int value) {
        int id = Morphe.res(a, name, "color");
        if (id != 0) colors.put(id, value);
    }
}
