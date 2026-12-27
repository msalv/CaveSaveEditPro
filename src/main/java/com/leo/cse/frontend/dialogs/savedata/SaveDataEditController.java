package com.leo.cse.frontend.dialogs.savedata;

import com.leo.cse.backend.profile.model.KageGlobalSaveData;
import com.leo.cse.backend.profile.model.Profile;
import com.leo.cse.dto.factory.ProfileFactory;
import com.leo.cse.frontend.Config;
import com.leo.cse.log.AppLogger;
import com.leo.cse.util.Dialogs;

import java.awt.Component;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * File lifecycle for the standalone Cave Story+ (2026) Save.dat editor.
 * Deliberately independent from the profile editor's ProfileManager.
 */
public class SaveDataEditController {
    private static final FileNameExtensionFilter SAVE_DATA_FILTER =
            new FileNameExtensionFilter("Cave Story+ (2026) Save.dat (*.dat)", "dat");

    private File file;
    private KageGlobalSaveData data;
    private boolean modified;

    public boolean hasData() {
        return data != null;
    }

    public KageGlobalSaveData getData() {
        return data;
    }

    public File getFile() {
        return file;
    }

    public boolean isModified() {
        return modified;
    }

    public void markModified() {
        if (data != null) {
            modified = true;
        }
    }

    public boolean open(Component parent) {
        if (!confirmDiscard(parent)) {
            return false;
        }

        final File chosen = Dialogs.openFileChooser(
                parent,
                "Open Save.dat",
                SAVE_DATA_FILTER,
                getLastDirectory(),
                true,
                false
        );
        if (chosen == null || !chosen.exists()) {
            return false;
        }
        return load(chosen, parent);
    }

    /**
     * Loads a known file (for example the recent Save.dat from the start
     * panel) without showing the file chooser.
     */
    public boolean openFile(File source, Component parent) {
        if (!confirmDiscard(parent)) {
            return false;
        }
        if (source == null || !source.exists()) {
            return false;
        }
        return load(source, parent);
    }

    public boolean loadInitial(File initialFile, Component parent) {
        if (initialFile == null || !initialFile.exists()) {
            return false;
        }
        return load(initialFile, parent);
    }

    private boolean load(File source, Component parent) {
        try {
            final Profile profile = ProfileFactory.fromFile(source);
            if (!(profile instanceof KageGlobalSaveData)) {
                throw new IllegalArgumentException(
                        "The selected file is not a Cave Story+ (2026) Save.dat file.");
            }
            data = (KageGlobalSaveData) profile;
            file = source;
            modified = false;
            rememberFile(source);
            return true;
        } catch (Exception e) {
            AppLogger.error("Failed to load Save.dat", e);
            JOptionPane.showMessageDialog(
                    parent,
                    "An error occurred while loading Save.dat:\n" + e.getMessage(),
                    "Could not load Save.dat",
                    JOptionPane.ERROR_MESSAGE
            );
            return false;
        }
    }

    public boolean save(Component parent) {
        if (data == null) {
            return false;
        }
        if (file == null) {
            return saveAs(parent);
        }
        return write(file, parent);
    }

    public boolean saveAs(Component parent) {
        if (data == null) {
            return false;
        }

        final File chosen = Dialogs.openFileChooser(
                parent,
                "Save Save.dat",
                SAVE_DATA_FILTER,
                getLastDirectory(),
                true,
                true
        );
        if (chosen == null) {
            return false;
        }

        if (chosen.exists()) {
            final int answer = JOptionPane.showConfirmDialog(
                    parent,
                    "Are you sure you want to overwrite this file?",
                    "Overwrite confirmation",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (answer != JOptionPane.YES_OPTION) {
                return false;
            }
        }

        if (!write(chosen, parent)) {
            return false;
        }
        file = chosen;
        rememberFile(chosen);
        return true;
    }

    private boolean write(File target, Component parent) {
        final byte[] bytes;
        try {
            bytes = data.serialize();
        } catch (RuntimeException e) {
            showSaveError(parent, e);
            return false;
        }

        Path backupPath = null;
        boolean created = false;
        try {
            final File parentDir = target.getParentFile();
            if (parentDir != null) {
                parentDir.mkdirs();
            }
            if (target.exists()) {
                backupPath = Files.copy(
                        target.toPath(),
                        new File(target.getAbsolutePath() + ".bkp").toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                );
            } else {
                created = target.createNewFile();
            }
        } catch (IOException e) {
            showSaveError(parent, e);
            return false;
        }

        try (FileOutputStream out = new FileOutputStream(target)) {
            out.write(bytes);
        } catch (Exception e) {
            if (backupPath != null) {
                try {
                    Files.copy(backupPath, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception restoreError) {
                    AppLogger.error("Failed to restore Save.dat backup", restoreError);
                }
            } else if (created) {
                target.delete();
            }
            showSaveError(parent, e);
            return false;
        }

        modified = false;
        AppLogger.info("Save.dat saved: " + target.getAbsolutePath());
        return true;
    }

    private void showSaveError(Component parent, Exception e) {
        AppLogger.error("Failed to save Save.dat", e);
        JOptionPane.showMessageDialog(
                parent,
                "An error occurred while saving Save.dat:\n" + e,
                "Could not save Save.dat",
                JOptionPane.ERROR_MESSAGE
        );
    }

    public boolean confirmDiscard(Component parent) {
        if (!modified) {
            return true;
        }
        final int answer = JOptionPane.showConfirmDialog(
                parent,
                "Save.dat has unsaved changes.\nDiscard them?",
                "Unsaved changes detected",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        return answer == JOptionPane.OK_OPTION;
    }

    private File getLastDirectory() {
        String path = Config.get(Config.KEY_LAST_SAVE_DATA, null);
        if (path == null) {
            path = Config.get(Config.KEY_LAST_PROFILE, null);
        }
        File dir = null;
        if (path != null && !path.isEmpty()) {
            final File candidate = new File(path);
            dir = candidate.isDirectory() ? candidate : candidate.getParentFile();
        }
        if (dir == null || !dir.exists()) {
            dir = new File(System.getProperty("user.dir"));
        }
        return dir;
    }

    private void rememberFile(File source) {
        Config.set(Config.KEY_LAST_SAVE_DATA, source.getAbsoluteFile().getPath());
    }
}
