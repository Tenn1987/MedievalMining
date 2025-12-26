package com.brandon.globaleconomy.config;

import org.bukkit.plugin.java.JavaPlugin;
import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class NameLoader {

    private final Map<String, List<String>> namesByNation = new HashMap<>();

    /**
     * Construct with the plugin instance so we can log cleanly and locate the data folder.
     *
     * Usage in PluginCore:
     *   NameLoader nameLoader = new NameLoader(this);
     */
    public NameLoader(JavaPlugin plugin) {
        File dataFolder = plugin.getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            plugin.getLogger().warning("[NameLoader] Could not create data folder: " + dataFolder.getAbsolutePath());
        }

        File file = new File(dataFolder, "names.yml");

        // Create default file if missing
        if (!file.exists()) {
            plugin.getLogger().info("[NameLoader] names.yml not found. Creating default: " + file.getAbsolutePath());
            try {
                writeDefaultNamesFile(file);
            } catch (IOException e) {
                plugin.getLogger().warning("[NameLoader] Failed to create default names.yml: " + e.getMessage());
            }
        } else {
            plugin.getLogger().info("[NameLoader] Loading names from: " + file.getAbsolutePath());
        }

        loadNames(plugin, file);
    }

    @SuppressWarnings("unchecked")
    private void loadNames(JavaPlugin plugin, File file) {
        try (InputStream is = new FileInputStream(file)) {
            Yaml yaml = new Yaml();
            Object root = yaml.load(is);

            if (!(root instanceof Map<?, ?> map)) {
                plugin.getLogger().warning("[NameLoader] names.yml did not load as a map. Using empty names.");
                return;
            }

            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String nation = String.valueOf(entry.getKey());

                Object val = entry.getValue();
                List<String> names = new ArrayList<>();

                if (val instanceof List<?> list) {
                    for (Object o : list) {
                        if (o != null) names.add(String.valueOf(o));
                    }
                } else if (val instanceof String s) {
                    // allow single string for convenience
                    names.add(s);
                }

                if (!names.isEmpty()) {
                    namesByNation.put(nation, names);
                }
            }

            plugin.getLogger().info("[NameLoader] Loaded nations: " + namesByNation.keySet());

        } catch (FileNotFoundException e) {
            // Should not happen due to create-on-missing, but keep it safe.
            plugin.getLogger().warning("[NameLoader] names.yml not found even after create attempt.");
        } catch (Exception e) {
            plugin.getLogger().warning("[NameLoader] Failed to load names.yml: " + e.getMessage());
        }
    }

    private void writeDefaultNamesFile(File file) throws IOException {
        if (file.getParentFile() != null && !file.getParentFile().exists()) {
            // Ensure plugins/MedievalMining exists
            file.getParentFile().mkdirs();
        }

        String defaultYaml =
                "# MedievalMining worker names by nation/culture\n" +
                        "# Format:\n" +
                        "# NationName:\n" +
                        "#   - Name1\n" +
                        "#   - Name2\n" +
                        "\n" +
                        "England:\n" +
                        "  - William\n  - Thomas\n  - John\n  - Robert\n  - Henry\n" +
                        "France:\n" +
                        "  - Pierre\n  - Jean\n  - Louis\n  - Jacques\n  - Philippe\n" +
                        "Spain:\n" +
                        "  - Diego\n  - Fernando\n  - Alonso\n  - Pedro\n  - Juan\n" +
                        "Ottoman:\n" +
                        "  - Mehmed\n  - Ahmed\n  - Mustafa\n  - Suleiman\n  - Selim\n" +
                        "Persia:\n" +
                        "  - Ali\n  - Reza\n  - Hassan\n  - Abbas\n  - Farid\n" +
                        "Egypt:\n" +
                        "  - Hassan\n  - Ibrahim\n  - Mahmoud\n  - Youssef\n  - Omar\n";

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(defaultYaml);
        }
    }

    public List<String> getNames(String nation) {
        return namesByNation.getOrDefault(nation, Collections.emptyList());
    }

    public Set<String> getNations() {
        return namesByNation.keySet();
    }

    public String getRandomName(String nation, Set<String> usedNames) {
        List<String> names = getNames(nation);
        if (names == null || names.isEmpty()) return "Worker";

        List<String> unused = new ArrayList<>(names);
        unused.removeAll(usedNames);

        Random r = new Random();
        if (unused.isEmpty()) return names.get(r.nextInt(names.size()));
        return unused.get(r.nextInt(unused.size()));
    }
}
