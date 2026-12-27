package com.leo.cse.frontend.dialogs.savedata;

import static com.leo.cse.frontend.ui.layout.constraints.ConstraintsUtils.center;
import static com.leo.cse.frontend.ui.layout.constraints.ConstraintsUtils.topMargin;

import com.leo.cse.frontend.AppEventQueue;
import com.leo.cse.frontend.Config;
import com.leo.cse.frontend.Ids;
import com.leo.cse.frontend.editor.Overlay;
import com.leo.cse.frontend.options.savedata.SaveDataOptionsMenuItemsBuilderFactory;
import com.leo.cse.frontend.ui.ThemeData;
import com.leo.cse.frontend.ui.components.RecentFileComponent;
import com.leo.cse.frontend.ui.components.menu.MenuBar;
import com.leo.cse.frontend.ui.components.menu.OptionsMenu;
import com.leo.cse.frontend.ui.layout.RootDialog;
import com.leo.cse.frontend.ui.layout.StackLayout;
import com.leo.cse.frontend.ui.layout.VerticalLayout;
import com.leo.cse.frontend.ui.layout.constraints.LayoutConstraints;
import com.leo.cse.util.MathUtils;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.border.EmptyBorder;

/**
 * Standalone editor for the Cave Story+ (2026) Save.dat file
 */
public class SaveDataEditDialog extends RootDialog implements AppEventQueue.DraggableComponent {
    private static final Dimension CONTENT_SIZE = new Dimension(500, 340);
    private static final Dimension MENU_SIZE = new Dimension(Integer.MAX_VALUE, 18);
    private static final int OPTIONS_MENU_MAX_WIDTH = 200;

    private static final String[] MENU_ITEMS = {"File"};
    private static final int[] MENU_IDS = {Ids.MENU_SAVE_DATA_FILE};

    private final MenuBar menuBar = new MenuBar();
    private final Overlay overlay = new Overlay();
    private final SaveDataSettingsPanel settingsPanel;
    private final RecentFileComponent recentFileBlock = new RecentFileComponent();
    private final StackLayout recentArea = new StackLayout();
    private int currentMenuItemId = -1;

    private final SaveDataEditController controller = new SaveDataEditController();
    private boolean closing;

