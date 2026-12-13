package selfmc.i18n;

import java.io.BufferedReader;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.*;
import java.util.stream.Stream;

/**
 * Инструмент управление локализацией приложения.
 */
public final class I18n {
    private static final String DEFAULT_LOCALE_ID = "en_US";
    private static final Map<String, Locale> locales = new HashMap<>();
    private static Locale locale;

    private I18n() {
    }

    /**
     * Получить текущую локализацию.
     *
     * @return локализация
     */
    public static Locale getLocale() {
        return locale;
    }

    /**
     * Получить локализацию по коду.
     *
     * @param id код локализации
     * @return локализация
     */
    public static Optional<Locale> getLocaleById(String id) {
        return Optional.ofNullable(locales.get(id));
    }

    /**
     * Установить локализацию по коду.
     * <p>
     * Если код не будет определён или нет среди доступных, будет установлена локализация {@code en_US}.
     *
     * @param id код локализации
     */
    public static void setLocaleById(String id) {
        I18n.locale = getLocaleById(id).orElseGet(() -> locales.get(DEFAULT_LOCALE_ID));
    }

    /**
     * Получить список доступных локализаций.
     *
     * @return список локализаций
     */
    public static Locale[] getAvailableLocalesArray() {
        return locales.values().toArray(Locale[]::new);
    }

    /**
     * Определить локализацию системы. Если определить не удалось, возвращается {@code en_US}
     *
     * @return код локализации системы
     */
    public static String detectSystemLocale() {
        java.util.Locale defaultLocale = java.util.Locale.getDefault();

        if (defaultLocale == null) {
            return DEFAULT_LOCALE_ID;
        }

        return "%s_%s".formatted(
                defaultLocale.getLanguage().toLowerCase(java.util.Locale.ROOT),
                defaultLocale.getCountry().toUpperCase(java.util.Locale.ROOT));
    }

    private static String getBaseName(Path path) {
        String filename = path.getFileName().toString();
        return filename.substring(0, filename.indexOf('.'));
    }

    private static void loadLocales() {
        try {
            URL resource = Objects.requireNonNull(I18n.class.getResource("/lang"));
            Path path = Path.of(resource.toURI());
            try (Stream<Path> paths = Files.list(path)) {
                paths.forEach(p -> {
                    var langProps = new Properties();
                    try (BufferedReader reader = Files.newBufferedReader(p)) {
                        langProps.load(reader);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }

                    var locale = new Locale(getBaseName(p), langProps);
                    locales.put(locale.id, locale);
                });
            }
        } catch (Exception e) {
            throw new RuntimeException("Не удалось получить список языков", e);
        }
    }

    private static void initLocale() {
        String systemLocaleId = detectSystemLocale();
        I18n.locale = Optional
                .ofNullable(I18n.locales.get(systemLocaleId))
                .orElse(I18n.locales.get(DEFAULT_LOCALE_ID));
    }

    static {
        loadLocales();
        initLocale();
    }

    /**
     * Фасад для {@link Properties} в котором содержится локализация.
     */
    public record Locale(String id, Properties messages) {
        public String name() {
            return get("lang.name");
        }

        /**
         * Получить перевод сообщения по его идентификатору. Если перевода нет, вернёт идентификатор.
         *
         * @param id идентиикатор сообщения
         * @return перевод сообщения
         */
        public String get(String id) {
            return messages.getProperty(id, id);
        }

        /**
         * Получить перевод сообщения по его идентификатору. Если перевода нет, вернёт идентификатор.
         *
         * @param id   идентиикатор сообщения
         * @param args параметры сообщения
         * @return перевод сообщения
         */
        public String get(String id, Object... args) {
            String pattern = messages.getProperty(id);
            if (pattern == null || pattern.isBlank()) {
                return id;
            }

            return MessageFormat.format(pattern, args);
        }
    }
}
