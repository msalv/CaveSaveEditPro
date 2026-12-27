package com.leo.cse.frontend.dialogs.savedata;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Known values for the video and language options of Cave Story+ (2026)
 * Save.dat. Values are the identifiers stored in the file; labels are the
 * names shown by the game.
 */
final class SaveDataOptions {
    private SaveDataOptions() {
    }

    static final class Choice<T> {
        final T value;
        final String label;

        Choice(T value, String label) {
            this.value = value;
            this.label = label;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Choice)) {
                return false;
            }
            final Choice<?> other = (Choice<?>) o;
            return Objects.equals(value, other.value) && Objects.equals(label, other.label);
        }

        @Override
        public int hashCode() {
            return Objects.hash(value, label);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * Shader values are folder names under data/Shader; labels are the "name"
     * fields from each folder's Metadata.json.
     */
    static final List<Choice<String>> SHADERS = Collections.unmodifiableList(Arrays.asList(
            new Choice<>("Stretch", "Stretch"),
            new Choice<>("Sharp", "Sharp"),
            new Choice<>("CRT-Curved", "CRT (Curved)"),
            new Choice<>("CRT-Flat", "CRT (Flat)")
    ));

    /**
     * Graphics values are folder names under data/Graphic; labels are the
     * "name" fields from each folder's Metadata.json. An empty value is the
     * default style written by the game and is shown as "Default".
     */
    static final List<Choice<String>> GRAPHICS = Collections.unmodifiableList(Arrays.asList(
            new Choice<>("", "Default"),
            new Choice<>("Classic", "Classic"),
            new Choice<>("Neo-Classic", "Neo-Classic")
    ));

    /**
     * Soundtrack values are folder names under data/Music/Soundtrack; labels
     * are the "name" fields from each folder's Metadata.json.
     */
    static final List<Choice<String>> MUSIC_MODES = Collections.unmodifiableList(Arrays.asList(
            new Choice<>("Organya", "Organya"),
            new Choice<>("CaveStory+", "Cave Story+"),
            new Choice<>("Remastered", "Remastered"),
            new Choice<>("Famitracks", "Famitracks"),
            new Choice<>("Ridiculon", "Ridiculon")
    ));

    /**
     * Language values are the game's runtime language indexes stored as CBOR
     * integers in Save.dat: 0 = English, 1 = Japanese. (The "id" attributes
     * in data/StringTable.sta are 0 and 2; those are internal string table
     * ids, not the value saved in Save.dat. Saving a string instead of an
     * integer leaves the game in English.)
     */
    static final List<Choice<Integer>> LANGUAGES = Collections.unmodifiableList(Arrays.asList(
            new Choice<>(0, "English"),
            new Choice<>(1, "Japanese")
    ));

    static String stringLabel(List<Choice<String>> known, String value) {
        final String text = value != null ? value : "";
        for (Choice<String> choice : known) {
            if (Objects.equals(choice.value, text)) {
                return choice.label;
            }
        }
        return text.isEmpty() ? "Default" : text + " (unknown)";
    }

    static List<Choice<String>> stringChoicesWithCurrent(List<Choice<String>> known, String value) {
        final String text = value != null ? value : "";
        for (Choice<String> choice : known) {
            if (Objects.equals(choice.value, text)) {
                return known;
            }
        }
        final List<Choice<String>> choices = new ArrayList<>(known.size() + 1);
        choices.add(new Choice<>(text, stringLabel(known, text)));
        choices.addAll(known);
        return choices;
    }

    static String intLabel(List<Choice<Integer>> known, int value) {
        for (Choice<Integer> choice : known) {
            if (choice.value == value) {
                return choice.label;
            }
        }
        return "Unknown (" + value + ")";
    }

    static List<Choice<Integer>> intChoicesWithCurrent(List<Choice<Integer>> known, int value) {
        for (Choice<Integer> choice : known) {
            if (choice.value == value) {
                return known;
            }
        }
        final List<Choice<Integer>> choices = new ArrayList<>(known.size() + 1);
        choices.add(new Choice<>(value, intLabel(known, value)));
        choices.addAll(known);
        return choices;
    }
}
