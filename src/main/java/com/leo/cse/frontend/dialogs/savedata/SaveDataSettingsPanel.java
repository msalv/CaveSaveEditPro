package com.leo.cse.frontend.dialogs.savedata;

import static com.leo.cse.frontend.ui.layout.constraints.ConstraintsUtils.topMargin;

import com.leo.cse.backend.profile.ProfileFields;
import com.leo.cse.backend.profile.exceptions.ProfileFieldException;
import com.leo.cse.backend.profile.model.KageGlobalSaveData;
import com.leo.cse.backend.profile.model.Profile;
import com.leo.cse.frontend.Resources;
import com.leo.cse.frontend.dialogs.InputDialog;
import com.leo.cse.frontend.ui.Gravity;
import com.leo.cse.frontend.ui.ThemeData;
import com.leo.cse.frontend.ui.components.LabeledGroup;
import com.leo.cse.frontend.ui.components.compound.LabeledCheckBox;
import com.leo.cse.frontend.ui.components.text.TextButton;
import com.leo.cse.frontend.ui.components.text.TextLabel;
import com.leo.cse.frontend.ui.layout.GridLayout;
import com.leo.cse.frontend.ui.layout.VerticalLayout;
import com.leo.cse.log.AppLogger;
import com.leo.cse.util.Dialogs;
import com.leo.cse.util.MathUtils;

import java.awt.Dimension;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import javax.swing.border.EmptyBorder;

/**
 * Settings form for a Save.dat document. It edits the CBOR tree directly and
 * reports changes through a callback; the dialog owns the file lifecycle.
 */
public class SaveDataSettingsPanel extends VerticalLayout {
    private final Runnable onChange;
    private final Map<String, LabeledCheckBox> checkBoxes = new LinkedHashMap<>();

    private KageGlobalSaveData data;

    private TextButton musicVolumeButton;
    private TextButton soundVolumeButton;
    private TextButton musicModeButton;
    private TextButton shaderButton;
    private TextButton graphicsButton;
    private TextButton languageButton;

    public SaveDataSettingsPanel(Runnable onChange) {
        super();
        this.onChange = onChange;
        setBorder(new EmptyBorder(10, 16, 10, 16));
    }

    /**
     * Loads a document and rebuilds the form. Fresh components are needed
     * because the custom layout caches text measurements: reusing labels that
     * were first measured without text can leave them with zero size when the
     * panel becomes visible later.
     */
    public void setData(KageGlobalSaveData data) {
        this.data = data;
        removeAll();
        checkBoxes.clear();
        if (data != null) {
            initPage();
            bind();
        }
    }

    private void initPage() {
        add(initOptionsGroup());

        final GridLayout audioVideoRow = new GridLayout();
        audioVideoRow.setSpanCount(2);
        audioVideoRow.setHorizontalGap(12);
        audioVideoRow.add(initAudioGroup());
        audioVideoRow.add(initVideoGroup());
        add(audioVideoRow, topMargin(10));

        final TextLabel note = new TextLabel();
        note.setFont(Resources.getFont());
        note.setForeground(ThemeData.getForegroundColor());
        note.setSingleLine(true);
        note.setText("Save.dat stores settings shared by all Cave Story+ (2026) saves.");
        add(note, topMargin(12));
    }

    private LabeledGroup initOptionsGroup() {
        final LabeledGroup group = new LabeledGroup();
        group.setLabelText("Options");

        final VerticalLayout content = new VerticalLayout();
        addCheckBox(content, ProfileFields.FIELD_KAGE_MODERN_SPEED, "Modern speed");
        addCheckBox(content, ProfileFields.FIELD_KAGE_SHARED_HEALTH_BAR, "Shared health bar");
        addCheckBox(content, ProfileFields.FIELD_KAGE_RUMBLE_ENABLED, "Rumble enabled");
        addCheckBox(content, ProfileFields.FIELD_KAGE_UNLOCK_NOTIFICATIONS, "Unlock notifications");
        addCheckBox(content, ProfileFields.FIELD_KAGE_SEASONAL_ART, "Seasonal Art");
        addCheckBox(content, ProfileFields.FIELD_KAGE_DEVELOPER_MODE, "Developer mode");
        addCheckBox(content, ProfileFields.FIELD_BEAT_HELL, "Beat Bloodstained Sanctuary");

        group.setContent(content);
        group.setMinimumSize(new Dimension(Integer.MAX_VALUE, 0));
        return group;
    }

