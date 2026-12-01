package com.dksmp.edeueneuv;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Подключение к Mod Menu: кнопка настроек у мода. */
public class EdeModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return EdeConfigScreen::new;
    }
}
