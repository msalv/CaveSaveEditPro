package com.leo.cse.frontend.options.savedata;

import com.leo.cse.frontend.Ids;
import com.leo.cse.frontend.options.OptionsMenuItemsBuilder;

public class SaveDataOptionsMenuItemsBuilderFactory {
    public OptionsMenuItemsBuilder create(int menuId) {
        switch (menuId) {
            case Ids.MENU_SAVE_DATA_FILE:
                return new SaveDataFileOptionsMenuBuilder();
            default:
                throw new IllegalArgumentException(String.format("Menu item with id %d is incorrect", menuId));
        }
    }
}