    private void addCheckBox(VerticalLayout content, String field, String text) {
        final LabeledCheckBox checkBox = new LabeledCheckBox();
        checkBox.setText(text);
        checkBox.setSingleLine(true);
        checkBox.setMinimumSize(new Dimension(240, 0));
        checkBox.setOnCheckedStateListener((button, isChecked) -> setField(field, isChecked));
        checkBoxes.put(field, checkBox);
        content.add(checkBox, topMargin(4));
    }

    private LabeledGroup initAudioGroup() {
        final LabeledGroup group = new LabeledGroup();
        group.setLabelText("Audio");

        final VerticalLayout content = new VerticalLayout();
        musicVolumeButton = createValueButton(ProfileFields.FIELD_MUSIC_VOLUME, "music volume");
        soundVolumeButton = createValueButton(ProfileFields.FIELD_SOUND_VOLUME, "sound volume");
        musicModeButton = createStringChoiceButton(
                ProfileFields.FIELD_KAGE_MUSIC_MODE,
                "Select soundtrack",
                SaveDataOptions.MUSIC_MODES
        );
        content.add(musicVolumeButton);
        content.add(soundVolumeButton, topMargin(4));
        content.add(musicModeButton, topMargin(4));

        group.setContent(content);
        group.setMinimumSize(new Dimension(Integer.MAX_VALUE, 84));
        return group;
    }

    private TextButton createValueButton(String field, String title) {
        final TextButton button = new TextButton();
        button.setMinimumSize(new Dimension(300, 0));
        button.setGravity(Gravity.LEFT);
        button.setOnClickListener(() -> {
            if (data == null) {
                return;
            }
            final InputDialog<Integer> dialog = new InputDialog<>(
                    intValue(field),
                    "Input new value for " + title
            );
            dialog.selectInteger(this, (value) -> setField(field, MathUtils.coerceIn(value, 1, 10)));
        });
        return button;
    }

    private LabeledGroup initVideoGroup() {
        final LabeledGroup group = new LabeledGroup();
        group.setLabelText("Video and language");

        final VerticalLayout content = new VerticalLayout();
        shaderButton = createStringChoiceButton(
                ProfileFields.FIELD_KAGE_FRAMEBUFFER_SHADER,
                "Select shader",
                SaveDataOptions.SHADERS
        );
        graphicsButton = createStringChoiceButton(
                ProfileFields.FIELD_KAGE_GRAPHICS,
                "Select graphics style",
                SaveDataOptions.GRAPHICS
        );
        languageButton = createLanguageChoiceButton();
        content.add(shaderButton);
        content.add(graphicsButton, topMargin(4));
        content.add(languageButton, topMargin(4));

        group.setContent(content);
        group.setMinimumSize(new Dimension(Integer.MAX_VALUE, 84));
        return group;
    }

    private TextButton createStringChoiceButton(
            String field,
            String title,
            List<SaveDataOptions.Choice<String>> known) {
        final TextButton button = createChoiceButton();
        button.setOnClickListener(() -> {
            if (data == null) {
                return;
            }
            final String current = textValue(field);
            final List<SaveDataOptions.Choice<String>> choices =
                    SaveDataOptions.stringChoicesWithCurrent(known, current);
            showChoiceDialog(title, choices, current, value -> setField(field, value));
        });
        return button;
    }

