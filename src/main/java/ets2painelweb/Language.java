package ets2painelweb;

import javax.swing.*;
import java.util.Locale;

/** Desktop and server language. Each web client keeps its own preference. */
public final class Language {
    private static volatile boolean english;

    private Language() {}

    public static String tr(String ru, String en) {
        return english ? en : ru;
    }

    public static void select(String code) {
        english = "en".equals(code);
        JComponent.setDefaultLocale(Locale.forLanguageTag(tr("ru", "en")));
        UIManager.put("OptionPane.yesButtonText", tr("Да", "Yes"));
        UIManager.put("OptionPane.noButtonText", tr("Нет", "No"));
        UIManager.put("OptionPane.cancelButtonText", tr("Отмена", "Cancel"));
        UIManager.put("FileChooser.cancelButtonText", tr("Отмена", "Cancel"));
        UIManager.put("FileChooser.openButtonText", tr("Открыть", "Open"));
    }
}