    public SaveDataEditDialog(Frame parentFrame, Component parentComponent, File initialFile) {
        super(parentFrame, "Save.dat Editor", true);

        settingsPanel = new SaveDataSettingsPanel(this::onDataModified);

        final int contentHeight = CONTENT_SIZE.height - MENU_SIZE.height;
        settingsPanel.setPreferredSize(new Dimension(CONTENT_SIZE.width, contentHeight));

        recentFileBlock.setBorder(new EmptyBorder(12, 12, 12, 12));
        recentFileBlock.setPreferredSize(new Dimension(370, 91));
        recentFileBlock.setButtonText("Open...");
        recentFileBlock.setButtonClickListener(this::openFromChooser);
        recentFileBlock.setPathClickListener(this::openRecentFile);
        recentArea.setPreferredSize(new Dimension(CONTENT_SIZE.width, contentHeight));
        recentArea.add(recentFileBlock, center());

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (closing || controller.confirmDiscard(SaveDataEditDialog.this)) {
                    closing = true;
                    dispose();
                }
            }
        });

        setMinimumSize(CONTENT_SIZE);
        setResizable(false);

        final Container contentPane = getContentPane();
        contentPane.setBackground(ThemeData.getBackgroundColor());
        contentPane.setPreferredSize(CONTENT_SIZE);
        contentPane.add(initContentComponent());

        if (initialFile != null) {
            controller.loadInitial(initialFile, this);
        }
        updateView();
        pack();
        setLocationRelativeTo(parentComponent);
    }

    private Component initContentComponent() {
        final StackLayout stackLayout = new StackLayout();

        final VerticalLayout verticalLayout = new VerticalLayoutWithBorder();
        verticalLayout.setPreferredSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        menuBar.setItems(MENU_ITEMS);
        menuBar.setItemClickListener(this::onMenuBarItemClicked);
        menuBar.setItemHoverListener(this::onMenuBarItemHovered);
        menuBar.setPreferredSize(MENU_SIZE);

        verticalLayout.add(menuBar);
        verticalLayout.add(settingsPanel);
        verticalLayout.add(recentArea);

        overlay.setPreferredSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        overlay.setVisible(false);
        overlay.setOnClickListener(this::hideOverlay);

        stackLayout.add(verticalLayout, 0);
        stackLayout.add(overlay, topMargin(MENU_SIZE.height), 0);

        return stackLayout;
    }

    private void onDataModified() {
        controller.markModified();
        updateTitle();
    }

    private void updateView() {
        final boolean loaded = controller.hasData();
        if (loaded) {
            settingsPanel.setData(controller.getData());
        }
        settingsPanel.setVisible(loaded);
        recentArea.setVisible(!loaded);
        bindRecentBlock();
        updateTitle();
        revalidate();
        repaint();
    }

    private void bindRecentBlock() {
        final File recentFile = getRecentFile();
        if (controller.hasData() && controller.getFile() != null) {
            recentFileBlock.setTitle("Current:");
            recentFileBlock.setStateText("Save.dat has been loaded");
            recentFileBlock.setStateColor(ThemeData.getAccentColor());
            recentFileBlock.setRecentFilePath(controller.getFile().getAbsolutePath());
        } else {
            recentFileBlock.setTitle("Recent Save.dat:");
            recentFileBlock.setStateText("There is no Save.dat opened yet");
            recentFileBlock.setStateColor(ThemeData.getForegroundColor());
            recentFileBlock.setRecentFilePath(recentFile != null ? recentFile.getAbsolutePath() : "");
        }
    }

    private File getRecentFile() {
        final String path = Config.get(Config.KEY_LAST_SAVE_DATA, "");
        if (path.isEmpty()) {
            return null;
        }
        final File file = new File(path);
        if (file.isDirectory()) {
            final File candidate = new File(file, "Save.dat");
            return candidate.isFile() ? candidate : null;
        }
        return file;
    }

    private void openFromChooser() {
        if (controller.open(this)) {
            updateView();
        }
    }

    private void openRecentFile() {
        final File file = getRecentFile();
        if (file == null || !file.exists()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Unable to load recent Save.dat:\n" + Config.get(Config.KEY_LAST_SAVE_DATA, ""),
                    "File not found",
                    JOptionPane.ERROR_MESSAGE
            );
            return;
        }
        if (controller.openFile(file, this)) {
            updateView();
        }
    }

    private void updateTitle() {
        String title = "Save.dat Editor";
        if (controller.hasData() && controller.getFile() != null) {
            title += " - " + controller.getFile().getName();
            if (controller.isModified()) {
                title += "*";
            }
        }
        setTitle(title);
    }

    private void showOverlay() {
        overlay.setVisible(true);
        overlay.repaint();
    }

    private void hideOverlay() {
        currentMenuItemId = -1;
        overlay.setVisible(false);
    }

    private void onMenuBarItemClicked(Component anchor, int menuId) {
        overlay.removeAll();

        if (currentMenuItemId == menuId) {
            hideOverlay();
            return;
        }

        final int availWidth = MathUtils.coerceIn(CONTENT_SIZE.width - anchor.getX() - 8, 0, OPTIONS_MENU_MAX_WIDTH);
        final int maxWidth = availWidth < OPTIONS_MENU_MAX_WIDTH / 2
                ? OPTIONS_MENU_MAX_WIDTH
                : availWidth;

        final OptionsMenu optionsMenu = new OptionsMenu();
        optionsMenu.setMaximumSize(new Dimension(maxWidth, CONTENT_SIZE.height));

        final List<OptionsMenu.Option> options = new SaveDataOptionsMenuItemsBuilderFactory()
                .create(MENU_IDS[menuId])
                .build();

        currentMenuItemId = menuId;

        optionsMenu.setItems(options);
        optionsMenu.setItemClickListener(this::onOptionItemSelected);

        final LayoutConstraints lc = new LayoutConstraints();
        lc.topMargin = -1;
        lc.leftMargin = availWidth < OPTIONS_MENU_MAX_WIDTH / 2
                ? anchor.getX() + anchor.getWidth() - maxWidth
                : Math.max(0, anchor.getX() - 1);

        overlay.add(optionsMenu, lc);

        showOverlay();
    }

    private void onMenuBarItemHovered(Component anchor, int menuId) {
        if (currentMenuItemId != -1 && currentMenuItemId != menuId) {
            onMenuBarItemClicked(anchor, menuId);
        }
    }

    private void onOptionItemSelected(int optionId) {
        switch (optionId) {
            case Ids.OPTION_SAVE_DATA_FILE_OPEN:
                openFromChooser();
                break;

            case Ids.OPTION_SAVE_DATA_FILE_SAVE:
                if (controller.save(this)) {
                    updateTitle();
                }
                break;

            case Ids.OPTION_SAVE_DATA_FILE_SAVE_AS:
                if (controller.saveAs(this)) {
                    updateTitle();
                }
                break;

            case Ids.OPTION_SAVE_DATA_FILE_CLOSE:
                requestClose();
                break;

            default:
                break;
        }

        hideOverlay();
    }

    private void requestClose() {
        if (closing) {
            return;
        }
        if (!controller.confirmDiscard(this)) {
            return;
        }
        closing = true;
        dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING));
    }

    private static class VerticalLayoutWithBorder extends VerticalLayout {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(ThemeData.getForegroundColor());
            g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
        }
    }
}
