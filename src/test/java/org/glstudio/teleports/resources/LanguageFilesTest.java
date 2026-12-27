package org.glstudio.teleports.resources;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every bundled language has the keys and placeholders of English, in the messages and in the menus.
 */
class LanguageFilesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[A-Za-z0-9_.-]+}|%[A-Za-z0-9_.-]+%");

    @Test
    void everyLanguageHasTheKeysAndPlaceholdersOfEnglish() throws IOException {
        Path folder = RESOURCES.resolve("lang");
        YamlConfiguration english = yaml(folder.resolve("lang_en.yml"));
        List<String> problems = new ArrayList<>();
        List<Path> files = ymlFiles(folder);
        assertTrue(files.size() >= 2, "expected lang_en.yml and lang_es.yml");
        for (Path file : files) {
            compare(english, yaml(file), RESOURCES.relativize(file).toString(), problems);
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void everyMenuHasTheSameItemsInEveryLanguage() throws IOException {
        Path menus = RESOURCES.resolve("menus");
        if (!Files.isDirectory(menus)) return;
        Path english = menus.resolve("en");
        List<String> problems = new ArrayList<>();
        List<Path> languages;
        try (Stream<Path> list = Files.list(menus)) {
            languages = list.filter(Files::isDirectory).sorted().toList();
        }
        assertTrue(languages.size() >= 2, "expected menus/en and menus/es");
        for (Path language : languages) {
            Set<String> expected = relative(english);
            Set<String> actual = relative(language);
            if (!expected.equals(actual)) problems.add(language.getFileName() + " has other menus: " + actual);
            for (String name : expected) {
                if (!actual.contains(name)) continue;
                compare(yaml(english.resolve(name)), yaml(language.resolve(name)),
                        RESOURCES.relativize(language.resolve(name)).toString(), problems);
            }
        }
        assertEquals(List.of(), problems);
    }

    private static void compare(YamlConfiguration expected, YamlConfiguration actual, String where, List<String> problems) {
        Set<String> keys = expected.getKeys(true);
        if (!keys.equals(actual.getKeys(true))) {
            Set<String> missing = new TreeSet<>(keys);
            missing.removeAll(actual.getKeys(true));
            Set<String> extra = new TreeSet<>(actual.getKeys(true));
            extra.removeAll(keys);
            problems.add(where + ": missing " + missing + ", extra " + extra);
            return;
        }
        for (String key : keys) {
            if (expected.isConfigurationSection(key)) continue;
            if (!placeholders(expected.get(key)).equals(placeholders(actual.get(key)))) {
                problems.add(where + ": " + key + " has other placeholders");
            }
        }
    }

    private static Set<String> placeholders(Object value) {
        Set<String> found = new TreeSet<>();
        Matcher matcher = PLACEHOLDER.matcher(String.valueOf(value));
        while (matcher.find()) found.add(matcher.group());
        return found;
    }

    private static Set<String> relative(Path folder) throws IOException {
        Set<String> names = new TreeSet<>();
        for (Path file : ymlFiles(folder)) names.add(folder.relativize(file).toString());
        return names;
    }

    private static List<Path> ymlFiles(Path folder) throws IOException {
        try (Stream<Path> walk = Files.walk(folder)) {
            return walk.filter(path -> path.toString().endsWith(".yml")).sorted().toList();
        }
    }

    private static YamlConfiguration yaml(Path file) {
        return YamlConfiguration.loadConfiguration(file.toFile());
    }
}