    private TextButton createLanguageChoiceButton() {
        final TextButton button = createChoiceButton();
        button.setOnClickListener(() -> {
            if (data == null) {
                return;
            }
            final int current = intValue(ProfileFields.FIELD_LANGUAGE);
            final List<SaveDataOptions.Choice<Integer>> choices =
                    SaveDataOptions.intChoicesWithCurrent(SaveDataOptions.LANGUAGES, current);
            showChoiceDialog("Select language", choices, current,
                    value -> setField(ProfileFields.FIELD_LANGUAGE, value));
        });
        return button;
    }

    private TextButton createChoiceButton() {
        final TextButton button = new TextButton();
        button.setMinimumSize(new Dimension(300, 0));
        button.setGravity(Gravity.LEFT);
        return button;
    }

    @SuppressWarnings("unchecked")
    private <T> void showChoiceDialog(
            String title,
            List<SaveDataOptions.Choice<T>> choices,
            T current,
            Consumer<T> onSelected) {
        SaveDataOptions.Choice<T> initial = null;
        for (SaveDataOptions.Choice<T> choice : choices) {
            if (Objects.equals(choice.value, current)) {
                initial = choice;
                break;
            }
        }
        final SaveDataOptions.Choice<T> selected = Dialogs.showSelectionDialog(
                this,
                title,
                choices.toArray(new SaveDataOptions.Choice[0]),
                initial
        );
        if (selected != null && !Objects.equals(selected.value, current)) {
            onSelected.accept(selected.value);
        }
    }

    private void setField(String field, Object value) {
        if (data == null) {
            return;
        }
        try {
            data.setField(field, Profile.NO_INDEX, value);
            if (onChange != null) {
                onChange.run();
            }
            bind();
        } catch (ProfileFieldException e) {
            AppLogger.error("Unable to set Save.dat field " + field, e);
        }
    }

    private Object fieldValue(String field) {
        if (data == null) {
            return null;
        }
        try {
            return data.getField(field, Profile.NO_INDEX);
        } catch (ProfileFieldException e) {
            AppLogger.error("Unable to read Save.dat field " + field, e);
            return null;
        }
    }

    private boolean booleanValue(String field) {
        return Boolean.TRUE.equals(fieldValue(field));
    }

    private int intValue(String field) {
        final Object value = fieldValue(field);
        return value instanceof Integer ? (Integer) value : 0;
    }

    private String textValue(String field) {
        final Object value = fieldValue(field);
        return value != null ? String.valueOf(value) : "";
    }

    private void bind() {
        if (data == null) {
            return;
        }
        for (Map.Entry<String, LabeledCheckBox> entry : checkBoxes.entrySet()) {
            entry.getValue().setChecked(booleanValue(entry.getKey()));
        }
        musicVolumeButton.setText("Music volume: " + intValue(ProfileFields.FIELD_MUSIC_VOLUME));
        soundVolumeButton.setText("Sound volume: " + intValue(ProfileFields.FIELD_SOUND_VOLUME));
        musicModeButton.setText("Soundtrack: " + SaveDataOptions.stringLabel(
                SaveDataOptions.MUSIC_MODES, textValue(ProfileFields.FIELD_KAGE_MUSIC_MODE)));
        shaderButton.setText("Shader: " + SaveDataOptions.stringLabel(
                SaveDataOptions.SHADERS, textValue(ProfileFields.FIELD_KAGE_FRAMEBUFFER_SHADER)));
        graphicsButton.setText("Graphics: " + SaveDataOptions.stringLabel(
                SaveDataOptions.GRAPHICS, textValue(ProfileFields.FIELD_KAGE_GRAPHICS)));
        languageButton.setText("Language: " + SaveDataOptions.intLabel(
                SaveDataOptions.LANGUAGES, intValue(ProfileFields.FIELD_LANGUAGE)));
    }
}
